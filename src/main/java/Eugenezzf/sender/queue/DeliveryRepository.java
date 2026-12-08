package Eugenezzf.sender.queue;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import Eugenezzf.sender.delivery.DeliveryChannel;
import Eugenezzf.sender.queue.dto.DeliveryTask;
import lombok.AllArgsConstructor;

@Repository 
@AllArgsConstructor 
public class DeliveryRepository {
    private final JdbcTemplate jdbcTemplate;

    @Transactional 
    public Optional<DeliveryTask> claimNextDueDelivery(){
        String now = Instant.now().toString();

        List<DeliveryTask> found = jdbcTemplate.query("""
                SELECT d.id, d.run_id, r.report_name, r.artifact_path,
                       d.recipient_user, d.channel, d.destination, d.attempt_count
                FROM deliveries d
                JOIN report_runs r ON r.id = d.run_id
                WHERE d.status = 'QUEUED'
                  AND (d.next_attempt_at IS NULL OR d.next_attempt_at <= ?)
                ORDER BY d.next_attempt_at ASC, d.created_at ASC
                LIMIT 1
                """,
                (rs, rowNum) -> new DeliveryTask(
                        rs.getString("id"),
                        rs.getString("run_id"),
                        rs.getString("report_name"),
                        rs.getString("artifact_path"),
                        rs.getString("recipient_user"),
                        DeliveryChannel.valueOf(rs.getString("channel")),
                        rs.getString("destination"),
                        rs.getInt("attempt_count") + 1
                ),
                now
        );

        if (found.isEmpty()) {
            return Optional.empty();
        }

        DeliveryTask task = found.get(0);
        jdbcTemplate.update("""
                UPDATE deliveries
                SET status = 'SENDING',
                    attempt_count = ?,
                    updated_at = ?
                WHERE id = ?
                """,
                task.attemptCount(),
                now,
                task.id()
        );
        refreshRunStatus(task.runId());
        return Optional.of(task);
    }


    @Transactional
    public void markSent(String deliveryId, String runId, String externalReference) {
        String now = Instant.now().toString();
        jdbcTemplate.update("""
                UPDATE deliveries
                SET status = 'SENT',
                    external_reference = ?,
                    last_error = NULL,
                    next_attempt_at = NULL,
                    updated_at = ?
                WHERE id = ?
                """,
                externalReference,
                now,
                deliveryId
        );
        refreshRunStatus(runId);
    }

    @Transactional
    public void markFailure(
            String deliveryId,
            String runId,
            int attemptCount,
            int maxAttempts,
            String errorMessage,
            Instant nextAttemptAt
    ) {
        String now = Instant.now().toString();
        boolean canRetry = attemptCount < maxAttempts;
        jdbcTemplate.update("""
                UPDATE deliveries
                SET status = ?,
                    last_error = ?,
                    next_attempt_at = ?,
                    updated_at = ?
                WHERE id = ?
                """,
                canRetry ? "QUEUED" : "FAILED",
                errorMessage,
                canRetry ? nextAttemptAt.toString() : null,
                now,
                deliveryId
        );
        refreshRunStatus(runId);
    }

    public void refreshRunStatus(String runId) {
        List<String> statuses = jdbcTemplate.queryForList(
                "SELECT status FROM deliveries WHERE run_id = ?",
                String.class,
                runId
        );
        if (statuses.isEmpty()) {
            return;
        }
        boolean hasActive = statuses.stream().anyMatch(s -> s.equals("QUEUED") || s.equals("SENDING"));
        boolean hasSent = statuses.stream().anyMatch(s -> s.equals("SENT"));
        boolean hasFailed = statuses.stream().anyMatch(s -> s.equals("FAILED"));
        String runStatus;
        if (hasActive) {
            runStatus = "IN_PROGRESS";
        } else if (hasSent && !hasFailed) {
            runStatus = "COMPLETED";
        } else if (hasSent) {
            runStatus = "PARTIAL_FAILED";
        } else {
            runStatus = "FAILED";
        }
        jdbcTemplate.update(
                "UPDATE report_runs SET status = ? WHERE id = ?",
                runStatus,
                runId
        );
    }

}
