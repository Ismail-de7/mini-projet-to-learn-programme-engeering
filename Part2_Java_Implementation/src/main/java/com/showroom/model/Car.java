package com.showroom.model;

import com.showroom.model.enums.FuelType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "car")
public class Car extends Vehicle {

    @Column(name = "number_of_doors", nullable = false)
    private int numberOfDoors;

    @Column(name = "trunk_capacity")
    private int trunkCapacity; // litres

    @Column(name = "air_conditioning", nullable = false)
    private boolean airConditioning;

    protected Car() {
    }

    public Car(String brand, String model, int year, BigDecimal price, FuelType fuelType,
               int numberOfDoors, int trunkCapacity, boolean airConditioning) {
        super(brand, model, year, price, fuelType);
        this.numberOfDoors = numberOfDoors;
        this.trunkCapacity = trunkCapacity;
        this.airConditioning = airConditioning;
    }

    @Override
    public String displayInfo() {
        return "[Car] " + baseInfo() + String.format(" | %d doors, trunk %d L, A/C: %s",
                numberOfDoors, trunkCapacity, airConditioning ? "yes" : "no");
    }

    public int getNumberOfDoors() { return numberOfDoors; }
    public void setNumberOfDoors(int numberOfDoors) { this.numberOfDoors = numberOfDoors; }
    public int getTrunkCapacity() { return trunkCapacity; }
    public void setTrunkCapacity(int trunkCapacity) { this.trunkCapacity = trunkCapacity; }
    public boolean isAirConditioning() { return airConditioning; }
    public void setAirConditioning(boolean airConditioning) { this.airConditioning = airConditioning; }
}
