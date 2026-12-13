package util;

import model.ParkingRecord;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Custom Comparators for parking records (Comparator + lambda / method references).
 * The natural order (Comparable) of ParkingRecord is entry time.
 */
public final class RecordComparators {

    public static final Comparator<ParkingRecord> BY_VEHICLE_NUMBER =
            Comparator.comparing(r -> r.getVehicle().getRegNumber());

    public static final Comparator<ParkingRecord> BY_ENTRY_TIME =
            Comparator.comparing(ParkingRecord::getEntryTime);

    /** Records still parked (no exit time) are placed last. */
    public static final Comparator<ParkingRecord> BY_EXIT_TIME =
            Comparator.comparing(ParkingRecord::getExitTime,
                    Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder()));

    public static final Comparator<ParkingRecord> BY_CHARGES =
            Comparator.comparingDouble(ParkingRecord::getFee);

    public static final Comparator<ParkingRecord> BY_DURATION =
            Comparator.comparingLong(ParkingRecord::getDurationMinutes);

    private RecordComparators() {
    }

    /** Ordered map used by the console menu: menu number text -> description. */
    public static Map<Integer, String> options() {
        Map<Integer, String> map = new LinkedHashMap<>();
        map.put(1, "Vehicle number");
        map.put(2, "Entry time");
        map.put(3, "Exit time");
        map.put(4, "Parking charges");
        map.put(5, "Duration");
        return map;
    }

    public static Comparator<ParkingRecord> byOption(int option) {
        switch (option) {
            case 1: return BY_VEHICLE_NUMBER;
            case 2: return BY_ENTRY_TIME;
            case 3: return BY_EXIT_TIME;
            case 4: return BY_CHARGES;
            case 5: return BY_DURATION;
            default: return BY_ENTRY_TIME;
        }
    }
}
