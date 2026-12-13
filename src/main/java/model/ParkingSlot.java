package model;

/** A physical parking slot. Natural order: by type, then by slot number (B1, B2 ... B10). */
public class ParkingSlot implements Comparable<ParkingSlot> {
    private final int slotId;
    private final String slotNumber;
    private final VehicleType slotType;
    private boolean occupied;

    public ParkingSlot(int slotId, String slotNumber, VehicleType slotType, boolean occupied) {
        this.slotId = slotId;
        this.slotNumber = slotNumber;
        this.slotType = slotType;
        this.occupied = occupied;
    }

    public int getSlotId() { return slotId; }
    public String getSlotNumber() { return slotNumber; }
    public VehicleType getSlotType() { return slotType; }
    public boolean isOccupied() { return occupied; }
    public void setOccupied(boolean occupied) { this.occupied = occupied; }

    @Override
    public int compareTo(ParkingSlot o) {
        int byType = slotType.compareTo(o.slotType);
        if (byType != 0) return byType;
        if (slotNumber.length() != o.slotNumber.length()) {
            return Integer.compare(slotNumber.length(), o.slotNumber.length());
        }
        return slotNumber.compareTo(o.slotNumber);
    }

    @Override
    public String toString() {
        return String.format("%-4s %-5s %s", slotNumber, slotType, occupied ? "OCCUPIED" : "FREE");
    }
}
