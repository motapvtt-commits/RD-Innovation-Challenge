# Backend Design — AI Recruitment & Career Gap Analysis

Date: 2026-12-04 · Status: approved

This is a short design. The full design already exists in two documents; this file records only the
decisions made on top of them.

- [`docs/BACKEND.md`](../../BACKEND.md) — stack, package layout, database, **API contract**, LLM client, build order.
- [`docs/EXECUTION_PLAN.md`](../../EXECUTION_PLAN.md) — feature logic, prompts P1–P6, scoring, gap reconciliation,
  roadmap slots, fallbacks, failure matrix, test checklist.

## Intent

A Spring Boot backend for a 2-person, 5-hour R&D challenge. It serves two workspaces in the Angular app `rd-web`:

- **Applicant:** upload a CV and a job description, see "What You Have" vs "What You Haven't", get a time-bound
  learning roadmap.
- **Recruiter:** rank 2–10 CVs against a job description, compare them, get a recommended candidate with reasons,
  and see a skill knowledge graph.

All AI goes through the company `gemma4:26b` Ollama endpoint. The judges value architectural clarity, reliable
structured output and resilient error handling over polish.

## Goals

- Every endpoint in BACKEND.md §5 works and matches its JSON shapes exactly.
- The AI is treated as unreliable: retries, validation, repair re-prompt, circuit breaker, cache, and a rule-based
  fallback for every AI feature. The app never returns an error because the AI failed.
- Tests cover the AI failure cases (EXECUTION_PLAN.md §10.2), scoring order and roadmap slot counts.

## Non-goals

- The frontend. A teammate builds `rd-web` separately from their own repo.
- Authentication, user accounts, OCR of scanned PDFs, cloud deployment, background jobs.

## Anti-goals

- Secrets in git: no DB password, LLM URL or key in any committed file.
- CV text or LLM payloads in logs.
- A contract that silently drifts from BACKEND.md, which would break the teammate's frontend.

## Constraints

- Java 21 language level (JDK 24 is installed; compile with `--release 21`), Spring Boot 4.2, Maven wrapper.
- Local MySQL 8.0 (`MySQL80` service), database `recruitment`, user `recruit_app`.
- Only the model `gemma4:26b`; at most 2 concurrent LLM calls; LLM calls take 10–90 s each.
- No `@Transactional` open across an LLM call.

## Approaches

| Approach | Trade-off | Verdict |
|---|---|---|
| **Spring MVC, blocking `RestClient`, one `LlmService`** (BACKEND.md) | Simplest; one request = one response, which the frontend expects | **Chosen** |
| Spring AI | Extra abstraction for one HTTP call; harder to control retries and the repair loop | Ruled out by BACKEND.md |
| WebFlux / async jobs with polling | Handles very slow calls, but adds job state and a polling contract the frontend doesn't have | Not needed: calls fit in one request |

## Decisions

1. **Contract precedence:** BACKEND.md wins wherever it and EXECUTION_PLAN.md disagree (the plan's own header says
   so). Known differences: `/roadmaps` plural; `kind` is `CV`/`JD`; validation errors are `400`; `matrix` and
   `recommendation` shapes; port `8080`; `?force=true` query parameter on extract; `GET /analyses/{id}/roadmaps`
   is its own endpoint. EXECUTION_PLAN.md supplies prompts, scoring, gap rules, slots, fallbacks and tests.
   Prompt JSON keys are renamed to camelCase.
2. **No authentication** (user decision). The README states it as future work ("JWT with role claims").
3. **Java replacements for the plan's Python parts:**
   - Jackson lenient read features (trailing commas, single quotes, unquoted names, comments) plus
     "first `{` to last `}`" extraction replace `json-repair`; the repair re-prompt covers the rest.
   - Records + Jakarta Bean Validation replace Pydantic.
   - Unknown enum values are coerced to a safe default instead of failing the whole response.
   - `MockRestServiceServer` replaces `respx` in tests.
4. **Stub endpoints first:** step 1 ships controllers that return the BACKEND.md sample JSON, so the frontend can
   integrate before the real logic lands. Each later step replaces its stubs.
5. **Samples and Postman:** this repo gets synthetic sample CVs/JDs in `docs/samples/` (made-up people only) and
   `docs/postman/recruitment.postman_collection.json`, unless the teammate is already writing them.
6. **Build order:** BACKEND.md §8 — (1) project, DB, health, errors, stubs; (2) documents API; (3) LLM client and
   service; (4) extract, gap analysis, roadmap; (5) evaluation, graph. Each step lands with its tests.
7. **Git:** one Conventional Commit per step on `development`; ask before every push or pull request. Commits are
   unverified until the user sets up commit signing (EXECUTION_PLAN.md §9.3, challenge requirement G3).
8. **Secrets:** real values live only in `backend/.env` (git-ignored); `backend/.env.example` has empty values.
9. **Unique key** on `documents` uses the physical column names `(kind, text_hash)`; BACKEND.md's sample uses the
   Java field name, which Hibernate's naming strategy would not match.

## Left to the builder

- Exact class boundaries inside the packages BACKEND.md §3 lists.
- The JSON schema files sent as Ollama `format`, written by hand from the prompt schemas.
- `SkillDictionary` contents (~150 skills), the alias map and the static domain map.
- Text caps (CV 12 000, JD 8 000 characters, with a warning) as in EXECUTION_PLAN.md A3.
