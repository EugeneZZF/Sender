package Eugenezzf.sender.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import Eugenezzf.sender.api.dto.RunView;
import Eugenezzf.sender.queue.RunQueryRepository;

@RestController
@RequestMapping("/runs")
public class RunController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final RunQueryRepository runQueryRepository;

    public RunController(RunQueryRepository runQueryRepository) {
        this.runQueryRepository = runQueryRepository;
    }

    @Operation(summary = "Статус запуска и всех его доставок")
    @GetMapping("/{runId}")
    public ResponseEntity<?> getRun(@PathVariable String runId) {
        return runQueryRepository.findRunById(runId)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Запуск отчёта не найден")));
    }

    @Operation(summary = "Поиск запусков по названию отчёта и/или получателю")
    @GetMapping
    public ResponseEntity<?> searchRuns(
            @RequestParam(required = false) String reportName,
            @RequestParam(required = false) String recipient,
            @RequestParam(defaultValue = "20") int limit
    ) {
        if ((reportName == null || reportName.isBlank())
                && (recipient == null || recipient.isBlank())) {
            return ResponseEntity.unprocessableEntity()
                    .body(Map.of("error", "Укажите reportName, recipient или оба параметра"));
        }

        int safeLimit = Math.max(1, Math.min(limit, 100));
        List<RunView> runs = runQueryRepository.searchRuns(reportName, recipient, safeLimit);

        return ResponseEntity.ok(Map.of(
                "count", runs.size(),
                "runs", runs
        ));
    }

    @Operation(summary = "Скачать сохранённый XLSX-файл запуска")
    @GetMapping("/{runId}/file")
    public ResponseEntity<?> downloadFile(@PathVariable String runId) {
        Optional<RunQueryRepository.RunArtifact> found = runQueryRepository.findArtifactByRunId(runId);
        if (found.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Запуск отчёта не найден"));
        }

        RunQueryRepository.RunArtifact artifact = found.get();
        Path path = Path.of(artifact.artifactPath());
        if (!Files.exists(path)) {
            return ResponseEntity.status(HttpStatus.GONE)
                    .body(Map.of("error", "XLSX-файл запуска больше недоступен"));
        }

        try {
            byte[] content = Files.readAllBytes(path);
            ContentDisposition disposition = ContentDisposition.attachment()
                    .filename(artifact.reportName() + ".xlsx", StandardCharsets.UTF_8)
                    .build();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .contentType(XLSX_MEDIA_TYPE)
                    .body(content);
        } catch (IOException exception) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Не удалось прочитать XLSX-файл"));
        }
    }

    @Operation(summary = "Повторить только упавшие (FAILED) доставки запуска")
    @PostMapping("/{runId}/retry-failed")
    public ResponseEntity<?> retryFailed(@PathVariable String runId) {
        int requeued = runQueryRepository.retryFailedDeliveries(runId);
        if (requeued == -1) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Запуск отчёта не найден"));
        }
        if (requeued == 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "В этом запуске нет упавших доставок для повтора"));
        }

        RunView updated = runQueryRepository.findRunById(runId).orElseThrow();
        return ResponseEntity.accepted().body(Map.of(
                "requeued", requeued,
                "run", updated
        ));
    }
}