package model;

import exception.InvalidInputException;

/**
 * ABSTRACT base class of Bike, Car and Bus.
 * Demonstrates: abstraction, encapsulation (private fields + validated setters),
 * interfaces (Chargeable), Comparable (natural order = registration number),
 * constructors, static members and a static factory method.
 */
public abstract class Vehicle implements Chargeable, Comparable<Vehicle> {

    private static int objectsCreated = 0;          // static member

    private int vehicleId;
    private String regNumber;
    private String ownerName;
    private String contactNo;

    protected Vehicle(int vehicleId, String regNumber, String ownerName, String contactNo) {
        this.vehicleId = vehicleId;
        setRegNumber(regNumber);
        setOwnerName(ownerName);
        setContactNo(contactNo);
        objectsCreated++;
    }

    protected Vehicle(String regNumber, String ownerName, String contactNo) {
        this(0, regNumber, ownerName, contactNo);   // constructor chaining
    }

    /** Static factory: returns the right subclass for the type (polymorphism). */
    public static Vehicle create(VehicleType type, int id, String reg, String owner, String contact) {
        switch (type) {
            case BIKE: return new Bike(id, reg, owner, contact);
            case CAR:  return new Car(id, reg, owner, contact);
            case BUS:  return new Bus(id, reg, owner, contact);
            default:   throw new InvalidInputException("Unsupported vehicle type: " + type);
        }
    }

    public static int getObjectsCreated() {
        return objectsCreated;
    }

    public abstract VehicleType getType();

    @Override
    public abstract double calculateFee(long hours);   // overridden by Bike, Car, Bus

    // ----- getters / setters (encapsulation) -----
    public int getVehicleId() { return vehicleId; }
    public void setVehicleId(int vehicleId) { this.vehicleId = vehicleId; }

    public String getRegNumber() { return regNumber; }
    public void setRegNumber(String regNumber) {
        if (regNumber == null || regNumber.isBlank()) {
            throw new InvalidInputException("Registration number cannot be empty.");
        }
        this.regNumber = regNumber.trim().toUpperCase();
    }

    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) {
        if (ownerName == null || ownerName.isBlank()) {
            throw new InvalidInputException("Owner name cannot be empty.");
        }
        this.ownerName = ownerName.trim();
    }

    public String getContactNo() { return contactNo; }
    public void setContactNo(String contactNo) {
        if (contactNo == null || contactNo.isBlank()) {
            throw new InvalidInputException("Contact number cannot be empty.");
        }
        this.contactNo = contactNo.trim();
    }

    @Override
    public int compareTo(Vehicle other) {            // natural ordering
        return this.regNumber.compareTo(other.regNumber);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vehicle)) return false;
        return regNumber.equals(((Vehicle) o).regNumber);
    }

    @Override
    public int hashCode() {
        return regNumber.hashCode();
    }

    @Override
    public String toString() {
        return String.format("%-12s %-22s %-5s %s", regNumber, ownerName, getType(), contactNo);
    }
}
