import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Local delivery double for Java, matching stubs/README.md:
 * - 100 ms simulated delay
 * - appends JSONL entry to DELIVERY_MOCK_LOG (default: delivery-mock.jsonl) with fsync
 * - DELIVERY_MOCK_FAIL=email   -> simulates SMTP 451 failure
 * - DELIVERY_MOCK_FAIL=webhook -> simulates HTTP 503 with error / error_description
 */
public final class DeliveryMock {

    private static final long DELAY_MILLIS = 100L;

    private DeliveryMock() {
    }

    public static String sendEmail(String from, String to, String subject, byte[] attachment) {
        if (attempt("email")) {
            throw new SmtpMockException(451, "Simulated SMTP failure");
        }
        return "Message accepted by delivery mock";
    }

    public static WebhookResponse postWebhook(String url, String jsonPayload) {
        boolean failed = attempt("webhook");
        if (failed) {
            return new WebhookResponse(
                    503,
                    "{\"error\":\"MOCK_UNAVAILABLE\",\"error_description\":\"Simulated webhook failure\"}",
                    true
            );
        }
        return new WebhookResponse(
                200,
                "{\"result\":{\"file\":{\"id\":501},\"messageId\":701}}",
                false
        );
    }

    private static boolean attempt(String channel) {
        try {
            Thread.sleep(DELAY_MILLIS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during mock delivery delay", exception);
        }
        return recordAttempt(channel);
    }

    private static boolean recordAttempt(String channel) {
        String failChannel = System.getenv("DELIVERY_MOCK_FAIL");
        boolean failed = channel.equals(failChannel);

        String timestamp = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        String outcome = failed ? "failed" : "accepted";
        String line = "{\"timestamp\":\"" + timestamp
                + "\",\"channel\":\"" + channel
                + "\",\"outcome\":\"" + outcome + "\"}\n";

        String logEnv = System.getenv("DELIVERY_MOCK_LOG");
        Path journalPath = Path.of((logEnv == null || logEnv.isBlank()) ? "delivery-mock.jsonl" : logEnv);

        byte[] bytes = line.getBytes(StandardCharsets.UTF_8);
        try (FileChannel fileChannel = FileChannel.open(
                journalPath,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.APPEND
        )) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) {
                fileChannel.write(buffer);
            }
            fileChannel.force(true);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to write delivery mock journal: " + journalPath, exception);
        }

        return failed;
    }

    public record WebhookResponse(
            int statusCode,
            String body,
            boolean definitelyNotAccepted
    ) {
        public WebhookResponse raiseForStatus() {
            if (statusCode >= 400) {
                throw new WebhookHttpException(this);
            }
            return this;
        }
    }

    public static class SmtpMockException extends RuntimeException {
        private final int smtpCode;

        public SmtpMockException(int smtpCode, String message) {
            super("SMTP " + smtpCode + ": " + message);
            this.smtpCode = smtpCode;
        }

        public int getSmtpCode() {
            return smtpCode;
        }
    }

    public static class WebhookHttpException extends RuntimeException {
        private final WebhookResponse response;

        public WebhookHttpException(WebhookResponse response) {
            super("Simulated webhook returned HTTP " + response.statusCode());
            this.response = response;
        }

        public WebhookResponse getResponse() {
            return response;
        }
    }
}
