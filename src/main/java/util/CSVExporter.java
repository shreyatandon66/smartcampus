package util;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Writes data to CSV files using FileWriter + BufferedWriter. */
public final class CSVExporter {

    private CSVExporter() {
    }

    /**
     * GENERIC method: writes any list of rows, converting each row to columns with a lambda.
     *
     * @return the number of data rows written
     */
    public static <T> int export(Path file, List<String> header, List<T> rows,
                                 Function<T, List<String>> rowMapper) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (BufferedWriter out = new BufferedWriter(new FileWriter(file.toFile()))) {
            out.write(toLine(header));
            out.newLine();
            for (T row : rows) {
                out.write(toLine(rowMapper.apply(row)));
                out.newLine();
            }
        }
        return rows.size();
    }

    static String toLine(List<String> columns) {
        return columns.stream().map(CSVExporter::escape).collect(Collectors.joining(","));
    }

    /** Quotes a field when it contains a comma, quote or line break. */
    static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
