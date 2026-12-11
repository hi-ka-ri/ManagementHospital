package ra.demo.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiLlmClientTest {

    private MockRestServiceServer mockServer;
    private GeminiLlmClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://mock.gemini.local/v1beta");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiLlmClient(
                builder.build(),
                new ObjectMapper(),
                "fake-test-api-key",
                "gemini-3.8-flash",
                2,
                0L
        );
    }

    @Test
    void generateReply_shouldSendKeyInHeaderAndReturnParsedText() {
        String responseJson = """
                {
                  "candidates": [
                    { "content": { "parts": [ { "text": "Kết quả tra cứu mẫu" } ] } }
                  ]
                }
                """;

        mockServer.expect(requestTo("https://mock.gemini.local/v1beta/models/gemini-3.8-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "fake-test-api-key"))
                .andExpect(requestTo(not(containsString("key="))))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        String result = client.generateReply("system rule", "user query");

        assertEquals("Kết quả tra cứu mẫu", result);
        mockServer.verify();
    }

    @Test
    void generateReply_shouldRetryOnServerErrorAndSucceed() {
        String responseJson = """
                {
                  "candidates": [
                    { "content": { "parts": [ { "text": "Thành công sau retry" } ] } }
                  ]
                }
                """;

        mockServer.expect(requestTo("https://mock.gemini.local/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        mockServer.expect(requestTo("https://mock.gemini.local/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        String result = client.generateReply("system rule", "user query");

        assertEquals("Thành công sau retry", result);
        mockServer.verify();
    }

    @Test
    void generateReply_shouldNotRetryOnBadRequest400() {
        mockServer.expect(times(1), requestTo("https://mock.gemini.local/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withBadRequest());

        assertThrows(LlmClientException.class, () -> client.generateReply("system rule", "user query"));
        mockServer.verify();
    }

    @Test
    void generateReply_shouldNotRetryOnNotFound404AndReportHttp404() {
        mockServer.expect(times(1), requestTo("https://mock.gemini.local/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        LlmClientException ex = assertThrows(LlmClientException.class,
                () -> client.generateReply("system rule", "user query"));
        assertTrue(ex.getMessage().contains("404"));
        mockServer.verify();
    }

    @Test
    void generateReply_shouldFailAfterExhaustingRetriesOn503() {
        mockServer.expect(times(3), requestTo("https://mock.gemini.local/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThrows(LlmClientException.class, () -> client.generateReply("system rule", "user query"));
        mockServer.verify();
    }
}
