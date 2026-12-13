package model;

/** Car - Rs. 20.0 per hour. Inherits from Vehicle and overrides calculateFee(). */
public class Car extends Vehicle {

    public static final double RATE_PER_HOUR = 20.0;

    public Car(int vehicleId, String regNumber, String ownerName, String contactNo) {
        super(vehicleId, regNumber, ownerName, contactNo);
    }

    public Car(String regNumber, String ownerName, String contactNo) {
        super(regNumber, ownerName, contactNo);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.CAR;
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
