package com.showroom.model;

import com.showroom.model.enums.FuelType;
import com.showroom.model.enums.MotorcycleType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "motorcycle")
public class Motorcycle extends Vehicle {

    @Column(name = "engine_capacity", nullable = false)
    private int engineCapacity; // cc

    @Enumerated(EnumType.STRING)
    @Column(name = "motorcycle_type", nullable = false, length = 20)
    private MotorcycleType motorcycleType;

    protected Motorcycle() {
    }

    public Motorcycle(String brand, String model, int year, BigDecimal price, FuelType fuelType,
                      int engineCapacity, MotorcycleType motorcycleType) {
        super(brand, model, year, price, fuelType);
        this.engineCapacity = engineCapacity;
        this.motorcycleType = motorcycleType;
    }

    @Override
    public String displayInfo() {
        return "[Motorcycle] " + baseInfo() + String.format(" | %d cc, %s", engineCapacity, motorcycleType);
    }

    public int getEngineCapacity() { return engineCapacity; }
    public void setEngineCapacity(int engineCapacity) { this.engineCapacity = engineCapacity; }
    public MotorcycleType getMotorcycleType() { return motorcycleType; }
    public void setMotorcycleType(MotorcycleType motorcycleType) { this.motorcycleType = motorcycleType; }
}
