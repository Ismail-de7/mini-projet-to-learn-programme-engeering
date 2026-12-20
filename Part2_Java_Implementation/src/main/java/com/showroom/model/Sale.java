package com.showroom.model;

import com.showroom.exception.BusinessException;
import com.showroom.model.enums.PaymentStatus;
import com.showroom.model.enums.SaleStatus;
import com.showroom.model.enums.SaleType;
import com.showroom.util.Money;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** The sale of ONE vehicle to ONE customer by a seller. Aggregates its installments and payments. */
@Entity
@Table(name = "sale")
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sale_id")
    private Long saleId;

    @Column(name = "sale_date", nullable = false)
    private LocalDate saleDate = LocalDate.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "sale_type", nullable = false, length = 10)
    private SaleType saleType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private SaleStatus status = SaleStatus.PENDING;

    @Column(name = "discount_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountRate = Money.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount = Money.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount = Money.ZERO;

    @Column(name = "down_payment", nullable = false, precision = 12, scale = 2)
    private BigDecimal downPayment = Money.ZERO;

    @Column(name = "number_of_installments", nullable = false)
    private int numberOfInstallments;

    @ManyToOne(optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @ManyToOne
    @JoinColumn(name = "promotion_id")
    private Promotion promotion;

    /** Composition: installments and payments cannot exist without their sale. */
    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("installmentNumber ASC")
    private List<Installment> installments = new ArrayList<>();

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL)
    @OrderBy("paymentId ASC")
    private List<Payment> payments = new ArrayList<>();

    protected Sale() {
    }

    public Sale(Customer customer, Vehicle vehicle, User seller, SaleType saleType) {
        this.customer = customer;
        this.vehicle = vehicle;
        this.seller = seller;
        this.saleType = saleType;
    }

    /** Stores the discount rate (percent) and the optional promotion that justifies it. */
    public void applyDiscount(BigDecimal rate, Promotion promo) {
        this.discountRate = Money.scale(rate == null ? BigDecimal.ZERO : rate);
        this.promotion = promo;
    }

    /** Final amount = vehicle price - discount. */
    public BigDecimal calculateTotal() {
        BigDecimal finalPrice = vehicle.calculateFinalPrice(discountRate);
        this.discountAmount = Money.scale(vehicle.getPrice().subtract(finalPrice));
        this.totalAmount = finalPrice;
        return finalPrice;
    }

    /**
     * Builds the installment schedule of a credit sale: (total - downPayment) is split into
     * numberOfInstallments equal parts (rounded down); the last installment absorbs the rounding remainder.
     */
    public void generateInstallments(LocalDate firstDueDate) {
        if (saleType != SaleType.CREDIT) {
            throw new BusinessException("Only a credit sale has an installment schedule.");
        }
        if (numberOfInstallments < 1) {
            throw new BusinessException("A credit sale needs at least one installment.");
        }
        installments.clear();
        BigDecimal remaining = totalAmount.subtract(downPayment);
        BigDecimal base = remaining.divide(BigDecimal.valueOf(numberOfInstallments), 2, RoundingMode.DOWN);
        BigDecimal allocated = BigDecimal.ZERO;
        for (int i = 1; i <= numberOfInstallments; i++) {
            BigDecimal amount = (i == numberOfInstallments) ? remaining.subtract(allocated) : base;
            allocated = allocated.add(amount);
            installments.add(new Installment(this, i, firstDueDate.plusMonths(i - 1L), amount));
        }
    }

    /** Confirms the sale (rules 1 and 2): the vehicle must be available and becomes SOLD. */
    public void confirm() {
        if (!vehicle.isAvailable()) {
            throw new BusinessException("Vehicle " + vehicle.getBrand() + " " + vehicle.getModel()
                    + " is not available (status " + vehicle.getStatus() + "): it cannot be sold.");
        }
        vehicle.changeStatus(com.showroom.model.enums.VehicleStatus.SOLD);
        this.status = SaleStatus.CONFIRMED;
    }

    /** Cancels a confirmed sale: the vehicle goes back to stock. */
    public void cancel() {
        if (status == SaleStatus.CANCELLED) {
            throw new BusinessException("The sale is already cancelled.");
        }
        vehicle.releaseAfterCancelledSale();
        this.status = SaleStatus.CANCELLED;
    }

    public void addPayment(Payment payment) {
        payment.setSale(this);
        payments.add(payment);
    }

    public BigDecimal getTotalPaid() {
        BigDecimal sum = BigDecimal.ZERO;
        for (Payment p : payments) {
            if (p.getStatus() == PaymentStatus.COMPLETED) {
                sum = sum.add(p.getAmount());
            }
        }
        return Money.scale(sum);
    }

    public BigDecimal getRemainingAmount() {
        return Money.scale(totalAmount.subtract(getTotalPaid()));
    }

    /** The sale becomes COMPLETED when nothing remains to be paid. */
    public void refreshStatus() {
        if (status != SaleStatus.CANCELLED && status != SaleStatus.PENDING
                && getRemainingAmount().signum() <= 0) {
            this.status = SaleStatus.COMPLETED;
        }
    }

    public Long getSaleId() { return saleId; }
    public LocalDate getSaleDate() { return saleDate; }
    public SaleType getSaleType() { return saleType; }
    public SaleStatus getStatus() { return status; }
    public BigDecimal getDiscountRate() { return discountRate; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getDownPayment() { return downPayment; }
    public void setDownPayment(BigDecimal downPayment) { this.downPayment = Money.scale(downPayment); }
    public int getNumberOfInstallments() { return numberOfInstallments; }
    public void setNumberOfInstallments(int n) { this.numberOfInstallments = n; }
    public Customer getCustomer() { return customer; }
    public Vehicle getVehicle() { return vehicle; }
    public User getSeller() { return seller; }
    public Promotion getPromotion() { return promotion; }
    public List<Installment> getInstallments() { return installments; }
    public List<Payment> getPayments() { return payments; }

    /** Does not touch lazy collections, so it is safe to call outside a transaction. */
    @Override
    public String toString() {
        return String.format("Sale #%s | %s | %s | total %s (discount %s%%) | %s", saleId, saleDate, saleType,
                Money.format(totalAmount), discountRate, status);
    }
}
