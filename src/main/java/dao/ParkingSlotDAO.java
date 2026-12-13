package dao;

import config.DatabaseConnection;
import exception.DataAccessException;
import exception.ParkingException;
import model.ParkingSlot;
import model.VehicleType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** JDBC access for the parking_slots table. */
public class ParkingSlotDAO {

    private static final String COLUMNS = "slot_id, slot_number, slot_type, is_occupied";

    /** Uses a plain Statement because the query has no user-supplied values. */
    public List<ParkingSlot> findAll() throws ParkingException {
        String sql = "SELECT " + COLUMNS + " FROM parking_slots ORDER BY slot_id";
        List<ParkingSlot> slots = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                slots.add(map(rs));
            }
            return slots;
        } catch (SQLException e) {
            throw new DataAccessException("Could not list slots: " + e.getMessage(), e);
        }
    }

    /** First free slot of the type; row-locked (FOR UPDATE) so two entries cannot take the same slot. */
    public Optional<ParkingSlot> findFirstFreeByType(Connection con, VehicleType type) throws DataAccessException {
        String sql = "SELECT " + COLUMNS + " FROM parking_slots "
                + "WHERE slot_type = ? AND is_occupied = 0 ORDER BY slot_id LIMIT 1 FOR UPDATE";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, type.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not find a free slot: " + e.getMessage(), e);
        }
    }

    public Optional<ParkingSlot> findBySlotNumber(Connection con, String slotNumber) throws DataAccessException {
        String sql = "SELECT " + COLUMNS + " FROM parking_slots WHERE slot_number = ? FOR UPDATE";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, slotNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read slot: " + e.getMessage(), e);
        }
    }

    public void setOccupied(Connection con, int slotId, boolean occupied) throws DataAccessException {
        String sql = "UPDATE parking_slots SET is_occupied = ? WHERE slot_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, occupied);
            ps.setInt(2, slotId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update slot: " + e.getMessage(), e);
        }
    }

    private ParkingSlot map(ResultSet rs) throws SQLException {
        return new ParkingSlot(
                rs.getInt("slot_id"),
                rs.getString("slot_number"),
                VehicleType.valueOf(rs.getString("slot_type")),
                rs.getBoolean("is_occupied"));
    }
}
