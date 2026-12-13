package util;

import exception.InvalidInputException;
import model.Vehicle;
import model.VehicleType;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads vehicles from a CSV file (FileReader + BufferedReader).
 * Expected header: regNumber,ownerName,contactNo,vehicleType
 */
public final class CSVImporter {

    /** Result holder (Java record). */
    public record ParseResult(List<Vehicle> vehicles, List<String> errors) {
    }

    private CSVImporter() {
    }

    public static ParseResult readVehicles(Path file) throws IOException {
        List<Vehicle> vehicles = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new FileReader(file.toFile()))) {
            String line = in.readLine();               // header
            int lineNo = 1;
            while ((line = in.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) {
                    continue;
                }
                try {
                    List<String> c = parseLine(line);
                    if (c.size() < 4) {
                        throw new InvalidInputException("expected 4 columns but found " + c.size());
                    }
                    String reg = InputValidator.normalizeRegNumber(c.get(0));
                    String owner = InputValidator.validateName(c.get(1));
                    String phone = InputValidator.validatePhone(c.get(2));
                    VehicleType type = VehicleType.parse(c.get(3));
                    vehicles.add(Vehicle.create(type, 0, reg, owner, phone));
                } catch (InvalidInputException e) {
                    errors.add("Line " + lineNo + ": " + e.getMessage());
                }
            }
        }
        return new ParseResult(vehicles, errors);
    }

    /** Splits one CSV line, honouring "quoted, fields" and doubled quotes. */
    static List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else if (ch == '"') {
                    inQuotes = false;
                } else {
                    cur.append(ch);
                }
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                fields.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        fields.add(cur.toString().trim());
        return fields;
    }
}
