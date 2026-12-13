package model;

/** Bus - Rs. 50.0 per hour. Inherits from Vehicle and overrides calculateFee(). */
public class Bus extends Vehicle {

    public static final double RATE_PER_HOUR = 50.0;

    public Bus(int vehicleId, String regNumber, String ownerName, String contactNo) {
        super(vehicleId, regNumber, ownerName, contactNo);
    }

    public Bus(String regNumber, String ownerName, String contactNo) {
        super(regNumber, ownerName, contactNo);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.BUS;
    }

    @Override
    public double getRatePerHour() {
        return RATE_PER_HOUR;
    }

    @Override
    public double calculateFee(long hours) {
        return hours * RATE_PER_HOUR;
    }
}
