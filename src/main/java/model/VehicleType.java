package model;

import exception.InvalidInputException;

/** The three supported vehicle categories. */
public enum VehicleType {
    BIKE("Bike"), CAR("Car"), BUS("Bus");

    private final String label;

    VehicleType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Parses text such as "car", "CAR" or "2" (menu number). */
    public static VehicleType parse(String text) {
        if (text == null) {
            throw new InvalidInputException("Vehicle type is required.");
        }
        switch (text.trim().toUpperCase()) {
            case "1": case "BIKE": return BIKE;
            case "2": case "CAR":  return CAR;
            case "3": case "BUS":  return BUS;
            default: throw new InvalidInputException("Unknown vehicle type '" + text + "'. Use BIKE, CAR or BUS.");
        }
    }
}
