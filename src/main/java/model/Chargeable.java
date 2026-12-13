package model;

/** Interface: anything that can be billed for a number of parked hours. */
public interface Chargeable {
    /** @return fee in rupees for the given (already rounded-up) number of hours */
    double calculateFee(long hours);

    /** @return hourly rate in rupees */
    double getRatePerHour();
}
