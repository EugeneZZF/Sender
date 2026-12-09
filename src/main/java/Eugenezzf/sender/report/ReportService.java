package Eugenezzf.sender.report;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;



import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import java.io.ByteArrayOutputStream;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;

import Eugenezzf.sender.report.dto.CsvSummary;
import Eugenezzf.sender.report.dto.ProcessedReport;

@Service
public class ReportService {

    private static final int MAX_FILE_BYTES = 25 * 1024 * 1024;//25 mb если потребуется
    private static final int MAX_ROWS = 1_048_576; // 1 лист огранич

    public CsvSummary validateCsv(byte[] content) {
         if (content == null || content.length == 0) {
            throw new IllegalArgumentException("CSV-файл пустой");
        }
          if (content.length > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("CSV-файл больше 25 МиБ");
        }

        String csvText = decodeUtf8(content);
          if (csvText.startsWith("\uFEFF")) {
            csvText = csvText.substring(1); // убираем UTF-8 BOM, если он есть
        }

        CSVFormat format = CSVFormat.RFC4180.builder()
                .setIgnoreEmptyLines(false)
                .get();
        
        try(CSVParser parser = CSVParser.parse(csvText, format)) {
            Iterator<CSVRecord> rows = parser.iterator();

            if (!rows.hasNext()) {
                throw new IllegalArgumentException("В CSV нет строки заголовков");
            }

            CSVRecord headerRow = rows.next();
            List<String> headers = new ArrayList<>();
            Set<String> uniqueHeaders = new HashSet<>();
            // проверяем хедеры
            for (String value : headerRow) {
                String header = value.strip();
                String normalized = header.toLowerCase(Locale.ROOT);

                if (normalized.isEmpty()) {
                    throw new IllegalArgumentException(
                            "В заголовке есть пустое имя столбца"
                    );
                }

                if (!uniqueHeaders.add(normalized)) {
                    throw new IllegalArgumentException(
                            "В заголовке повторяется столбец: " + header
                    );
                }

                headers.add(header);

                
            }
            int totalRows = 1;
            // бежим по оставшимся строкам
            while (rows.hasNext()) {
                CSVRecord row = rows.next();
                totalRows++;

                if (totalRows > MAX_ROWS) {
                    throw new IllegalArgumentException(
                            "Превышен лимит XLSX: 1 048 576 строк с заголовком"
                    );
                }

                if (row.size() != headers.size()) {
                    throw new IllegalArgumentException(
                            "В строке " + totalRows + " столбцов: " + row.size()
                                    + ", ожидалось: " + headers.size()
                    );
                }

                if (row.size() == 1 && row.get(0).isEmpty()) {
                    throw new IllegalArgumentException(
                            "В CSV найдена пустая строка: " + totalRows
                    );
                }

            }
            return new CsvSummary(
                    List.copyOf(headers),
                    totalRows - 1,
                    headers.size()
            );

        } catch (IOException | UncheckedIOException | IllegalStateException exception) {
            throw new IllegalArgumentException("Не удалось разобрать CSV", exception);
        }
    }

    private String decodeUtf8(byte[] content) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException(
                    "CSV должен быть в кодировке UTF-8",
                    exception
            );
        }
    }


    public byte[] createXlsx(byte[] content) {
        validateCsv(content);
        return createXlsxValidated(content);
    }

    public ProcessedReport processCsv(byte[] content) {
        CsvSummary summary = validateCsv(content);
        return new ProcessedReport(
                createXlsxValidated(content),
                summary
        );
    }

    private byte[] createXlsxValidated(byte[] content){
        String csvText = decodeUtf8(content);
        // Нивидимый символ
        if (csvText.startsWith("\uFEFF")) {
            csvText = csvText.substring(1);
        }

        SXSSFWorkbook workbook = new SXSSFWorkbook(100);

        try (workbook; CSVParser parser = CSVParser.parse(csvText, 
            CSVFormat.RFC4180.builder()
            .setIgnoreEmptyLines(false)
            .build()
        ); 
        ByteArrayOutputStream output = new ByteArrayOutputStream()) 
        {
            Sheet sheet = workbook.createSheet("Report");
            int rowNumber = 0;

            for (CSVRecord csvRecord : parser) 
                {
                    Row row = sheet.createRow(rowNumber++);
                    for (int columnNumber = 0; columnNumber < csvRecord.size(); columnNumber++) 
                        {
                // Ячейки записываются как текст, чтобы CSV-значение,
                // начинающееся с "=", не стало формулой Excel.
                            row.createCell(columnNumber, CellType.STRING).setCellValue(csvRecord.get(columnNumber));
                        }
                }

            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось создать XLSX-файл", exception);
        } finally {
            workbook.dispose();
        }
    }
}
