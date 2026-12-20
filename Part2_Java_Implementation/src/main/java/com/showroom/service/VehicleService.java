package com.showroom.service;

import com.showroom.exception.BusinessException;
import com.showroom.model.Car;
import com.showroom.model.Motorcycle;
import com.showroom.model.Truck;
import com.showroom.model.Vehicle;
import com.showroom.model.enums.VehicleStatus;
import com.showroom.util.JpaUtil;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.time.Year;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Vehicle and stock management (use cases "Manage vehicles" and "Manage stock"). */
public class VehicleService {

    public Vehicle addVehicle(Vehicle vehicle) {
        validate(vehicle);
        return JpaUtil.inTransaction(em -> {
            em.persist(vehicle);
            return vehicle;
        });
    }

    public Vehicle updateVehicle(Vehicle vehicle) {
        validate(vehicle);
        if (vehicle.getId() == null) {
            throw new BusinessException("Cannot update a vehicle that has not been saved.");
        }
        return JpaUtil.inTransaction(em -> {
            if (em.find(Vehicle.class, vehicle.getId()) == null) {
                throw new BusinessException("Vehicle #" + vehicle.getId() + " does not exist.");
            }
            return em.merge(vehicle);
        });
    }

    /** A vehicle that is sold, or that appears in any sale, cannot be deleted (traceability, rule 5). */
    public void deleteVehicle(Long id) {
        JpaUtil.inTransaction(em -> {
            Vehicle v = em.find(Vehicle.class, id);
            if (v == null) {
                throw new BusinessException("Vehicle #" + id + " does not exist.");
            }
            Long sales = em.createQuery("SELECT COUNT(s) FROM Sale s WHERE s.vehicle.id = :id", Long.class)
                    .setParameter("id", id).getSingleResult();
            if (v.getStatus() == VehicleStatus.SOLD || sales > 0) {
                throw new BusinessException("Vehicle #" + id + " is linked to a sale and cannot be deleted.");
            }
            em.remove(v);
            return null;
        });
    }

    public Vehicle findById(Long id) {
        return JpaUtil.read(em -> em.find(Vehicle.class, id));
    }

    public List<Vehicle> findAll() {
        return JpaUtil.read(em -> em.createQuery("SELECT v FROM Vehicle v ORDER BY v.id", Vehicle.class)
                .getResultList());
    }

    public List<Vehicle> findAvailable() {
        return search(null, null, VehicleStatus.AVAILABLE, null, null);
    }

    /** Search with optional criteria (null = ignored). type must be Car, Truck or Motorcycle (or null). */
    public List<Vehicle> search(String brand, String model, VehicleStatus status, BigDecimal maxPrice,
                                Class<? extends Vehicle> type) {
        StringBuilder jpql = new StringBuilder("SELECT v FROM Vehicle v WHERE 1 = 1");
        Map<String, Object> params = new HashMap<>();
        if (brand != null && !brand.isBlank()) {
            jpql.append(" AND LOWER(v.brand) LIKE :brand");
            params.put("brand", "%" + brand.trim().toLowerCase() + "%");
        }
        if (model != null && !model.isBlank()) {
            jpql.append(" AND LOWER(v.model) LIKE :model");
            params.put("model", "%" + model.trim().toLowerCase() + "%");
        }
        if (status != null) {
            jpql.append(" AND v.status = :status");
            params.put("status", status);
        }
        if (maxPrice != null) {
            jpql.append(" AND v.price <= :maxPrice");
            params.put("maxPrice", maxPrice);
        }
        if (type != null) {
            if (type != Car.class && type != Truck.class && type != Motorcycle.class) {
                throw new BusinessException("Unknown vehicle type: " + type.getSimpleName());
            }
            jpql.append(" AND TYPE(v) = ").append(type.getSimpleName());
        }
        jpql.append(" ORDER BY v.id");
        return JpaUtil.read(em -> {
            TypedQuery<Vehicle> q = em.createQuery(jpql.toString(), Vehicle.class);
            params.forEach(q::setParameter);
            return q.getResultList();
        });
    }

    /** Puts an available vehicle on hold: a reserved vehicle cannot be sold until the reservation is cancelled. */
    public Vehicle reserve(Long id) {
        return changeStatus(id, VehicleStatus.RESERVED);
    }

    public Vehicle cancelReservation(Long id) {
        return changeStatus(id, VehicleStatus.AVAILABLE);
    }

    private Vehicle changeStatus(Long id, VehicleStatus newStatus) {
        return JpaUtil.inTransaction(em -> {
            Vehicle v = em.find(Vehicle.class, id, LockModeType.PESSIMISTIC_WRITE);
            if (v == null) {
                throw new BusinessException("Vehicle #" + id + " does not exist.");
            }
            v.changeStatus(newStatus);
            return v;
        });
    }

    private void validate(Vehicle v) {
        if (v == null) {
            throw new BusinessException("Vehicle is required.");
        }
        if (v.getBrand() == null || v.getBrand().isBlank() || v.getModel() == null || v.getModel().isBlank()) {
            throw new BusinessException("Brand and model are required.");
        }
        if (v.getYear() < 1950 || v.getYear() > Year.now().getValue() + 1) {
            throw new BusinessException("Invalid model year: " + v.getYear());
        }
        if (v.getPrice() == null || v.getPrice().signum() <= 0) {
            throw new BusinessException("The price must be greater than zero.");
        }
        if (v.getFuelType() == null) {
            throw new BusinessException("Fuel type is required.");
        }
    }
}
