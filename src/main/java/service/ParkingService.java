package service;

import config.DatabaseConnection;
import dao.ParkingRecordDAO;
import dao.ParkingSlotDAO;
import dao.VehicleDAO;
import exception.*;
import model.ParkingRecord;
import model.ParkingSlot;
import model.Vehicle;
import model.VehicleType;
import util.CSVImporter;
import util.InputValidator;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Business logic: registration, entry/exit (JDBC transactions), slot allocation,
 * search, update/delete and the in-memory waiting queues.
 */
public class ParkingService {

    /** Result of a CSV import. */
    public record ImportSummary(int imported, int duplicates, List<String> errors) {
    }

    private final VehicleDAO vehicleDAO;
    private final ParkingSlotDAO slotDAO;
    private final ParkingRecordDAO recordDAO;

    /** HashMap of FIFO queues: vehicles waiting for a slot of each type (kept in memory only). */
    private final Map<VehicleType, Queue<Vehicle>> waitingQueues = new HashMap<>();

    public ParkingService() {
        this(new VehicleDAO(), new ParkingSlotDAO(), new ParkingRecordDAO());
    }

    public ParkingService(VehicleDAO vehicleDAO, ParkingSlotDAO slotDAO, ParkingRecordDAO recordDAO) {
        this.vehicleDAO = vehicleDAO;
        this.slotDAO = slotDAO;
        this.recordDAO = recordDAO;
        for (VehicleType t : VehicleType.values()) {
            waitingQueues.put(t, new LinkedList<>());
        }
    }

    // ------------------------------------------------------------------ vehicles (CRUD)

    public Vehicle registerVehicle(VehicleType type, String regInput, String owner, String contact)
            throws ParkingException {
        String reg = InputValidator.normalizeRegNumber(regInput);
        String name = InputValidator.validateName(owner);
        String phone = InputValidator.validatePhone(contact);
        if (vehicleDAO.existsByRegNumber(reg)) {
            throw new DuplicateVehicleException("Vehicle " + reg + " is already registered.");
        }
        Vehicle vehicle = Vehicle.create(type, 0, reg, name, phone);
        vehicleDAO.insert(vehicle);
        return vehicle;
    }

    public Vehicle findVehicle(String regInput) throws ParkingException {
        String reg = InputValidator.normalizeRegNumber(regInput);
        return vehicleDAO.findByRegNumber(reg)
                .orElseThrow(() -> new VehicleNotFoundException("No vehicle registered with number " + reg));
    }

    public boolean isRegistered(String regInput) throws ParkingException {
        return vehicleDAO.existsByRegNumber(InputValidator.normalizeRegNumber(regInput));
    }

    /** Pass null for a field that should stay unchanged. */
    public Vehicle updateVehicle(String regInput, String newOwner, String newContact, VehicleType newType)
            throws ParkingException {
        Vehicle old = findVehicle(regInput);
        String owner = newOwner == null ? old.getOwnerName() : InputValidator.validateName(newOwner);
        String phone = newContact == null ? old.getContactNo() : InputValidator.validatePhone(newContact);
        VehicleType type = newType == null ? old.getType() : newType;
        if (type != old.getType() && findCurrentRecord(old.getRegNumber()).isPresent()) {
            throw new InvalidInputException("Cannot change the type of a vehicle that is currently parked.");
        }
        Vehicle updated = Vehicle.create(type, old.getVehicleId(), old.getRegNumber(), owner, phone);
        vehicleDAO.update(updated);
        return updated;
    }

    /** Number of history rows that would be removed together with the vehicle. */
    public int countHistory(String regInput) throws ParkingException {
        return recordDAO.countByVehicleId(findVehicle(regInput).getVehicleId());
    }

    public void deleteVehicle(String regInput) throws ParkingException {
        Vehicle v = findVehicle(regInput);
        if (findCurrentRecord(v.getRegNumber()).isPresent()) {
            throw new InvalidInputException("Vehicle is currently parked. Process its exit before deleting.");
        }
        vehicleDAO.delete(v.getVehicleId());
        waitingQueues.values().forEach(q -> q.remove(v));
    }

    public List<Vehicle> getAllVehicles(Comparator<Vehicle> order) throws ParkingException {
        return vehicleDAO.findAll().stream().sorted(order).collect(Collectors.toList());
    }

    /** Stream-based search by registration number, owner name or type (case-insensitive, partial match). */
    public List<Vehicle> searchVehicles(String keyword) throws ParkingException {
        String k = keyword == null ? "" : keyword.trim().toUpperCase().replaceAll("[\\s-]", "");
        return vehicleDAO.findAll().stream()
                .filter(v -> k.isEmpty()
                        || v.getRegNumber().contains(k)
                        || v.getOwnerName().toUpperCase().replace(" ", "").contains(k)
                        || v.getType().name().equals(k))
                .sorted()                                   // natural order = registration number
                .collect(Collectors.toList());
    }

    public Optional<ParkingRecord> findCurrentRecord(String reg) throws ParkingException {
        return recordDAO.findActiveByReg(reg);
    }

    // ------------------------------------------------------------------ entry (transaction)

    /**
     * Parks a vehicle. If preferredSlot is null/blank the first free slot of the right type is
     * assigned automatically; otherwise the chosen slot is validated.
     */
    public ParkingRecord parkVehicle(String regInput, String preferredSlot) throws ParkingException {
        String reg = InputValidator.normalizeRegNumber(regInput);
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                Vehicle vehicle = vehicleDAO.findByRegNumber(con, reg)
                        .orElseThrow(() -> new VehicleNotFoundException(
                                "Vehicle " + reg + " is not registered. Register it first."));
                Optional<ParkingRecord> active = recordDAO.findActiveByReg(con, reg);
                if (active.isPresent()) {
                    throw new DuplicateVehicleException("Vehicle " + reg + " is already parked in slot "
                            + active.get().getSlot().getSlotNumber() + ".");
                }
                ParkingSlot slot = chooseSlot(con, vehicle, preferredSlot);
                LocalDateTime now = LocalDateTime.now().withNano(0);
                slotDAO.setOccupied(con, slot.getSlotId(), true);
                int recordId = recordDAO.insert(con, vehicle.getVehicleId(), slot.getSlotId(), now);
                con.commit();
                slot.setOccupied(true);
                waitingQueues.get(vehicle.getType()).remove(vehicle);   // no longer waiting
                return new ParkingRecord(recordId, vehicle, slot, now, null, 0);
            } catch (ParkingException | RuntimeException e) {
                rollbackQuietly(con);
                throw e;
            } catch (SQLException e) {
                rollbackQuietly(con);
                throw new DataAccessException("Entry failed and was rolled back: " + e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Database error: " + e.getMessage(), e);
        }
    }

    private ParkingSlot chooseSlot(Connection con, Vehicle vehicle, String preferredSlot)
            throws ParkingException {
        if (preferredSlot == null || preferredSlot.isBlank()) {
            return slotDAO.findFirstFreeByType(con, vehicle.getType())
                    .orElseThrow(() -> new ParkingFullException(
                            "No free " + vehicle.getType().getLabel().toLowerCase() + " slot available."));
        }
        String number = InputValidator.normalizeSlotNumber(preferredSlot);
        ParkingSlot slot = slotDAO.findBySlotNumber(con, number)
                .orElseThrow(() -> new InvalidSlotException("Slot " + number + " does not exist."));
        if (slot.getSlotType() != vehicle.getType()) {
            throw new InvalidSlotException("Slot " + number + " is a " + slot.getSlotType()
                    + " slot; vehicle is a " + vehicle.getType() + ".");
        }
        if (slot.isOccupied()) {
            throw new InvalidSlotException("Slot " + number + " is already occupied.");
        }
        return slot;
    }

    // ------------------------------------------------------------------ exit (transaction)

    public ParkingRecord exitVehicle(String regInput) throws ParkingException {
        String reg = InputValidator.normalizeRegNumber(regInput);
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                ParkingRecord record = recordDAO.findActiveByReg(con, reg)
                        .orElseThrow(() -> new VehicleNotFoundException(
                                "Vehicle " + reg + " is not currently parked."));
                LocalDateTime now = LocalDateTime.now().withNano(0);
                if (now.isBefore(record.getEntryTime())) {
                    now = record.getEntryTime();
                }
                record.setExitTime(now);
                double fee = record.getVehicle().calculateFee(record.getBillableHours());   // polymorphic call
                record.setFee(fee);
                recordDAO.closeRecord(con, record.getRecordId(), now, fee);
                slotDAO.setOccupied(con, record.getSlot().getSlotId(), false);
                con.commit();
                record.getSlot().setOccupied(false);
                return record;
            } catch (ParkingException | RuntimeException e) {
                rollbackQuietly(con);
                throw e;
            } catch (SQLException e) {
                rollbackQuietly(con);
                throw new DataAccessException("Exit failed and was rolled back: " + e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Database error: " + e.getMessage(), e);
        }
    }

    private static void rollbackQuietly(Connection con) {
        try {
            con.rollback();
        } catch (SQLException ignored) {
            // nothing more we can do; the connection is closed right after
        }
    }

    // ------------------------------------------------------------------ slots

    public List<ParkingSlot> getAllSlots() throws ParkingException {
        return slotDAO.findAll().stream().sorted().collect(Collectors.toList());
    }

    public List<ParkingSlot> getAvailableSlots() throws ParkingException {
        return slotDAO.findAll().stream().filter(s -> !s.isOccupied()).sorted().collect(Collectors.toList());
    }

    public List<ParkingSlot> getOccupiedSlots() throws ParkingException {
        return slotDAO.findAll().stream().filter(ParkingSlot::isOccupied).sorted().collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ waiting queue

    public void addToWaitingList(String regInput) throws ParkingException {
        Vehicle v = findVehicle(regInput);
        Queue<Vehicle> q = waitingQueues.get(v.getType());
        if (q.contains(v)) {
            throw new DuplicateVehicleException(v.getRegNumber() + " is already in the waiting list.");
        }
        q.offer(v);
    }

    /** Removes and returns the first vehicle waiting for a slot of this type. */
    public Optional<Vehicle> pollNextWaiting(VehicleType type) {
        return Optional.ofNullable(waitingQueues.get(type).poll());
    }

    public Map<VehicleType, List<Vehicle>> getWaitingList() {
        Map<VehicleType, List<Vehicle>> copy = new EnumMap<>(VehicleType.class);
        waitingQueues.forEach((type, q) -> copy.put(type, new ArrayList<>(q)));
        return copy;
    }

    // ------------------------------------------------------------------ CSV import

    public ImportSummary importVehicles(Path file) throws ParkingException, IOException {
        CSVImporter.ParseResult parsed = CSVImporter.readVehicles(file);
        List<String> errors = new ArrayList<>(parsed.errors());
        int imported = 0;
        int duplicates = 0;
        for (Vehicle v : parsed.vehicles()) {
            try {
                if (vehicleDAO.existsByRegNumber(v.getRegNumber())) {
                    duplicates++;
                } else {
                    vehicleDAO.insert(v);
                    imported++;
                }
            } catch (DuplicateVehicleException e) {
                duplicates++;
            }
        }
        return new ImportSummary(imported, duplicates, errors);
    }
}
