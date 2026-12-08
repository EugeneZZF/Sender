package Eugenezzf.sender.queue.dto;

import Eugenezzf.sender.delivery.DeliveryChannel;

public record DeliveryTask(
        String id,
        String runId,
        String reportName,
        String artifactPath,
        String recipientUser,
        DeliveryChannel channel,
        String destination,
        int attemptCount
) {
}