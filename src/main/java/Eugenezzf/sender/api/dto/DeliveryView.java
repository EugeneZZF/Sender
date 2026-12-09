package Eugenezzf.sender.api.dto;

public record DeliveryView(
        String id,
        String recipientUser,
        String channel,
        String destination,
        String status,
        int attemptCount,
        String lastError,
        String externalReference,
        String nextAttemptAt,
        String updatedAt
) {
}