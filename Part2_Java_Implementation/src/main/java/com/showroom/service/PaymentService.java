package com.showroom.service;

import com.showroom.exception.BusinessException;
import com.showroom.model.Installment;
import com.showroom.model.Payment;
import com.showroom.model.Sale;
import com.showroom.model.enums.InstallmentStatus;
import com.showroom.model.enums.PaymentMethod;
import com.showroom.model.enums.PaymentType;
import com.showroom.model.enums.SaleStatus;
import com.showroom.model.enums.SaleType;
import com.showroom.util.JpaUtil;
import com.showroom.util.Money;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Payment and installment management (use case "Manage payments"). */
public class PaymentService {

    /** Records the payment of one scheduled installment (the amount must be exactly the installment amount). */
    public Payment payInstallment(Long saleId, Long installmentId, BigDecimal amount, PaymentMethod method) {
        return JpaUtil.inTransaction(em -> {
            Sale sale = em.find(Sale.class, saleId, LockModeType.PESSIMISTIC_WRITE);
            if (sale == null) {
                throw new BusinessException("Sale #" + saleId + " does not exist.");
            }
            if (sale.getSaleType() != SaleType.CREDIT) {
                throw new BusinessException("Sale #" + saleId + " is a cash sale: it has no installments.");
            }
            if (sale.getStatus() == SaleStatus.CANCELLED || sale.getStatus() == SaleStatus.COMPLETED) {
                throw new BusinessException("Sale #" + saleId + " is " + sale.getStatus()
                        + ": no payment can be recorded.");
            }
            Installment installment = em.find(Installment.class, installmentId);
            if (installment == null || !installment.getSale().getSaleId().equals(saleId)) {
                throw new BusinessException("Installment #" + installmentId + " does not belong to sale #"
                        + saleId + ".");
            }
            if (installment.getStatus() == InstallmentStatus.PAID) {
                throw new BusinessException("Installment " + installment.getInstallmentNumber()
                        + " is already paid.");
            }
            if (amount == null || Money.scale(amount).compareTo(installment.getAmount()) != 0) {
                throw new BusinessException("The amount must be exactly " + Money.format(installment.getAmount())
                        + " for installment " + installment.getInstallmentNumber() + ".");
            }
            Payment payment = new Payment(amount, method, PaymentType.INSTALLMENT);
            payment.setInstallment(installment);
            installment.markAsPaid();
            sale.addPayment(payment);
            sale.refreshStatus();
            em.persist(payment);
            return payment;
        });
    }

    /** Pays the oldest unpaid installment of a credit sale. */
    public Payment payNextInstallment(Long saleId, PaymentMethod method) {
        List<Installment> unpaid = JpaUtil.read(em -> em.createQuery(
                "SELECT i FROM Installment i WHERE i.sale.saleId = :id AND i.status <> :paid "
                        + "ORDER BY i.installmentNumber", Installment.class)
                .setParameter("id", saleId).setParameter("paid", InstallmentStatus.PAID)
                .setMaxResults(1).getResultList());
        if (unpaid.isEmpty()) {
            throw new BusinessException("Sale #" + saleId + " has no unpaid installment.");
        }
        Installment next = unpaid.get(0);
        return payInstallment(saleId, next.getInstallmentId(), next.getAmount(), method);
    }

    public List<Payment> paymentHistory(Long saleId) {
        return JpaUtil.read(em -> em.createQuery(
                "SELECT p FROM Payment p WHERE p.sale.saleId = :id ORDER BY p.paymentId", Payment.class)
                .setParameter("id", saleId).getResultList());
    }

    public List<Installment> installmentsOf(Long saleId) {
        return JpaUtil.read(em -> em.createQuery(
                "SELECT i FROM Installment i WHERE i.sale.saleId = :id ORDER BY i.installmentNumber",
                Installment.class).setParameter("id", saleId).getResultList());
    }

    /** Flags late installments as OVERDUE (to be run daily). Returns how many were updated. */
    public int markOverdueInstallments(LocalDate today) {
        return JpaUtil.inTransaction(em -> {
            List<Installment> late = em.createQuery(
                    "SELECT i FROM Installment i WHERE i.status = :pending AND i.dueDate < :today",
                    Installment.class).setParameter("pending", InstallmentStatus.PENDING)
                    .setParameter("today", today).getResultList();
            late.forEach(Installment::markAsOverdue);
            return late.size();
        });
    }
}
