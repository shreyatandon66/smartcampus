package service;

import dao.ParkingRecordDAO;
import dao.ParkingSlotDAO;
import dao.VehicleDAO;
import exception.ParkingException;
import model.ParkingRecord;
import model.ParkingSlot;
import model.Vehicle;
import model.VehicleType;
import util.CSVExporter;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Builds reports with the Stream API, lambdas, Collectors and StringBuilder.
 * Each report method returns formatted text; the UI only prints it.
 */
public class ReportService {

    /** One line of the revenue report (also used for CSV export). */
    public record RevenueRow(String section, String label, long transactions, double revenue) {
    }

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ParkingRecordDAO recordDAO;
    private final ParkingSlotDAO slotDAO;
    private final VehicleDAO vehicleDAO;

    public ReportService() {
        this(new ParkingRecordDAO(), new ParkingSlotDAO(), new VehicleDAO());
    }

    public ReportService(ParkingRecordDAO recordDAO, ParkingSlotDAO slotDAO, VehicleDAO vehicleDAO) {
        this.recordDAO = recordDAO;
        this.slotDAO = slotDAO;
        this.vehicleDAO = vehicleDAO;
    }

    // ------------------------------------------------------------------ data helpers

    public List<ParkingRecord> getHistory(Comparator<ParkingRecord> order) throws ParkingException {
        return recordDAO.findAll().stream().sorted(order).collect(Collectors.toList());
    }

    public List<ParkingRecord> getHistoryOf(String regNumber) throws ParkingException {
        return recordDAO.findByRegNumber(regNumber);
    }

    private static boolean isCompleted(ParkingRecord r) {
        return !r.isActive();
    }

    private static String money(double amount) {
        return String.format("Rs. %.2f", amount);
    }

    public static String formatDuration(long minutes) {
        return (minutes / 60) + "h " + String.format("%02d", minutes % 60) + "m";
    }

    private static String line(char ch, int n) {
        return String.valueOf(ch).repeat(n);
    }

    // ------------------------------------------------------------------ history

    public String historyReport(List<ParkingRecord> records) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-4s %-12s %-18s %-5s %-4s %-16s %-16s %-8s %10s%n",
                "ID", "Vehicle", "Owner", "Type", "Slot", "Entry", "Exit", "Duration", "Fee"));
        sb.append(line('-', 104)).append('\n');
        records.forEach(r -> sb.append(String.format("%-4d %-12s %-18s %-5s %-4s %-16s %-16s %-8s %10s%n",
                r.getRecordId(),
                r.getVehicle().getRegNumber(),
                abbreviate(r.getVehicle().getOwnerName(), 18),
                r.getVehicle().getType(),
                r.getSlot().getSlotNumber(),
                r.getEntryTime().format(DISPLAY),
                r.isActive() ? "PARKED" : r.getExitTime().format(DISPLAY),
                formatDuration(r.getDurationMinutes()),
                r.isActive() ? "-" : money(r.getFee()))));
        sb.append(line('-', 104)).append('\n');
        sb.append("Total records: ").append(records.size()).append('\n');
        return sb.toString();
    }

    private static String abbreviate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + ".";
    }

    // ------------------------------------------------------------------ occupancy / slots

    public String occupancyReport() throws ParkingException {
        List<ParkingSlot> slots = slotDAO.findAll();
        Map<VehicleType, List<ParkingSlot>> byType = slots.stream().collect(
                Collectors.groupingBy(ParkingSlot::getSlotType, () -> new EnumMap<>(VehicleType.class),
                        Collectors.toList()));
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-8s %7s %10s %6s %11s%n", "Type", "Total", "Occupied", "Free", "Occupancy"));
        sb.append(line('-', 47)).append('\n');
        byType.forEach((type, list) -> {
            long occupied = list.stream().filter(ParkingSlot::isOccupied).count();
            sb.append(String.format("%-8s %7d %10d %6d %10.1f%%%n", type.getLabel(), list.size(), occupied,
                    list.size() - occupied, 100.0 * occupied / list.size()));
        });
        long totalOcc = slots.stream().filter(ParkingSlot::isOccupied).count();
        sb.append(line('-', 47)).append('\n');
        sb.append(String.format("%-8s %7d %10d %6d %10.1f%%%n", "TOTAL", slots.size(), totalOcc,
                slots.size() - totalOcc, slots.isEmpty() ? 0.0 : 100.0 * totalOcc / slots.size()));
        return sb.toString();
    }

    public String availableSlotReport() throws ParkingException {
        Map<VehicleType, String> free = slotDAO.findAll().stream()
                .filter(s -> !s.isOccupied())
                .sorted()
                .collect(Collectors.groupingBy(ParkingSlot::getSlotType, () -> new EnumMap<>(VehicleType.class),
                        Collectors.mapping(ParkingSlot::getSlotNumber, Collectors.joining(", "))));
        StringBuilder sb = new StringBuilder();
        for (VehicleType t : VehicleType.values()) {
            sb.append(String.format("%-6s : %s%n", t.getLabel(), free.getOrDefault(t, "(none free)")));
        }
        return sb.toString();
    }

    public String occupiedSlotReport() throws ParkingException {
        List<ParkingRecord> active = recordDAO.findActive();
        if (active.isEmpty()) {
            return "No slot is occupied right now.\n";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-5s %-5s %-12s %-18s %-16s %-9s%n", "Slot", "Type", "Vehicle", "Owner", "Entry", "Parked"));
        sb.append(line('-', 70)).append('\n');
        active.stream().sorted(Comparator.comparing(r -> r.getSlot())).forEach(r ->
                sb.append(String.format("%-5s %-5s %-12s %-18s %-16s %-9s%n",
                        r.getSlot().getSlotNumber(), r.getSlot().getSlotType(),
                        r.getVehicle().getRegNumber(), abbreviate(r.getVehicle().getOwnerName(), 18),
                        r.getEntryTime().format(DISPLAY), formatDuration(r.getDurationMinutes()))));
        return sb.toString();
    }

    // ------------------------------------------------------------------ daily report

    public String dailyReport(LocalDate day) throws ParkingException {
        List<ParkingRecord> all = recordDAO.findAll();
        List<ParkingRecord> entries = all.stream()
                .filter(r -> r.getEntryTime().toLocalDate().equals(day)).collect(Collectors.toList());
        List<ParkingRecord> exits = all.stream()
                .filter(ReportService::isCompleted)
                .filter(r -> r.getExitTime().toLocalDate().equals(day)).collect(Collectors.toList());
        double revenue = exits.stream().mapToDouble(ParkingRecord::getFee).sum();
        long distinctVehicles = entries.stream().map(r -> r.getVehicle().getRegNumber()).distinct().count();
        Optional<Map.Entry<Integer, Long>> peak = entries.stream()
                .collect(Collectors.groupingBy(r -> r.getEntryTime().getHour(), Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue());

        StringBuilder sb = new StringBuilder();
        sb.append("Date                 : ").append(day).append('\n');
        sb.append("Vehicle entries      : ").append(entries.size()).append('\n');
        sb.append("Distinct vehicles    : ").append(distinctVehicles).append('\n');
        sb.append("Vehicle exits        : ").append(exits.size()).append('\n');
        sb.append("Revenue collected    : ").append(money(revenue)).append('\n');
        sb.append("Peak entry hour      : ")
                .append(peak.map(e -> String.format("%02d:00 (%d entries)", e.getKey(), e.getValue())).orElse("-"))
                .append('\n');
        sb.append("Entries by type      : ");
        Map<VehicleType, Long> byType = entries.stream().collect(
                Collectors.groupingBy(r -> r.getVehicle().getType(), () -> new EnumMap<>(VehicleType.class),
                        Collectors.counting()));
        sb.append(byType.isEmpty() ? "-" : byType.toString()).append('\n');
        return sb.toString();
    }

    // ------------------------------------------------------------------ revenue

    public List<RevenueRow> revenueRows() throws ParkingException {
        List<ParkingRecord> done = recordDAO.findAll().stream().filter(ReportService::isCompleted)
                .collect(Collectors.toList());
        List<RevenueRow> rows = new ArrayList<>();

        done.stream()
                .collect(Collectors.groupingBy(r -> r.getVehicle().getType(), () -> new EnumMap<>(VehicleType.class),
                        Collectors.toList()))
                .forEach((type, list) -> rows.add(new RevenueRow("BY_TYPE", type.name(), list.size(),
                        list.stream().mapToDouble(ParkingRecord::getFee).sum())));

        new TreeMap<>(done.stream().collect(Collectors.groupingBy(r -> r.getExitTime().toLocalDate())))
                .forEach((date, list) -> rows.add(new RevenueRow("BY_DAY", date.toString(), list.size(),
                        list.stream().mapToDouble(ParkingRecord::getFee).sum())));

        rows.add(new RevenueRow("TOTAL", "ALL", done.size(), done.stream().mapToDouble(ParkingRecord::getFee).sum()));
        return rows;
    }

    public String revenueReport() throws ParkingException {
        List<RevenueRow> rows = revenueRows();
        StringBuilder sb = new StringBuilder();
        for (String section : List.of("BY_TYPE", "BY_DAY", "TOTAL")) {
            sb.append(section.equals("BY_TYPE") ? "Revenue by vehicle type\n"
                    : section.equals("BY_DAY") ? "\nRevenue by day\n" : "\n");
            rows.stream().filter(r -> r.section().equals(section)).forEach(r ->
                    sb.append(String.format("  %-12s %4d visits %14s%n", r.label(), r.transactions(), money(r.revenue()))));
        }

        // Top earners with a PriorityQueue (max-heap on total fee)
        Map<String, Double> perVehicle = recordDAO.findAll().stream().filter(ReportService::isCompleted)
                .collect(Collectors.groupingBy(r -> r.getVehicle().getRegNumber(),
                        Collectors.summingDouble(ParkingRecord::getFee)));
        PriorityQueue<Map.Entry<String, Double>> heap =
                new PriorityQueue<>(Map.Entry.<String, Double>comparingByValue().reversed());
        heap.addAll(perVehicle.entrySet());
        sb.append("\nTop 3 paying vehicles\n");
        for (int i = 1; i <= 3 && !heap.isEmpty(); i++) {
            Map.Entry<String, Double> e = heap.poll();
            sb.append(String.format("  %d. %-12s %14s%n", i, e.getKey(), money(e.getValue())));
        }

        // Highest single bills with sorted() + limit()
        sb.append("\nHighest 3 single bills\n");
        recordDAO.findAll().stream().filter(ReportService::isCompleted)
                .sorted(Comparator.comparingDouble(ParkingRecord::getFee).reversed())
                .limit(3)
                .forEach(r -> sb.append(String.format("  %-12s %-5s %14s%n", r.getVehicle().getRegNumber(),
                        r.getVehicle().getType(), money(r.getFee()))));
        return sb.toString();
    }

    // ------------------------------------------------------------------ vehicle type report

    public String vehicleTypeReport() throws ParkingException {
        Map<VehicleType, Long> registered = vehicleDAO.findAll().stream()
                .collect(Collectors.groupingBy(Vehicle::getType, () -> new EnumMap<>(VehicleType.class),
                        Collectors.counting()));
        List<ParkingRecord> all = recordDAO.findAll();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-6s %11s %7s %9s %12s %12s%n",
                "Type", "Registered", "Visits", "Distinct", "Avg duration", "Revenue"));
        sb.append(line('-', 70)).append('\n');
        for (VehicleType t : VehicleType.values()) {
            List<ParkingRecord> list = all.stream().filter(r -> r.getVehicle().getType() == t)
                    .collect(Collectors.toList());
            long distinct = list.stream().map(r -> r.getVehicle().getRegNumber()).distinct().count();
            double avg = list.stream().filter(ReportService::isCompleted)
                    .mapToLong(ParkingRecord::getDurationMinutes).average().orElse(0);
            double revenue = list.stream().filter(ReportService::isCompleted).mapToDouble(ParkingRecord::getFee).sum();
            sb.append(String.format("%-6s %11d %7d %14d %12s %12s%n", t.getLabel(), registered.getOrDefault(t, 0L),
                    list.size(), distinct, formatDuration(Math.round(avg)), money(revenue)));
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ CSV export

    public int exportHistory(Path file, Comparator<ParkingRecord> order) throws ParkingException, IOException {
        List<ParkingRecord> rows = getHistory(order);
        Function<ParkingRecord, List<String>> mapper = r -> List.of(
                String.valueOf(r.getRecordId()),
                r.getVehicle().getRegNumber(),
                r.getVehicle().getOwnerName(),
                r.getVehicle().getType().name(),
                r.getSlot().getSlotNumber(),
                r.getEntryTime().format(CSV_TIME),
                r.isActive() ? "" : r.getExitTime().format(CSV_TIME),
                String.valueOf(r.getDurationMinutes()),
                String.format("%.2f", r.getFee()));
        return CSVExporter.export(file,
                List.of("RecordId", "VehicleNumber", "Owner", "Type", "Slot", "EntryTime", "ExitTime",
                        "DurationMinutes", "Fee"),
                rows, mapper);
    }

    public int exportRevenue(Path file) throws ParkingException, IOException {
        return CSVExporter.export(file,
                List.of("Section", "Label", "Transactions", "Revenue"),
                revenueRows(),
                r -> List.of(r.section(), r.label(), String.valueOf(r.transactions()), String.format("%.2f", r.revenue())));
    }

    /** Timestamp for export file names. */
    public static String stamp() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
    }
}
