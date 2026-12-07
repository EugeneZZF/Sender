package Eugenezzf.sender.report.dto;

import java.util.List;

public record CsvSummary(
        List<String> headers,
        int dataRows,
        int columns
) {
}