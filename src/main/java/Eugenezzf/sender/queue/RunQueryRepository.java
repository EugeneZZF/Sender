package Eugenezzf.sender.queue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import Eugenezzf.sender.api.dto.DeliveryView;
import Eugenezzf.sender.api.dto.RunView;

@Repository
public class RunQueryRepository {

    private final JdbcTemplate jdbcTemplate;

    public RunQueryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<RunView> findRunById(String runId) {
        List<RunView> runs = jdbcTemplate.query("""
                SELECT id, report_name, original_filename, status,
                       data_rows, column_count, created_at
                FROM report_runs
                WHERE id = ?
                """,
                (rs, rowNum) -> {
                    String id = rs.getString("id");
                    return new RunView(
                            id,
                            rs.getString("report_name"),
                            rs.getString("original_filename"),
                            rs.getString("status"),
                            rs.getInt("data_rows"),
                            rs.getInt("column_count"),
                            rs.getString("created_at"),
                            "/runs/" + id,
                            "/runs/" + id + "/file",
                            findDeliveriesByRunId(id)
                    );
                },
                runId
        );

        return runs.stream().findFirst();
    }

    public List<RunView> searchRuns(String reportName, String recipient, int limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT DISTINCT r.id, r.created_at
                FROM report_runs r
                LEFT JOIN deliveries d ON d.run_id = r.id
                WHERE 1 = 1
                """);
        List<Object> params = new ArrayList<>();

        if (reportName != null && !reportName.isBlank()) {
            sql.append(" AND r.report_name = ?");
            params.add(reportName.strip());
        }
        if (recipient != null && !recipient.isBlank()) {
            sql.append(" AND d.recipient_user = ?");
            params.add(recipient.strip());
        }

        sql.append(" ORDER BY r.created_at DESC LIMIT ?");
        params.add(limit);

        List<String> runIds = jdbcTemplate.query(
                sql.toString(),
                (rs, rowNum) -> rs.getString("id"),
                params.toArray()
        );

        List<RunView> result = new ArrayList<>();
        for (String id : runIds) {
            findRunById(id).ifPresent(result::add);
        }
        return result;
    }

    public Optional<RunArtifact> findArtifactByRunId(String runId) {
        List<RunArtifact> found = jdbcTemplate.query("""
                SELECT report_name, artifact_path
                FROM report_runs
                WHERE id = ?
                """,
                (rs, rowNum) -> new RunArtifact(
                        rs.getString("report_name"),
                        rs.getString("artifact_path")
                ),
                runId
        );
        return found.stream().findFirst();
    }

    @Transactional
    public int retryFailedDeliveries(String runId) {
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM report_runs WHERE id = ?",
                Integer.class,
                runId
        );
        if (exists == null || exists == 0) {
            return -1; // запуск не найден
        }

        String now = Instant.now().toString();
        // Сбрасываем attempt_count в 0, чтобы воркер снова сделал полный цикл попыток
        int requeued = jdbcTemplate.update("""
                UPDATE deliveries
                SET status = 'QUEUED',
                    attempt_count = 0,
                    next_attempt_at = ?,
                    last_error = NULL,
                    updated_at = ?
                WHERE run_id = ?
                  AND status = 'FAILED'
                """,
                now,
                now,
                runId
        );

        if (requeued > 0) {
            jdbcTemplate.update(
                    "UPDATE report_runs SET status = 'IN_PROGRESS' WHERE id = ?",
                    runId
            );
        }

        return requeued;
    }

    private List<DeliveryView> findDeliveriesByRunId(String runId) {
        return jdbcTemplate.query("""
                SELECT id, recipient_user, channel, destination, status,
                       attempt_count, last_error, external_reference,
                       next_attempt_at, updated_at
                FROM deliveries
                WHERE run_id = ?
                ORDER BY recipient_user ASC, channel ASC
                """,
                (rs, rowNum) -> new DeliveryView(
                        rs.getString("id"),
                        rs.getString("recipient_user"),
                        rs.getString("channel"),
                        rs.getString("destination"),
                        rs.getString("status"),
                        rs.getInt("attempt_count"),
                        rs.getString("last_error"),
                        rs.getString("external_reference"),
                        rs.getString("next_attempt_at"),
                        rs.getString("updated_at")
                ),
                runId
        );
    }

    public record RunArtifact(String reportName, String artifactPath) {
    }
}