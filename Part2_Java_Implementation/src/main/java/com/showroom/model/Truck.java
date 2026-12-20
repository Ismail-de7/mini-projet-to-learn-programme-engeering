package com.showroom.model;

import com.showroom.model.enums.FuelType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "truck")
public class Truck extends Vehicle {

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal payload; // kg

    @Column(name = "number_of_axles", nullable = false)
    private int numberOfAxles;

    protected Truck() {
    }

    public Truck(String brand, String model, int year, BigDecimal price, FuelType fuelType,
                 BigDecimal payload, int numberOfAxles) {
        super(brand, model, year, price, fuelType);
        this.payload = payload;
        this.numberOfAxles = numberOfAxles;
    }

    @Override
    public String displayInfo() {
        return "[Truck] " + baseInfo() + String.format(" | payload %s kg, %d axles", payload, numberOfAxles);
    }

    public BigDecimal getPayload() { return payload; }
    public void setPayload(BigDecimal payload) { this.payload = payload; }
    public int getNumberOfAxles() { return numberOfAxles; }
    public void setNumberOfAxles(int numberOfAxles) { this.numberOfAxles = numberOfAxles; }
}
