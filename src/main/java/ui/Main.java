package ui;

import config.DatabaseConnection;
import exception.*;
import model.ParkingRecord;
import model.ParkingSlot;
import model.Vehicle;
import model.VehicleType;
import service.ParkingService;
import service.ReportService;
import util.InputValidator;
import util.RecordComparators;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Scanner;

/** Console user interface. It only talks to the service layer (never to JDBC directly). */
public class Main {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final Path EXPORT_DIR = Paths.get("exports");

    private final Scanner in = new Scanner(System.in);
    private final ParkingService parking = new ParkingService();
    private final ReportService reports = new ReportService();

    public static void main(String[] args) {
        new Main().run();
    }

    // ------------------------------------------------------------------ main loop

    private void run() {
        try {
            if (!DatabaseConnection.testConnection()) {
                System.out.println("\nCould not connect to the database. Please check:");
                System.out.println("  1. MySQL is running and database.sql has been imported");
                System.out.println("  2. db.user / db.password in src/main/resources/database.properties");
                return;
            }
            boolean running = true;
            while (running) {
                printMenu();
                try {
                    int choice = InputValidator.parseMenuChoice(ask("Enter your choice (1-9)"), 1, 9);
                    switch (choice) {
                        case 1: parkVehicle(); break;
                        case 2: exitVehicle(); break;
                        case 3: searchVehicle(); break;
                        case 4: viewSlots(); break;
                        case 5: viewReports(); break;
                        case 6: viewHistory(); break;
                        case 7: saveData(); break;
                        case 8: loadData(); break;
                        default: running = false;
                    }
                } catch (VehicleNotFoundException | DuplicateVehicleException | InvalidSlotException e) {
                    System.out.println("\n[!] " + e.getMessage());
                } catch (ParkingException e) {                 // any other checked application error
                    System.out.println("\n[ERROR] " + e.getMessage());
                } catch (InvalidInputException | IOException e) {
                    System.out.println("\n[INPUT/FILE ERROR] " + e.getMessage());
                }
            }
            System.out.println("\nThank you for using Smart Campus Parking. Goodbye!");
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed. Goodbye!");
        }
    }

    private void printMenu() {
        System.out.println("\n====== SMART CAMPUS PARKING ======");
        System.out.println("1. Park Vehicle");
        System.out.println("2. Exit Vehicle");
        System.out.println("3. Search Vehicle");
        System.out.println("4. View Parking Slots");
        System.out.println("5. View Occupancy Report");
        System.out.println("6. View Parking History");
        System.out.println("7. Save Data");
        System.out.println("8. Load Data");
        System.out.println("9. Exit");
        System.out.println("==================================");
    }

    // ------------------------------------------------------------------ 1. park

    /** Registers the vehicle first when it is new, then allocates a slot. */
    private void parkVehicle() throws ParkingException {
        System.out.println("\n--- Park Vehicle ---");
        String reg = InputValidator.normalizeRegNumber(ask("Registration number "));
        if (!parking.isRegistered(reg)) {
            System.out.println("New vehicle - please enter its details.");
            String owner = InputValidator.validateName(ask("Owner name"));
            String phone = InputValidator.validatePhone(ask("Contact number "));
            VehicleType type = VehicleType.parse(ask("Vehicle type (1=Bike, 2=Car, 3=Bus)"));
            Vehicle v = parking.registerVehicle(type, reg, owner, phone);
            System.out.println("Registered: " + v + "   (rate Rs. " + v.getRatePerHour() + "/hour)");
        }
        String slot = ask("Preferred slot (press Enter for automatic assignment)");
        try {
            ParkingRecord r = parking.parkVehicle(reg, slot);
            System.out.println("\nVehicle " + r.getVehicle().getRegNumber() + " parked in slot "
                    + r.getSlot().getSlotNumber() + " at " + r.getEntryTime().format(DISPLAY));
        } catch (ParkingFullException e) {
            System.out.println("\n[!] " + e.getMessage());
            if (InputValidator.isYes(ask("Add the vehicle to the waiting list? (y/n)"))) {
                parking.addToWaitingList(reg);
                System.out.println("Added to the waiting list.");
            }
        }
    }

    // ------------------------------------------------------------------ 2. exit

    private void exitVehicle() throws ParkingException {
        System.out.println("\n--- Exit Vehicle ---");
        ParkingRecord r = parking.exitVehicle(ask("Registration number"));
        Vehicle v = r.getVehicle();
        StringBuilder bill = new StringBuilder();
        bill.append("\n+------------- PARKING BILL -------------+\n");
        bill.append(String.format("| Vehicle  : %-27s |%n", v.getRegNumber()));
        bill.append(String.format("| Owner    : %-27s |%n", v.getOwnerName()));
        bill.append(String.format("| Type     : %-27s |%n", v.getType().getLabel()));
        bill.append(String.format("| Slot     : %-27s |%n", r.getSlot().getSlotNumber()));
        bill.append(String.format("| Entry    : %-27s |%n", r.getEntryTime().format(DISPLAY)));
        bill.append(String.format("| Exit     : %-27s |%n", r.getExitTime().format(DISPLAY)));
        bill.append(String.format("| Duration : %-27s |%n", ReportService.formatDuration(r.getDurationMinutes())));
        bill.append(String.format("| Billed   : %-27s |%n", r.getBillableHours() + " h x Rs. " + v.getRatePerHour()));
        bill.append(String.format("| TOTAL    : %-27s |%n", String.format("Rs. %.2f", r.getFee())));
        bill.append("+----------------------------------------+");
        System.out.println(bill);
        parking.pollNextWaiting(v.getType()).ifPresent(next -> System.out.println(
                "\nA " + v.getType().getLabel().toLowerCase() + " slot is free. Next in waiting list: "
                        + next.getRegNumber() + " (" + next.getOwnerName() + ", " + next.getContactNo()
                        + ") - please choose Park Vehicle."));
    }

    // ------------------------------------------------------------------ 3. search (+ update / delete)

    private void searchVehicle() throws ParkingException {
        System.out.println("\n--- Search Vehicle ---");
        String keyword = ask("Registration no., owner name or type (Enter = list all)");
        List<Vehicle> found = parking.searchVehicles(keyword);
        if (found.isEmpty()) {
            throw new VehicleNotFoundException("No vehicle matches '" + keyword + "'.");
        }
        System.out.println();
        for (Vehicle v : found) {
            Optional<ParkingRecord> rec = parking.findCurrentRecord(v.getRegNumber());
            String where = rec.map(r -> "PARKED in slot " + r.getSlot().getSlotNumber()
                    + " since " + r.getEntryTime().format(DISPLAY)).orElse("not parked");
            System.out.println(v + "  -> " + where);
        }
        System.out.println("\n" + found.size() + " vehicle(s) found.");

        System.out.println("\n1) Update a vehicle   2) Delete a vehicle   3) Back");
        int next = InputValidator.parseMenuChoice(ask("Choice"), 1, 3);
        if (next == 1) {
            updateVehicle();
        } else if (next == 2) {
            deleteVehicle();
        }
    }

    private void updateVehicle() throws ParkingException {
        Vehicle v = parking.findVehicle(ask("Registration number to update"));
        System.out.println("Current: " + v);
        String owner = ask("New owner name (Enter = keep)");
        String phone = ask("New contact number (Enter = keep)");
        String type = ask("New type 1=Bike 2=Car 3=Bus (Enter = keep)");
        Vehicle updated = parking.updateVehicle(v.getRegNumber(),
                owner.isBlank() ? null : owner,
                phone.isBlank() ? null : phone,
                type.isBlank() ? null : VehicleType.parse(type));
        System.out.println("Updated: " + updated);
    }

    private void deleteVehicle() throws ParkingException {
        Vehicle v = parking.findVehicle(ask("Registration number to delete"));
        int history = parking.countHistory(v.getRegNumber());
        System.out.println(v);
        if (InputValidator.isYes(ask("Delete this vehicle and its " + history + " parking record(s)? (y/n)"))) {
            parking.deleteVehicle(v.getRegNumber());
            System.out.println("Vehicle deleted.");
        } else {
            System.out.println("Cancelled.");
        }
    }

    // ------------------------------------------------------------------ 4. slots

    private void viewSlots() throws ParkingException {
        System.out.println("\n--- Parking Slots ---");
        System.out.println("1) All slots   2) Available slots   3) Occupied slots (with vehicles)   4) Waiting list");
        int choice = InputValidator.parseMenuChoice(ask("Choice"), 1, 4);
        switch (choice) {
            case 1:
                System.out.println();
                for (ParkingSlot s : parking.getAllSlots()) {
                    System.out.println(s);
                }
                break;
            case 2: show("AVAILABLE SLOTS", reports.availableSlotReport()); break;
            case 3: show("OCCUPIED SLOTS", reports.occupiedSlotReport()); break;
            default: showWaitingList();
        }
    }

    private void showWaitingList() {
        System.out.println("\n--- Waiting List (kept in memory for this session) ---");
        parking.getWaitingList().forEach((type, list) -> System.out.println(type.getLabel() + ": "
                + (list.isEmpty() ? "(empty)"
                : list.stream().map(Vehicle::getRegNumber).reduce((a, b) -> a + " -> " + b).orElse(""))));
    }

    // ------------------------------------------------------------------ 5. reports

    private void viewReports() throws ParkingException {
        System.out.println("\n--- Reports ---");
        System.out.println("1) Occupancy   2) Revenue   3) Daily   4) Vehicle type");
        int choice = InputValidator.parseMenuChoice(ask("Choice"), 1, 4);
        switch (choice) {
            case 1: show("OCCUPANCY REPORT", reports.occupancyReport()); break;
            case 2: show("REVENUE REPORT", reports.revenueReport()); break;
            case 3: dailyReport(); break;
            default: show("VEHICLE TYPE REPORT", reports.vehicleTypeReport());
        }
    }

    private void dailyReport() throws ParkingException {
        String text = ask("Date (yyyy-MM-dd, Enter = today)");
        try {
            LocalDate day = text.isBlank() ? LocalDate.now() : LocalDate.parse(text.trim());
            show("DAILY REPORT", reports.dailyReport(day));
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("Invalid date. Use the format yyyy-MM-dd.");
        }
    }

    // ------------------------------------------------------------------ 6. history

    private void viewHistory() throws ParkingException {
        System.out.println("\n--- Parking History ---");
        Comparator<ParkingRecord> order = askSortOrder();
        System.out.println("Show: 1) all vehicles  2) one vehicle");
        int mode = InputValidator.parseMenuChoice(ask("Choice"), 1, 2);
        List<ParkingRecord> records;
        if (mode == 2) {
            String reg = parking.findVehicle(ask("Registration number")).getRegNumber();
            records = reports.getHistoryOf(reg);
            records.sort(order);
        } else {
            records = reports.getHistory(order);
        }
        if (InputValidator.isYes(ask("Reverse the order? (y/n)"))) {
            Collections.reverse(records);
        }
        System.out.println();
        System.out.print(reports.historyReport(records));
    }

    private Comparator<ParkingRecord> askSortOrder() {
        System.out.println("Sort by:");
        RecordComparators.options().forEach((k, label) -> System.out.println("  " + k + ") " + label));
        return RecordComparators.byOption(InputValidator.parseMenuChoice(ask("Choice"), 1, 5));
    }

    // ------------------------------------------------------------------ 7 / 8. save and load (CSV)

    /** All data already lives in MySQL, so "Save Data" exports a CSV copy. */
    private void saveData() throws ParkingException, IOException {
        System.out.println("\n--- Save Data (export to CSV) ---");
        System.out.println("1) Parking history   2) Revenue report");
        int choice = InputValidator.parseMenuChoice(ask("Choice"), 1, 2);
        if (choice == 1) {
            Comparator<ParkingRecord> order = askSortOrder();
            Path file = EXPORT_DIR.resolve("parking_history_" + ReportService.stamp() + ".csv");
            int rows = reports.exportHistory(file, order);
            System.out.println(rows + " row(s) saved to " + file.toAbsolutePath());
        } else {
            Path file = EXPORT_DIR.resolve("revenue_report_" + ReportService.stamp() + ".csv");
            int rows = reports.exportRevenue(file);
            System.out.println(rows + " row(s) saved to " + file.toAbsolutePath());
        }
    }

    /** "Load Data" imports vehicles from a CSV file into MySQL. */
    private void loadData() throws ParkingException, IOException {
        System.out.println("\n--- Load Data (import vehicles from CSV) ---");
        System.out.println("Format: regNumber,ownerName,contactNo,vehicleType (with a header line)");
        String name = ask("File path (Enter = sample_vehicles.csv)");
        Path file = Paths.get(name.isBlank() ? "sample_vehicles.csv" : name.trim());
        ParkingService.ImportSummary s = parking.importVehicles(file);
        System.out.println("Imported: " + s.imported() + "   Already existed: " + s.duplicates()
                + "   Rejected rows: " + s.errors().size());
        s.errors().forEach(e -> System.out.println("  - " + e));
    }

    // ------------------------------------------------------------------ helpers

    private void show(String title, String body) {
        System.out.println("\n===== " + title + " =====");
        System.out.print(body);
    }

    private String ask(String label) {
        System.out.print(label + ": ");
        return in.nextLine();
    }
}
