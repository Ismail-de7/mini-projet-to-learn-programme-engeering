package com.showroom.model;

import com.showroom.exception.BusinessException;
import com.showroom.model.enums.FuelType;
import com.showroom.model.enums.VehicleStatus;
import com.showroom.util.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;

/**
 * Abstract parent of Car, Truck and Motorcycle.
 * ORM strategy: JOINED inheritance (one table per class, shared primary key).
 */
@Entity
@Table(name = "vehicle")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vehicle_id")
    private Long id;

    @Column(nullable = false, length = 50)
    private String brand;

    @Column(nullable = false, length = 50)
    private String model;

    @Column(name = "model_year", nullable = false)
    private int year;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type", nullable = false, length = 20)
    private FuelType fuelType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VehicleStatus status = VehicleStatus.AVAILABLE;

    /** Optimistic locking: protects against two concurrent sales of the same vehicle (rule 2). */
    @Version
    private Long version;

    protected Vehicle() {
    }

    protected Vehicle(String brand, String model, int year, BigDecimal price, FuelType fuelType) {
        this.brand = brand;
        this.model = model;
        this.year = year;
        this.price = Money.scale(price);
        this.fuelType = fuelType;
    }

    /** Polymorphic description (each subclass adds its specific attributes). */
    public abstract String displayInfo();

    /** Price after applying a discount rate expressed in percent (0 - 100). */
    public BigDecimal calculateFinalPrice(BigDecimal discountRate) {
        BigDecimal rate = discountRate == null ? BigDecimal.ZERO : discountRate;
        if (rate.signum() < 0 || rate.compareTo(new BigDecimal("100")) > 0) {
            throw new BusinessException("Discount rate must be between 0 and 100 (%).");
        }
        BigDecimal discount = price.multiply(rate).divide(new BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP);
        return Money.scale(price.subtract(discount));
    }

    /** Allowed transitions: AVAILABLE -> RESERVED | SOLD ; RESERVED -> AVAILABLE ; SOLD is final. */
    public void changeStatus(VehicleStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Status is required.");
        }
        if (newStatus == status) {
            return;
        }
        boolean allowed;
        switch (status) {
            case AVAILABLE:
                allowed = newStatus == VehicleStatus.RESERVED || newStatus == VehicleStatus.SOLD;
                break;
            case RESERVED:
                allowed = newStatus == VehicleStatus.AVAILABLE;
                break;
            default:
                allowed = false;
        }
        if (!allowed) {
            throw new BusinessException("Invalid vehicle status change: " + status + " -> " + newStatus);
        }
        this.status = newStatus;
    }

    /** Only used when a sale is cancelled: SOLD -> AVAILABLE is the single exception to the final state. */
    public void releaseAfterCancelledSale() {
        if (status == VehicleStatus.SOLD) {
            this.status = VehicleStatus.AVAILABLE;
        }
    }

    public boolean isAvailable() {
        return status == VehicleStatus.AVAILABLE;
    }

    protected String baseInfo() {
        return String.format("#%s %s %s (%d) - %s - %s - %s", id, brand, model, year, fuelType,
                Money.format(price), status);
    }

    public Long getId() { return id; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = Money.scale(price); }
    public FuelType getFuelType() { return fuelType; }
    public void setFuelType(FuelType fuelType) { this.fuelType = fuelType; }
    public VehicleStatus getStatus() { return status; }
    public Long getVersion() { return version; }

    @Override
    public String toString() {
        return displayInfo();
    }
}
