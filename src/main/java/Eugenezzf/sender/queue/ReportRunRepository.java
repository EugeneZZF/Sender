package Eugenezzf.sender.queue;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import Eugenezzf.sender.delivery.dto.DeliveryTarget;
import Eugenezzf.sender.report.dto.CsvSummary;

@Repository
public class ReportRunRepository {

    private final JdbcTemplate jdbcTemplate;

    public ReportRunRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void createAcceptedRun(
            String runId,
            String reportName,
            String originalFilename,
            Path artifactPath,
            CsvSummary summary,
            List<DeliveryTarget> targets
    ) {
        String now = Instant.now().toString();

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
                "QUEUED",
                now
        );

        for (DeliveryTarget target : targets) {
            jdbcTemplate.update("""
                    INSERT INTO deliveries (
                        id, run_id, recipient_user, channel, destination,
                        status, attempt_count, next_attempt_at, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    UUID.randomUUID().toString(),
                    runId,
                    target.recipientUser(),
                    target.channel().name(),
                    target.destination(),
                    "QUEUED",
                    0,
                    now,
                    now,
                    now
            );
        }
    }
}