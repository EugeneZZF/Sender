package Eugenezzf.sender.delivery;

import java.time.Duration;
import java.util.Base64;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import Eugenezzf.sender.delivery.dto.DeliveryRequest;
import Eugenezzf.sender.delivery.dto.DeliveryResult;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service 
public class Bitrix24ChannelSender implements ChannelSender {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String webhookUrl;
    private final boolean mockEnabled;
    private final boolean failBitrix;

     public Bitrix24ChannelSender(
            ObjectMapper objectMapper,
            @Value("${sender.bitrix.webhook-url:http://localhost:9001/rest/1/secret/im.v2.File.upload}") String webhookUrl,
            @Value("${sender.bitrix.timeout-seconds:10}") int timeoutSeconds,
            @Value("${sender.mock.enabled:false}") boolean mockEnabled,
            @Value("${sender.mock.fail-bitrix:false}") boolean failBitrix
    ) {
        this.objectMapper = objectMapper;
        this.webhookUrl = webhookUrl;
        this.mockEnabled = mockEnabled;
        this.failBitrix = failBitrix;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(timeoutSeconds));
        requestFactory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public DeliveryChannel channel() {
        return DeliveryChannel.BITRIX24;
    }
    @Override
    public DeliveryResult send(DeliveryRequest request) {
        if (mockEnabled) {
            if (failBitrix) {
                throw new IllegalStateException("Mock Bitrix24 error: 503 сервис недоступен");
            }
            return new DeliveryResult("mock-bitrix-" + java.util.UUID.randomUUID());
        }
        String encodedFile = Base64.getEncoder().encodeToString(request.xlsxContent());
        Map<String, Object> payload = Map.of(
                "dialogId", request.destination(),
                "fields", Map.of(
                        "name", "report.xlsx",
                        "content", encodedFile,
                        "message", request.reportName()
                )
        );
        String rawResponse;
        try {
            rawResponse = restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException exception) {
            throw new IllegalStateException("Ошибка HTTP при обращении к Bitrix24: " + exception.getMessage(), exception);
        }
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new IllegalStateException("Bitrix24 вернул пустой ответ");
        }
        JsonNode body;
        try {
            body = objectMapper.readTree(rawResponse);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Bitrix24 вернул некорректный JSON", exception);
        }
        if (!body.isObject()) {
            throw new IllegalStateException("Bitrix24 вернул не JSON-объект");
        }
        JsonNode errorNode = body.get("error");
        if (errorNode != null && !errorNode.isNull() && !errorNode.asText().isBlank()) {
            String description = body.path("error_description").asText("No description");
            throw new IllegalStateException("Bitrix API error " + errorNode.asText() + ": " + description);
        }
        JsonNode result = body.get("result");
        if (result == null || !result.isObject()) {
            throw new IllegalStateException("В ответе Bitrix24 отсутствует result");
        }
        JsonNode fileId = result.path("file").get("id");
        JsonNode messageId = result.get("messageId");
        if (fileId == null || fileId.isNull() || messageId == null || messageId.isNull()) {
            throw new IllegalStateException("В ответе Bitrix24 отсутствуют file.id или messageId");
        }
        return new DeliveryResult("file:" + fileId.asText() + ",message:" + messageId.asText());
    }
}