package dao;

import config.DatabaseConnection;
import exception.DataAccessException;
import exception.ParkingException;
import model.ParkingRecord;
import model.ParkingSlot;
import model.Vehicle;
import model.VehicleType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** JDBC access for parking_records (joined with vehicles and parking_slots). */
public class ParkingRecordDAO {

    private static final String SELECT =
            "SELECT r.record_id, r.entry_time, r.exit_time, r.fee, "
          + "       v.vehicle_id, v.reg_number, v.owner_name, v.vehicle_type, v.contact_no, "
          + "       s.slot_id, s.slot_number, s.slot_type, s.is_occupied "
          + "FROM parking_records r "
          + "JOIN vehicles v ON v.vehicle_id = r.vehicle_id "
          + "JOIN parking_slots s ON s.slot_id = r.slot_id ";

    /** Inserts a new ACTIVE record (exit_time NULL). Part of the entry transaction. */
    public int insert(Connection con, int vehicleId, int slotId, LocalDateTime entryTime) throws DataAccessException {
        String sql = "INSERT INTO parking_records (vehicle_id, slot_id, entry_time, exit_time, fee) "
                   + "VALUES (?, ?, ?, NULL, 0)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, vehicleId);
            ps.setInt(2, slotId);
            ps.setTimestamp(3, Timestamp.valueOf(entryTime));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save parking record: " + e.getMessage(), e);
        }
    }

    /** Sets exit time and fee. Part of the exit transaction. */
    public void closeRecord(Connection con, int recordId, LocalDateTime exitTime, double fee) throws DataAccessException {
        String sql = "UPDATE parking_records SET exit_time = ?, fee = ? WHERE record_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(exitTime));
            ps.setDouble(2, fee);
            ps.setInt(3, recordId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not close parking record: " + e.getMessage(), e);
        }
    }

    /** Active record of a vehicle, row-locked for the surrounding transaction. */
    public Optional<ParkingRecord> findActiveByReg(Connection con, String regNumber) throws DataAccessException {
        String sql = SELECT + "WHERE v.reg_number = ? AND r.exit_time IS NULL FOR UPDATE";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, regNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read parking record: " + e.getMessage(), e);
        }
    }

    /** Active record of a vehicle (plain read, own connection). */
    public Optional<ParkingRecord> findActiveByReg(String regNumber) throws ParkingException {
        String sql = SELECT + "WHERE v.reg_number = ? AND r.exit_time IS NULL";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, regNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read parking record: " + e.getMessage(), e);
        }
    }

    public List<ParkingRecord> findAll() throws ParkingException {
        return query(SELECT + "ORDER BY r.entry_time DESC", null);
    }

    public List<ParkingRecord> findActive() throws ParkingException {
        return query(SELECT + "WHERE r.exit_time IS NULL ORDER BY s.slot_id", null);
    }

    public List<ParkingRecord> findByRegNumber(String regNumber) throws ParkingException {
        return query(SELECT + "WHERE v.reg_number = ? ORDER BY r.entry_time DESC", regNumber);
    }

    public int countByVehicleId(int vehicleId) throws ParkingException {
        String sql = "SELECT COUNT(*) FROM parking_records WHERE vehicle_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, vehicleId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not count records: " + e.getMessage(), e);
        }
    }

    private List<ParkingRecord> query(String sql, String param) throws ParkingException {
        List<ParkingRecord> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (param != null) {
                ps.setString(1, param);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Could not read parking records: " + e.getMessage(), e);
        }
    }

    private ParkingRecord map(ResultSet rs) throws SQLException {
        Vehicle vehicle = Vehicle.create(
                VehicleType.valueOf(rs.getString("vehicle_type")),
                rs.getInt("vehicle_id"), rs.getString("reg_number"),
                rs.getString("owner_name"), rs.getString("contact_no"));
        ParkingSlot slot = new ParkingSlot(
                rs.getInt("slot_id"), rs.getString("slot_number"),
                VehicleType.valueOf(rs.getString("slot_type")), rs.getBoolean("is_occupied"));
        Timestamp exit = rs.getTimestamp("exit_time");
        return new ParkingRecord(
                rs.getInt("record_id"), vehicle, slot,
                rs.getTimestamp("entry_time").toLocalDateTime(),
                exit == null ? null : exit.toLocalDateTime(),
                rs.getBigDecimal("fee").doubleValue());
    }
}
