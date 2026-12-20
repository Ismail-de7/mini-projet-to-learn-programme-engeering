package com.showroom.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** A promotion created by the administration: sellers may apply it through its code. */
@Entity
@Table(name = "promotion")
public class Promotion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "promotion_id")
    private Long promotionId;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "discount_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountRate;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private boolean active = true;

    protected Promotion() {
    }

    public Promotion(String code, String name, BigDecimal discountRate, LocalDate startDate, LocalDate endDate) {
        this.code = code;
        this.name = name;
        this.discountRate = discountRate;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public boolean isValidOn(LocalDate date) {
        return active && !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    public Long getPromotionId() { return promotionId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public BigDecimal getDiscountRate() { return discountRate; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return String.format("%s - %s (-%s%%) valid %s to %s", code, name, discountRate, startDate, endDate);
    }
}
