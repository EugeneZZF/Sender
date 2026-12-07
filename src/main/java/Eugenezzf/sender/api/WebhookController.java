package Eugenezzf.sender.api;

import java.io.IOException;
import java.util.Map;

// import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

// import Eugenezzf.sender.report.CsvSummary;
// import Eugenezzf.sender.report.ReportService;
import Eugenezzf.sender.report.dto.AcceptedReport;
import Eugenezzf.sender.report.ReportIntakeService;
import org.springframework.dao.DataAccessException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@RestController 
@RequestMapping ("/webhook")
public class WebhookController {

    private final ReportIntakeService reportIntakeService;
    private final ObjectMapper objectMapper;

    public WebhookController(
            ReportIntakeService reportIntakeService,
            ObjectMapper objectMapper
    ) {
        this.reportIntakeService = reportIntakeService;
        this.objectMapper = objectMapper;
    }

    

    @Operation(
            summary = "Принять CSV-отчёт",
            description = "Проверяет CSV, создаёт XLSX, сохраняет файл и регистрирует запуск"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Отчёт сохранён и принят"),
            @ApiResponse(responseCode = "400", description = "Некорректное имя или расширение файла"),
            @ApiResponse(responseCode = "422", description = "Неверный header или CSV"),
            @ApiResponse(responseCode = "500", description = "Не удалось сохранить отчёт")
    })
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> receiveReport(
        @Parameter(
                description = "Название отчёта",
                schema = @Schema(type = "string", example = "Продажи за день")
        )
        @RequestPart("name") String reportName,
        @Parameter(
                description = "JSON с форматом уведомления",
                schema = @Schema(
                        type = "string",
                        defaultValue = "{\"notification_format\":\"CSV\"}"
                )
        )
        @RequestPart("header") String headerJson,
        @Parameter(
                description = "CSV-файл отчёта",
                schema = @Schema(type = "string", format = "binary")
        )
        @RequestPart("files") MultipartFile csvFile
    ){
        // Проверка на валидность названия
        if(reportName.isBlank()){
            return ResponseEntity.badRequest().body(Map.of("error","Поле не должно быть пустым"));
        }
        // Проверка на пустоту
        // if(csvFile.isEmpty()){
        //      return ResponseEntity.badRequest()
        //             .body(Map.of("error", "CSV-файл пустой"));
        // }

        String filename = csvFile.getOriginalFilename();
        // Проверка на расширение
        if (filename == null || !filename.toLowerCase().endsWith(".csv")) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Ожидается файл с расширением .csv"));
        }

        SupersetHeader header;
        try {
            header = objectMapper.readValue(headerJson, SupersetHeader.class);
        } catch (JacksonException exception) {
            return ResponseEntity.unprocessableEntity()
                    .body(Map.of("error", "Поле header содержит некорректный JSON"));
        }

        if (header.notificationFormat() == null || !header.notificationFormat().equalsIgnoreCase("CSV")) {
            return ResponseEntity.unprocessableEntity()
                    .body(Map.of("error", "Поддерживается только формат CSV"));
        }


        //тут дальше
        byte[] csvContent;
        try {
            csvContent = csvFile.getBytes();
        } catch (IOException exception) {
            return ResponseEntity.internalServerError()
                .body(Map.of("error", "Не удалось прочитать загруженный файл"));
                }

        try {
            AcceptedReport accepted = reportIntakeService.accept(
                    reportName,
                    filename,
                    csvContent
            );

            return ResponseEntity.accepted().body(Map.of(
                    "run_id", accepted.runId(),
                    "status", "ACCEPTED",
                    "report_name", reportName,
                    "data_rows", accepted.summary().dataRows(),
                    "columns", accepted.summary().columns()
            ));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.unprocessableEntity()
            .body(Map.of("error", exception.getMessage()));
        } catch (IOException | DataAccessException | IllegalStateException exception) {
            return ResponseEntity.internalServerError()
            .body(Map.of("error", "Не удалось сохранить отчёт для обработки"));
}

    }
}
