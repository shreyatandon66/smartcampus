package dao;

import config.DatabaseConnection;
import exception.DataAccessException;
import exception.DuplicateVehicleException;
import exception.ParkingException;
import model.Vehicle;
import model.VehicleType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** JDBC access for the vehicles table. Every query uses PreparedStatement (no SQL injection). */
public class VehicleDAO implements CrudDAO<Vehicle, Integer> {

    private static final String COLUMNS = "vehicle_id, reg_number, owner_name, vehicle_type, contact_no";

    @Override
    public int insert(Vehicle v) throws ParkingException {
        String sql = "INSERT INTO vehicles (reg_number, owner_name, vehicle_type, contact_no) VALUES (?, ?, ?, ?)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, v.getRegNumber());
            ps.setString(2, v.getOwnerName());
            ps.setString(3, v.getType().name());
            ps.setString(4, v.getContactNo());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    v.setVehicleId(keys.getInt(1));
                }
            }
            return v.getVehicleId();
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new DuplicateVehicleException("Vehicle " + v.getRegNumber() + " is already registered.", e);
        } catch (SQLException e) {
            throw new DataAccessException("Could not insert vehicle: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Vehicle> findById(Integer id) throws ParkingException {
        String sql = "SELECT " + COLUMNS + " FROM vehicles WHERE vehicle_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read vehicle: " + e.getMessage(), e);
        }
    }

    public Optional<Vehicle> findByRegNumber(String regNumber) throws ParkingException {
        try (Connection con = DatabaseConnection.getConnection()) {
            return findByRegNumber(con, regNumber);
        } catch (SQLException e) {
            throw new DataAccessException("Could not close connection: " + e.getMessage(), e);
        }
    }

    /** Variant used inside a transaction (the caller owns the connection). */
    public Optional<Vehicle> findByRegNumber(Connection con, String regNumber) throws DataAccessException {
        String sql = "SELECT " + COLUMNS + " FROM vehicles WHERE reg_number = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, regNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not search vehicle: " + e.getMessage(), e);
        }
    }

    public boolean existsByRegNumber(String regNumber) throws ParkingException {
        return findByRegNumber(regNumber).isPresent();
    }

    @Override
    public List<Vehicle> findAll() throws ParkingException {
        String sql = "SELECT " + COLUMNS + " FROM vehicles ORDER BY reg_number";
        List<Vehicle> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Could not list vehicles: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(Vehicle v) throws ParkingException {
        String sql = "UPDATE vehicles SET owner_name = ?, vehicle_type = ?, contact_no = ? WHERE vehicle_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, v.getOwnerName());
            ps.setString(2, v.getType().name());
            ps.setString(3, v.getContactNo());
            ps.setInt(4, v.getVehicleId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not update vehicle: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(Integer id) throws ParkingException {
        String sql = "DELETE FROM vehicles WHERE vehicle_id = ?";     // history rows are removed by ON DELETE CASCADE
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete vehicle: " + e.getMessage(), e);
        }
    }

    private Vehicle map(ResultSet rs) throws SQLException {
        return Vehicle.create(
                VehicleType.valueOf(rs.getString("vehicle_type")),
                rs.getInt("vehicle_id"),
                rs.getString("reg_number"),
                rs.getString("owner_name"),
                rs.getString("contact_no"));
    }
}
