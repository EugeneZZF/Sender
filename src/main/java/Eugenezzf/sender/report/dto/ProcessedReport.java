package Eugenezzf.sender.report.dto;

public record ProcessedReport(
        byte[] xlsxContent,
        CsvSummary summary
) {
}