package model;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * One parking visit. COMPOSITION/ASSOCIATION: a record holds a Vehicle and a ParkingSlot.
 * Natural order: by entry time (oldest first).
 */
public class ParkingRecord implements Comparable<ParkingRecord> {
    private int recordId;
    private final Vehicle vehicle;
    private final ParkingSlot slot;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;      // null while the vehicle is still parked
    private double fee;

    public ParkingRecord(int recordId, Vehicle vehicle, ParkingSlot slot,
                         LocalDateTime entryTime, LocalDateTime exitTime, double fee) {
        this.recordId = recordId;
        this.vehicle = vehicle;
        this.slot = slot;
        this.entryTime = entryTime;
        this.exitTime = exitTime;
        this.fee = fee;
    }

    public int getRecordId() { return recordId; }
    public void setRecordId(int recordId) { this.recordId = recordId; }
    public Vehicle getVehicle() { return vehicle; }
    public ParkingSlot getSlot() { return slot; }
    public LocalDateTime getEntryTime() { return entryTime; }
    public LocalDateTime getExitTime() { return exitTime; }
    public void setExitTime(LocalDateTime exitTime) { this.exitTime = exitTime; }
    public double getFee() { return fee; }
    public void setFee(double fee) { this.fee = fee; }

    public boolean isActive() {
        return exitTime == null;
    }

    /** Minutes parked (until now if the vehicle has not left yet). */
    public long getDurationMinutes() {
        LocalDateTime end = exitTime != null ? exitTime : LocalDateTime.now();
        return Math.max(0, Duration.between(entryTime, end).toMinutes());
    }

    /** Billing rule: round UP to full hours, minimum 1 hour. */
    public long getBillableHours() {
        return Math.max(1, (long) Math.ceil(getDurationMinutes() / 60.0));
    }

    @Override
    public int compareTo(ParkingRecord o) {
        return entryTime.compareTo(o.entryTime);
    }

    @Override
    public String toString() {
        return "Record#" + recordId + " " + vehicle.getRegNumber() + " slot " + slot.getSlotNumber();
    }
}
