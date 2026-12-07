package Eugenezzf.sender.queue;

import java.nio.file.Path;
import java.time.Instant;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import Eugenezzf.sender.report.dto.CsvSummary;

@Repository
public class ReportRunRepository {

    private final JdbcTemplate jdbcTemplate;

    public ReportRunRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void createAcceptedRun(
            String runId,
            String reportName,
            String originalFilename,
            Path artifactPath,
            CsvSummary summary
    ) {
        jdbcTemplate.update("""
                INSERT INTO report_runs (
                    id, report_name, original_filename, artifact_path,
                    data_rows, column_count, status, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                runId,
                reportName,
                originalFilename,
                artifactPath.toString(),
                summary.dataRows(),
                summary.columns(),
                "ACCEPTED",
                Instant.now().toString()
        );
    }
}