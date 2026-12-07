package Eugenezzf.sender.report.dto;

public record AcceptedReport(
        String runId,
        CsvSummary summary
) {
}