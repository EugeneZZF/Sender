package Eugenezzf.sender.report;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service 
public class ReportStorage {
    private final Path reportsDirectory;


    public ReportStorage(
            @Value("${sender.storage.directory:./data/reports}") String directory
    ) {
        this.reportsDirectory = Path.of(directory).toAbsolutePath().normalize();
    }


    public Path save(String runId, byte[] xlsxContent) throws IOException{
        Files.createDirectories(reportsDirectory);

        Path target = reportsDirectory.resolve(runId + ".xlsx");
        Path temporary = Files.createTempFile(reportsDirectory, runId + "-", ".tmp");

        try {
            Files.write(temporary, xlsxContent);

            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            return target;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public void delete(Path path) throws IOException {
        Files.deleteIfExists(path);
    }
}
