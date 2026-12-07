package Eugenezzf.sender.report;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

import org.springframework.stereotype.Service;

import Eugenezzf.sender.queue.ReportRunRepository;
import Eugenezzf.sender.report.dto.AcceptedReport;
import Eugenezzf.sender.report.dto.ProcessedReport;
import lombok.AllArgsConstructor;

@Service 
@AllArgsConstructor 
public class ReportIntakeService {
    private final ReportService reportService;
    private final ReportStorage reportStorage;
    private final ReportRunRepository runRepository;


    public AcceptedReport accept(
            String reportName,
            String originalFilename,
            byte[] csvContent
    ) throws IOException{
        ProcessedReport processed = reportService.processCsv(csvContent);
        String runId = UUID.randomUUID().toString();
        Path artifactPath = reportStorage.save(
                runId,
                processed.xlsxContent()
        );

        try {
            runRepository.createAcceptedRun(
                    runId,
                    reportName,
                    originalFilename,
                    artifactPath,
                    processed.summary()
            );
        } catch (RuntimeException exception) {
            try {
                reportStorage.delete(artifactPath);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }

        return new AcceptedReport(runId, processed.summary());
    }
}
