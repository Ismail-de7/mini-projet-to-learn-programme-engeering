package com.showroom.service;

import com.showroom.exception.BusinessException;
import com.showroom.model.Customer;
import com.showroom.model.Payment;
import com.showroom.model.Promotion;
import com.showroom.model.Sale;
import com.showroom.model.User;
import com.showroom.model.Vehicle;
import com.showroom.model.enums.PaymentMethod;
import com.showroom.model.enums.PaymentType;
import com.showroom.model.enums.Role;
import com.showroom.model.enums.SaleStatus;
import com.showroom.model.enums.SaleType;
import com.showroom.util.JpaUtil;
import com.showroom.util.Money;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Sales management (use case "Sell a vehicle"). Each public method is ONE transaction:
 * if a business rule is violated nothing is saved and the vehicle stays in stock.
 */
public class SaleService {

    /** Maximum manual discount (percent) a seller may grant; an administrator may grant more. */
    public static final BigDecimal MAX_SELLER_DISCOUNT = new BigDecimal("10");
    public static final BigDecimal MAX_ADMIN_DISCOUNT = new BigDecimal("30");
    public static final int MAX_INSTALLMENTS = 60;

    public Sale cashSale(Long customerId, Long vehicleId, Long sellerId, BigDecimal discountRate,
                         String promoCode, PaymentMethod method) {
        return JpaUtil.inTransaction(em -> {
            Sale sale = prepareSale(em, SaleType.CASH, customerId, vehicleId, sellerId, discountRate, promoCode);
            sale.confirm();
            sale.addPayment(new Payment(sale.getTotalAmount(), method, PaymentType.FULL));
            sale.refreshStatus();
            em.persist(sale);
            return sale;
        });
    }

    public Sale creditSale(Long customerId, Long vehicleId, Long sellerId, BigDecimal discountRate,
                           String promoCode, BigDecimal downPayment, int numberOfInstallments,
                           PaymentMethod downPaymentMethod) {
        return JpaUtil.inTransaction(em -> {
            Sale sale = prepareSale(em, SaleType.CREDIT, customerId, vehicleId, sellerId, discountRate, promoCode);
            BigDecimal down = Money.scale(downPayment);
            if (down.signum() < 0 || down.compareTo(sale.getTotalAmount()) >= 0) {
                throw new BusinessException("The down payment must be >= 0 and lower than the total amount ("
                        + Money.format(sale.getTotalAmount()) + ").");
            }
            if (numberOfInstallments < 1 || numberOfInstallments > MAX_INSTALLMENTS) {
                throw new BusinessException("The number of installments must be between 1 and "
                        + MAX_INSTALLMENTS + ".");
            }
            sale.setDownPayment(down);
            sale.setNumberOfInstallments(numberOfInstallments);
            sale.generateInstallments(sale.getSaleDate().plusMonths(1));
            sale.confirm();
            if (down.signum() > 0) {
                sale.addPayment(new Payment(down, downPaymentMethod, PaymentType.DOWN_PAYMENT));
            }
            em.persist(sale);
            return sale;
        });
    }

    /** Cancels a sale and puts the vehicle back in stock (only if nothing has been paid). */
    public Sale cancelSale(Long saleId) {
        return JpaUtil.inTransaction(em -> {
            Sale sale = em.find(Sale.class, saleId, LockModeType.PESSIMISTIC_WRITE);
            if (sale == null) {
                throw new BusinessException("Sale #" + saleId + " does not exist.");
            }
            if (sale.getStatus() == SaleStatus.CANCELLED) {
                throw new BusinessException("Sale #" + saleId + " is already cancelled.");
            }
            if (sale.getTotalPaid().signum() > 0) {
                throw new BusinessException("Sale #" + saleId + " already has payments: it cannot be cancelled.");
            }
            sale.cancel();
            return sale;
        });
    }

    public Sale findById(Long id) {
        return JpaUtil.read(em -> em.find(Sale.class, id));
    }

    public List<Sale> findAll() {
        return JpaUtil.read(em -> em.createQuery("SELECT s FROM Sale s ORDER BY s.saleId", Sale.class)
                .getResultList());
    }

    // ------------------------------------------------------------------ internals

    private Sale prepareSale(EntityManager em, SaleType type, Long customerId, Long vehicleId, Long sellerId,
                             BigDecimal discountRate, String promoCode) {
        Customer customer = em.find(Customer.class, customerId);
        if (customer == null) {
            throw new BusinessException("Customer #" + customerId + " does not exist.");
        }
        User seller = em.find(User.class, sellerId);
        if (seller == null || !seller.isActive()
                || (seller.getRole() != Role.SELLER && seller.getRole() != Role.ADMINISTRATOR)) {
            throw new BusinessException("Only an active seller or administrator can register a sale.");
        }
        // Pessimistic lock: two sellers cannot sell the same vehicle at the same time (rule 2).
        Vehicle vehicle = em.find(Vehicle.class, vehicleId, LockModeType.PESSIMISTIC_WRITE);
        if (vehicle == null) {
            throw new BusinessException("Vehicle #" + vehicleId + " does not exist.");
        }
        if (!vehicle.isAvailable()) {
            throw new BusinessException("Vehicle #" + vehicleId + " is not available (status "
                    + vehicle.getStatus() + "): it cannot be sold.");
        }

        BigDecimal rate = discountRate == null ? BigDecimal.ZERO : discountRate;
        Promotion promotion = null;
        if (promoCode != null && !promoCode.isBlank()) {
            promotion = em.createQuery("SELECT p FROM Promotion p WHERE p.code = :c", Promotion.class)
                    .setParameter("c", promoCode.trim()).getResultStream().findFirst()
                    .orElseThrow(() -> new BusinessException("Unknown promotion code: " + promoCode));
            if (!promotion.isValidOn(LocalDate.now())) {
                throw new BusinessException("Promotion " + promoCode + " is not valid today.");
            }
            rate = promotion.getDiscountRate();   // promotions are pre-authorized by the administration
        } else {
            BigDecimal max = seller.getRole() == Role.ADMINISTRATOR ? MAX_ADMIN_DISCOUNT : MAX_SELLER_DISCOUNT;
            if (rate.signum() < 0 || rate.compareTo(max) > 0) {
                throw new BusinessException("Discount of " + rate + "% is not authorized for role "
                        + seller.getRole() + " (maximum " + max + "%).");
            }
        }

        Sale sale = new Sale(customer, vehicle, seller, type);
        sale.applyDiscount(rate, promotion);
        sale.calculateTotal();
        return sale;
    }
}
