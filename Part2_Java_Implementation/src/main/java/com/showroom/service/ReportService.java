package com.showroom.service;

import com.showroom.model.Installment;
import com.showroom.model.Sale;
import com.showroom.model.Vehicle;
import com.showroom.model.enums.InstallmentStatus;
import com.showroom.model.enums.PaymentStatus;
import com.showroom.model.enums.SaleStatus;
import com.showroom.model.enums.SaleType;
import com.showroom.model.enums.VehicleStatus;
import com.showroom.util.JpaUtil;
import com.showroom.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Reports and statistics (use case "Generate reports"). */
public class ReportService {

    /** Summary of sales over a period (cancelled sales are excluded). */
    public record SalesSummary(LocalDate from, LocalDate to, int count, int cashCount, int creditCount,
                               BigDecimal totalAmount, BigDecimal totalDiscount, BigDecimal collected) { }

    public record CustomerActivity(Long customerId, String name, long purchases, BigDecimal totalSpent) { }

    public List<Sale> salesByPeriod(LocalDate from, LocalDate to) {
        return JpaUtil.read(em -> em.createQuery(
                "SELECT s FROM Sale s WHERE s.saleDate BETWEEN :f AND :t AND s.status <> :c "
                        + "ORDER BY s.saleDate, s.saleId", Sale.class)
                .setParameter("f", from).setParameter("t", to).setParameter("c", SaleStatus.CANCELLED)
                .getResultList());
    }

    public SalesSummary salesSummary(LocalDate from, LocalDate to) {
        List<Sale> sales = salesByPeriod(from, to);
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal discount = BigDecimal.ZERO;
        int cash = 0;
        int credit = 0;
        for (Sale s : sales) {
            total = total.add(s.getTotalAmount());
            discount = discount.add(s.getDiscountAmount());
            if (s.getSaleType() == SaleType.CASH) {
                cash++;
            } else {
                credit++;
            }
        }
        BigDecimal collected = JpaUtil.read(em -> em.createQuery(
                "SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = :s "
                        + "AND p.paymentDate >= :f AND p.paymentDate < :t", BigDecimal.class)
                .setParameter("s", PaymentStatus.COMPLETED)
                .setParameter("f", from.atStartOfDay()).setParameter("t", to.plusDays(1).atStartOfDay())
                .getSingleResult());
        return new SalesSummary(from, to, sales.size(), cash, credit, Money.scale(total), Money.scale(discount),
                Money.scale(collected));
    }

    /** Number of vehicles per status (AVAILABLE / RESERVED / SOLD). */
    public Map<VehicleStatus, Long> stockByStatus() {
        Map<VehicleStatus, Long> result = new EnumMap<>(VehicleStatus.class);
        for (VehicleStatus s : VehicleStatus.values()) {
            result.put(s, 0L);
        }
        List<Object[]> rows = JpaUtil.read(em -> em.createQuery(
                "SELECT v.status, COUNT(v) FROM Vehicle v GROUP BY v.status", Object[].class).getResultList());
        for (Object[] row : rows) {
            result.put((VehicleStatus) row[0], (Long) row[1]);
        }
        return result;
    }

    /** Available vehicles grouped by type (Car / Truck / Motorcycle). */
    public Map<String, Long> availableByType() {
        List<Vehicle> available = JpaUtil.read(em -> em.createQuery(
                "SELECT v FROM Vehicle v WHERE v.status = :s", Vehicle.class)
                .setParameter("s", VehicleStatus.AVAILABLE).getResultList());
        return available.stream().collect(Collectors.groupingBy(v -> v.getClass().getSimpleName(),
                TreeMap::new, Collectors.counting()));
    }

    public List<Vehicle> soldVehicles() {
        return JpaUtil.read(em -> em.createQuery("SELECT v FROM Vehicle v WHERE v.status = :s ORDER BY v.id",
                Vehicle.class).setParameter("s", VehicleStatus.SOLD).getResultList());
    }

    /** Customers ranked by total spent. */
    public List<CustomerActivity> customerActivity() {
        List<Object[]> rows = JpaUtil.read(em -> em.createQuery(
                "SELECT c.customerId, c.lastName, c.firstName, c.companyName, COUNT(s), SUM(s.totalAmount) "
                        + "FROM Sale s JOIN s.customer c WHERE s.status <> :cancelled "
                        + "GROUP BY c.customerId, c.lastName, c.firstName, c.companyName "
                        + "ORDER BY SUM(s.totalAmount) DESC", Object[].class)
                .setParameter("cancelled", SaleStatus.CANCELLED).getResultList());
        return rows.stream().map(r -> {
            String name = r[3] != null ? (String) r[3] : (r[1] + " " + r[2]);
            return new CustomerActivity((Long) r[0], name, (Long) r[4], Money.scale((BigDecimal) r[5]));
        }).collect(Collectors.toList());
    }

    public List<Installment> overdueInstallments() {
        return JpaUtil.read(em -> em.createQuery(
                "SELECT i FROM Installment i WHERE i.status = :o ORDER BY i.dueDate", Installment.class)
                .setParameter("o", InstallmentStatus.OVERDUE).getResultList());
    }
}
