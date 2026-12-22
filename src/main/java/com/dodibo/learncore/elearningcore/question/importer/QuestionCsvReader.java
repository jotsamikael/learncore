package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.exception.OperationNotPermittedException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns an uploaded CSV file into question rows. Accepts what spreadsheets really produce: comma,
 * semicolon (French Excel) or tab as separator, and UTF-8, UTF-16 ("Unicode Text") or Windows-1252.
 */
@Component
class QuestionCsvReader {

    static final int MAX_ROWS = 500;

    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");
    private static final char BOM = '\uFEFF';

    List<QuestionCsvRow> read(byte[] content) {
        if (content.length >= 2 && content[0] == 'P' && content[1] == 'K') {
            throw new OperationNotPermittedException(
                    "This is an Excel workbook. In Excel, use Save As and choose \"CSV UTF-8\", then upload that file");
        }
        String text = decode(content);
        if (text.isBlank()) {
            throw new OperationNotPermittedException("The file is empty");
        }

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(detectDelimiter(text))
                .setIgnoreEmptyLines(false) // keeps record numbers equal to spreadsheet row numbers
                .get();
        try (CSVParser parser = CSVParser.parse(new StringReader(text), format)) {
            List<String> columns = null;
            List<QuestionCsvRow> rows = new ArrayList<>();
            for (CSVRecord csvRecord : parser) {
                if (columns == null) {
                    columns = readHeader(csvRecord);
                    continue;
                }
                QuestionCsvRow row = toRow(csvRecord, columns);
                if (row.cells().isEmpty() && !row.hasExtraCells()) {
                    continue;
                }
                rows.add(row);
                if (rows.size() > MAX_ROWS) {
                    throw new OperationNotPermittedException("The file has more than " + MAX_ROWS
                            + " questions. Split it into several files");
                }
            }
            if (rows.isEmpty()) {
                throw new OperationNotPermittedException("The file has a header but no questions");
            }
            return rows;
        } catch (IOException | UncheckedIOException exception) {
            throw new OperationNotPermittedException(
                    "The file is not a valid CSV. Check that every opening quote (\") has a closing quote: "
                            + exception.getMessage());
        }
    }

    private static List<String> readHeader(CSVRecord header) {
        List<String> columns = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String name : header) {
            if (name.isBlank()) {
                columns.add(null);
                continue;
            }
            String column = QuestionCsvColumns.canonicalName(name).orElse(null);
            columns.add(column);
            if (column == null) {
                unknown.add(name.trim());
            } else if (!seen.add(column)) {
                throw new OperationNotPermittedException("Column \"" + column + "\" appears more than once");
            }
        }
        List<String> missing = QuestionCsvColumns.REQUIRED.stream().filter(c -> !seen.contains(c)).toList();
        if (!missing.isEmpty()) {
            throw new OperationNotPermittedException("The first row must contain the column names. Missing: "
                    + String.join(", ", missing));
        }
        if (!unknown.isEmpty()) {
            throw new OperationNotPermittedException("Unknown columns: " + String.join(", ", unknown)
                    + ". Use the names from the sample file");
        }
        return columns;
    }

    private static QuestionCsvRow toRow(CSVRecord csvRecord, List<String> columns) {
        Map<String, String> cells = new HashMap<>();
        boolean extraCells = false;
        for (int i = 0; i < csvRecord.size(); i++) {
            String value = csvRecord.get(i).strip();
            if (value.isEmpty()) {
                continue;
            }
            String column = i < columns.size() ? columns.get(i) : null;
            if (column == null) {
                extraCells = true;
            } else {
                cells.put(column, value);
            }
        }
        return new QuestionCsvRow((int) csvRecord.getRecordNumber(), cells, extraCells);
    }

    private static String decode(byte[] content) {
        String text;
        if (startsWith(content, 0xFF, 0xFE)) {
            text = new String(content, StandardCharsets.UTF_16LE);
        } else if (startsWith(content, 0xFE, 0xFF)) {
            text = new String(content, StandardCharsets.UTF_16BE);
        } else {
            try {
                // A new decoder reports malformed input instead of replacing it.
                text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            } catch (CharacterCodingException exception) {
                text = new String(content, WINDOWS_1252);
            }
        }
        return !text.isEmpty() && text.charAt(0) == BOM ? text.substring(1) : text;
    }

    private static boolean startsWith(byte[] content, int first, int second) {
        return content.length >= 2 && (content[0] & 0xFF) == first && (content[1] & 0xFF) == second;
    }

    /** Column names contain no separators, so the most frequent one in the header is the right one. */
    private static char detectDelimiter(String text) {
        String header = text.lines().findFirst().orElse("");
        char best = ',';
        long bestCount = 0;
        for (char candidate : new char[]{',', ';', '\t'}) {
            long count = header.chars().filter(c -> c == candidate).count();
            if (count > bestCount) {
                best = candidate;
                bestCount = count;
            }
        }
        return best;
    }
}
