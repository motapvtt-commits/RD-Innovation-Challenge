package com.codenova.backend.llm;

import com.codenova.backend.config.LlmProperties;
import com.codenova.backend.dto.Meta;
import com.codenova.backend.entity.LlmCache;
import com.codenova.backend.repository.LlmCacheRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.stream.Collectors;

/**
 * Runs one LLM task and returns a validated object: cache lookup, circuit breaker, bounded concurrency,
 * retries with backoff for transport errors, and a repair re-prompt for unusable output.
 * Never logs prompts or replies.
 */
@Service
public class LlmService {

    private static final Logger log = LoggerFactory.getLogger(LlmService.class);

    static final int MAX_ECHO_CHARS = 6000;
    static final int MAX_REASON_CHARS = 400;
    /** Total time one call may take (EXECUTION_PLAN §4.9): no attempt starts that could end later than this. */
    static final Duration BUDGET = Duration.ofMinutes(4);

    private final LlmClient client;
    private final PromptRegistry prompts;
    private final JsonExtractor extractor;
    private final CircuitBreaker breaker;
    private final LlmCacheRepository cache;
    private final Validator validator;
    private final Sleeper sleeper;
    private final LlmProperties props;
    private final Clock clock;
    private final Semaphore permits;

    public LlmService(LlmClient client, PromptRegistry prompts, JsonExtractor extractor, CircuitBreaker breaker,
                      LlmCacheRepository cache, Validator validator, Sleeper sleeper, LlmProperties props,
                      Clock clock) {
        this.client = client;
        this.prompts = prompts;
        this.extractor = extractor;
        this.breaker = breaker;
        this.cache = cache;
        this.validator = validator;
        this.sleeper = sleeper;
        this.props = props;
        this.clock = clock;
        this.permits = new Semaphore(Math.max(1, props.maxConcurrency()), true);
    }

    public <T> LlmResult<T> callJson(Task task, String user, Class<T> type, boolean force) {
        PromptSpec spec = prompts.get(task);
        String key = cacheKey(task, spec.system(), user);

        if (!force) {
            Optional<T> cached = fromCache(key, task, type);
            if (cached.isPresent()) {
                log.info("llm task={} outcome=cache", task.cacheTag());
                return new LlmResult<>(cached.get(), Meta.cache());
            }
        }
        if (!breaker.allowRequest()) {
            log.warn("llm task={} outcome=circuit-open", task.cacheTag());
            throw new LlmException(LlmException.Kind.UNAVAILABLE, "circuit open", 0);
        }

        long started = System.nanoTime();
        long startedAt = clock.millis();
        int maxAttempts = Math.max(1, props.maxRetries());
        List<ChatMessage> base = List.of(ChatMessage.system(spec.system()), ChatMessage.user(user));
        List<ChatMessage> messages = base;
        LlmException lastTransport = null;
        int attempt = 0;

        while (attempt < maxAttempts) {
            attempt++;
            long attemptStarted = System.nanoTime();
            String raw = null;
            LlmException transport = null;
            acquirePermit();
            try {
                raw = client.chat(messages, spec.schema(), task.temperature());
            } catch (LlmException e) {
                transport = e;
            } finally {
                permits.release();
            }

            if (transport != null) {
                breaker.recordFailure();
                lastTransport = transport;
                logAttempt(task, transport.kind().name().toLowerCase(), attempt, attemptStarted);
                Duration backoff = Duration.ofSeconds(1L << (attempt - 1));
                if (!transport.retryable() || attempt >= maxAttempts || !roomForAttempt(startedAt, backoff)) {
                    break;
                }
                sleeper.sleep(backoff);
                if (!breaker.allowRequest()) {
                    break;
                }
                continue;
            }

            breaker.recordSuccess();
            lastTransport = null;
            try {
                JsonNode node = extractor.extract(raw);
                T value = extractor.convert(node, type);
                validate(value);
                saveToCache(key, task, node);
                logAttempt(task, "ok", attempt, attemptStarted);
                return new LlmResult<>(value, Meta.llm(attempt, elapsedMs(started)));
            } catch (IllegalArgumentException invalid) {
                logAttempt(task, "invalid", attempt, attemptStarted);
                messages = List.of(base.get(0), base.get(1),
                        ChatMessage.assistant(truncate(raw, MAX_ECHO_CHARS)),
                        ChatMessage.user("Your previous reply could not be used: "
                                + truncate(invalid.getMessage(), MAX_REASON_CHARS)
                                + "\nReply again with ONLY the corrected JSON object that matches the schema. No other text."));
                if (!roomForAttempt(startedAt, Duration.ZERO)) {
                    break;
                }
            }
        }

        if (lastTransport != null) {
            throw lastTransport.withAttempts(attempt);
        }
        throw new LlmException(LlmException.Kind.INVALID_OUTPUT, "model output did not match the schema", attempt);
    }

    private <T> Optional<T> fromCache(String key, Task task, Class<T> type) {
        try {
            Optional<LlmCache> hit = cache.findById(key);
            if (hit.isEmpty()) {
                return Optional.empty();
            }
            T value = extractor.convert(extractor.extract(hit.get().getResponseJson()), type);
            validate(value);
            return Optional.of(value);
        } catch (IllegalArgumentException e) {
            log.warn("llm task={} ignoring unreadable cache entry", task.cacheTag());
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("llm task={} cache lookup failed: {}", task.cacheTag(), e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private void saveToCache(String key, Task task, JsonNode node) {
        try {
            cache.save(new LlmCache(key, task.cacheTag(), node.toString()));
        } catch (RuntimeException e) {
            log.warn("llm task={} cache save failed: {}", task.cacheTag(), e.getClass().getSimpleName());
        }
    }

    private <T> void validate(T value) {
        Set<ConstraintViolation<T>> violations = validator.validate(value);
        if (!violations.isEmpty()) {
            String reason = violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted()
                    .limit(5)
                    .collect(Collectors.joining("; "));
            throw new IllegalArgumentException(reason);
        }
    }

    private void acquirePermit() {
        try {
            permits.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException(LlmException.Kind.UNAVAILABLE, "interrupted", 0);
        }
    }

    private String cacheKey(Task task, String system, String user) {
        String material = props.model() + "|" + task.cacheTag() + "|" + system + "|" + user;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static void logAttempt(Task task, String outcome, int attempt, long startedNanos) {
        log.info("llm task={} outcome={} attempt={} ms={}", task.cacheTag(), outcome, attempt, elapsedMs(startedNanos));
    }

    /** Whether another attempt, after the backoff and at its full timeout, would still end within the budget. */
    private boolean roomForAttempt(long startedAtMillis, Duration backoff) {
        long worstEnd = clock.millis() - startedAtMillis + backoff.toMillis() + props.timeoutSeconds() * 1000L;
        return worstEnd <= BUDGET.toMillis();
    }

    private static long elapsedMs(long startedNanos) {
        return (System.nanoTime() - startedNanos) / 1_000_000;
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}
