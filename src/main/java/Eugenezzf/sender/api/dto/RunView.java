package Eugenezzf.sender.api.dto;

import java.util.List;

public record RunView(
        String runId,
        String reportName,
        String originalFilename,
        String status,
        int dataRows,
        int columnCount,
        String createdAt,
        String statusUrl,
        String fileUrl,
        List<DeliveryView> deliveries
) {
}