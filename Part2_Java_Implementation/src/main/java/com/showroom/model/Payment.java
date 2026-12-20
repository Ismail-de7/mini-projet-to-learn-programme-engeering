package com.showroom.model;

import com.showroom.model.enums.PaymentMethod;
import com.showroom.model.enums.PaymentStatus;
import com.showroom.model.enums.PaymentType;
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
import java.time.LocalDateTime;

/**
 * An ACTUAL payment received (full payment, down payment or installment payment).
 * The scheduled installments are modelled by the separate Installment class.
 */
@Entity
@Table(name = "payment")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private Long paymentId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "payment_date", nullable = false)
    private LocalDateTime paymentDate = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 15)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_type", nullable = false, length = 15)
    private PaymentType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 15)
    private PaymentStatus status = PaymentStatus.COMPLETED;

    /** Rule 4: every payment belongs to a sale. */
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    /** Only set when the payment settles a scheduled installment. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "installment_id")
    private Installment installment;

    protected Payment() {
    }

    public Payment(BigDecimal amount, PaymentMethod method, PaymentType type) {
        this.amount = Money.scale(amount);
        this.method = method;
        this.type = type;
    }

    public String getDetails() {
        return String.format("Payment #%s | %s | %s | %s | %s | %s", paymentId, paymentDate.toLocalDate(),
                Money.format(amount), type, method, status);
    }

    public Long getPaymentId() { return paymentId; }
    public BigDecimal getAmount() { return amount; }
    public LocalDateTime getPaymentDate() { return paymentDate; }
    public PaymentMethod getMethod() { return method; }
    public PaymentType getType() { return type; }
    public PaymentStatus getStatus() { return status; }
    public Sale getSale() { return sale; }
    public void setSale(Sale sale) { this.sale = sale; }
    public Installment getInstallment() { return installment; }
    public void setInstallment(Installment installment) { this.installment = installment; }

    @Override
    public String toString() {
        return getDetails();
    }
}
