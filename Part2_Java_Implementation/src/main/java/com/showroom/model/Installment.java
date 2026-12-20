package com.showroom.model;

import com.showroom.exception.BusinessException;
import com.showroom.model.enums.InstallmentStatus;
import com.showroom.util.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** One line of the installment schedule of a credit sale. */
@Entity
@Table(name = "installment")
public class Installment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "installment_id")
    private Long installmentId;

    @Column(name = "installment_number", nullable = false)
    private int installmentNumber;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private InstallmentStatus status = InstallmentStatus.PENDING;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    protected Installment() {
    }

    public Installment(Sale sale, int installmentNumber, LocalDate dueDate, BigDecimal amount) {
        this.sale = sale;
        this.installmentNumber = installmentNumber;
        this.dueDate = dueDate;
        this.amount = Money.scale(amount);
    }

    public void markAsPaid() {
        if (status == InstallmentStatus.PAID) {
            throw new BusinessException("Installment " + installmentNumber + " is already paid.");
        }
        this.status = InstallmentStatus.PAID;
    }

    public void markAsOverdue() {
        if (status == InstallmentStatus.PENDING) {
            this.status = InstallmentStatus.OVERDUE;
        }
    }

    public boolean isOverdue(LocalDate today) {
        return status != InstallmentStatus.PAID && dueDate.isBefore(today);
    }

    public Long getInstallmentId() { return installmentId; }
    public int getInstallmentNumber() { return installmentNumber; }
    public LocalDate getDueDate() { return dueDate; }
    public BigDecimal getAmount() { return amount; }
    public InstallmentStatus getStatus() { return status; }
    public Sale getSale() { return sale; }

    @Override
    public String toString() {
        return String.format("Installment %d | due %s | %s | %s", installmentNumber, dueDate,
                Money.format(amount), status);
    }
}
