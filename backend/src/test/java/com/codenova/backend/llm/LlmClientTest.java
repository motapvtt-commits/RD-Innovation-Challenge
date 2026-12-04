package com.codenova.backend.llm;

import com.codenova.backend.config.LlmProperties;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

class LlmClientTest {

    private static final String URL = "http://llm.test/api/chat";
    private static final JsonNode FORMAT = JsonMapper.builder().build().readTree("{\"type\":\"object\"}");
    private static final List<ChatMessage> MESSAGES = List.of(ChatMessage.system("sys"), ChatMessage.user("hi"));

    private MockRestServiceServer server;

    private LlmClient client(String url, String apiKey) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        return new LlmClient(builder.build(), new LlmProperties(url, "gemma4:26b", apiKey, 120, 3, 2, 16384));
    }

    private static String reply(String content, String doneReason) {
        String quoted = JsonMapper.builder().build().writeValueAsString(content);
        return "{\"model\":\"gemma4:26b\",\"message\":{\"role\":\"assistant\",\"content\":" + quoted
                + "},\"done\":true,\"done_reason\":\"" + doneReason + "\"}";
    }

    @Test
    void sendsOllamaChatBody() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.model").value("gemma4:26b"))
                .andExpect(jsonPath("$.stream").value(false))
                .andExpect(jsonPath("$.think").value(false))
                .andExpect(jsonPath("$.options.num_ctx").value(16384))
                .andExpect(jsonPath("$.options.temperature").value(0.1))
                .andExpect(jsonPath("$.format.type").value("object"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[1].content").value("hi"))
                .andRespond(withSuccess(reply("{\"ok\":true}", "stop"), MediaType.APPLICATION_JSON));

        assertThat(client.chat(MESSAGES, FORMAT, 0.1)).isEqualTo("{\"ok\":true}");
        server.verify();
    }

    @Test
    void noAuthorizationHeaderWithoutKey() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL)).andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withSuccess(reply("{}", "stop"), MediaType.APPLICATION_JSON));
        client.chat(MESSAGES, FORMAT, 0.1);
        server.verify();
    }

    @Test
    void bearerHeaderWithKey() {
        LlmClient client = client(URL, "k");
        server.expect(requestTo(URL)).andExpect(header("Authorization", "Bearer k"))
                .andRespond(withSuccess(reply("{}", "stop"), MediaType.APPLICATION_JSON));
        client.chat(MESSAGES, FORMAT, 0.1);
        server.verify();
    }

    @Test
    void serverErrorIsUnavailable() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL)).andRespond(withServerError());
        expectKind(() -> client.chat(MESSAGES, FORMAT, 0.1), LlmException.Kind.UNAVAILABLE);
    }

    @Test
    void tooManyRequestsIsUnavailable() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL)).andRespond(withTooManyRequests());
        expectKind(() -> client.chat(MESSAGES, FORMAT, 0.1), LlmException.Kind.UNAVAILABLE);
    }

    @Test
    void notFoundIsMisconfigured() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL)).andRespond(withResourceNotFound());
        expectKind(() -> client.chat(MESSAGES, FORMAT, 0.1), LlmException.Kind.MISCONFIGURED);
    }

    @Test
    void timeoutIsUnavailable() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException("Read timed out")));
        expectKind(() -> client.chat(MESSAGES, FORMAT, 0.1), LlmException.Kind.UNAVAILABLE);
    }

    @Test
    void connectionRefusedIsUnavailable() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL)).andRespond(withException(new ConnectException("refused")));
        expectKind(() -> client.chat(MESSAGES, FORMAT, 0.1), LlmException.Kind.UNAVAILABLE);
    }

    @Test
    void truncatedReplyIsUnavailable() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL)).andRespond(withSuccess(reply("{\"a\":", "length"), MediaType.APPLICATION_JSON));
        expectKind(() -> client.chat(MESSAGES, FORMAT, 0.1), LlmException.Kind.UNAVAILABLE);
    }

    @Test
    void blankContentIsUnavailable() {
        LlmClient client = client(URL, "");
        server.expect(requestTo(URL)).andRespond(withSuccess(reply("  ", "stop"), MediaType.APPLICATION_JSON));
        expectKind(() -> client.chat(MESSAGES, FORMAT, 0.1), LlmException.Kind.UNAVAILABLE);
    }

    @Test
    void blankUrlIsMisconfigured() {
        LlmClient client = client("", "");
        server.expect(never(), requestTo(URL));
        expectKind(() -> client.chat(MESSAGES, FORMAT, 0.1), LlmException.Kind.MISCONFIGURED);
        server.verify();
    }

    private static void expectKind(ThrowingCallable call, LlmException.Kind kind) {
        assertThatThrownBy(call).isInstanceOf(LlmException.class).extracting("kind").isEqualTo(kind);
    }
}
