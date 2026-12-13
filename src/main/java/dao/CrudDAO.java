package dao;

import exception.ParkingException;

import java.util.List;
import java.util.Optional;

/**
 * Generic DAO contract (Generics + Interfaces).
 *
 * @param <T>  entity type
 * @param <ID> primary key type
 */
public interface CrudDAO<T, ID> {
    /** @return the generated primary key */
    int insert(T entity) throws ParkingException;

    Optional<T> findById(ID id) throws ParkingException;

    List<T> findAll() throws ParkingException;

    boolean update(T entity) throws ParkingException;

    boolean delete(ID id) throws ParkingException;
}
