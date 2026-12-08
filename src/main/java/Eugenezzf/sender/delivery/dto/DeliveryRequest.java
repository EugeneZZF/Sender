package Eugenezzf.sender.delivery.dto;

public record DeliveryRequest(
        String destination,
        String reportName,
        byte[] xlsxContent
) {
}