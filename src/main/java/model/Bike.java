package model;

/** Bike - Rs. 10.0 per hour. Inherits from Vehicle and overrides calculateFee(). */
public class Bike extends Vehicle {

    public static final double RATE_PER_HOUR = 10.0;

    public Bike(int vehicleId, String regNumber, String ownerName, String contactNo) {
        super(vehicleId, regNumber, ownerName, contactNo);
    }

    public Bike(String regNumber, String ownerName, String contactNo) {
        super(regNumber, ownerName, contactNo);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.BIKE;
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
