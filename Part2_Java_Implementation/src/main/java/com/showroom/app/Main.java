package com.showroom.app;

import com.showroom.exception.BusinessException;
import com.showroom.model.Car;
import com.showroom.model.Customer;
import com.showroom.model.Installment;
import com.showroom.model.Motorcycle;
import com.showroom.model.Payment;
import com.showroom.model.Sale;
import com.showroom.model.Truck;
import com.showroom.model.User;
import com.showroom.model.Vehicle;
import com.showroom.model.enums.FuelType;
import com.showroom.model.enums.MotorcycleType;
import com.showroom.model.enums.PaymentMethod;
import com.showroom.model.enums.Role;
import com.showroom.model.enums.VehicleStatus;
import com.showroom.service.CustomerService;
import com.showroom.service.PaymentService;
import com.showroom.service.PromotionService;
import com.showroom.service.ReportService;
import com.showroom.service.SaleService;
import com.showroom.service.UserService;
import com.showroom.service.VehicleService;
import com.showroom.util.JpaUtil;
import com.showroom.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Executable demonstration: runs every main use case and business rule against the real database
 * (through JPA/Hibernate) and prints the result of each step.
 * Run it with:  mvn compile exec:java
 */
public class Main {

    private static final VehicleService vehicles = new VehicleService();
    private static final CustomerService customers = new CustomerService();
    private static final UserService users = new UserService();
    private static final PromotionService promotions = new PromotionService();
    private static final SaleService sales = new SaleService();
    private static final PaymentService payments = new PaymentService();
    private static final ReportService reports = new ReportService();

    public static void main(String[] args) {
        try {
            run();
        } finally {
            JpaUtil.close();
        }
    }

    private static void run() {
        title("0. DATABASE CONNECTION + SAMPLE DATA");
        User admin = users.createUser("Amine Khelifi", "admin", "admin123", Role.ADMINISTRATOR);
        User seller = users.createUser("Sofiane Mansouri", "seller1", "seller123", Role.SELLER);
        User stock = users.createUser("Yacine Hamdi", "stock1", "stock123", Role.STOCK_MANAGER);
        users.findAll().forEach(u -> info(u.toString()));
        LocalDate today = LocalDate.now();
        promotions.create("WINTER2026", "Winter promotion", new BigDecimal("5"), today.minusDays(14),
                today.plusMonths(2));
        promotions.create("OLD2025", "Expired promotion", new BigDecimal("8"), today.minusMonths(14),
                today.minusMonths(12));

        title("1. MANAGE USERS - authentication");
        User logged = users.authenticate("seller1", "seller123");
        ok("Authentication succeeded for " + logged.getName() + " (" + logged.getRole() + ")");
        expectError("Wrong password", () -> users.authenticate("seller1", "wrong"));

        title("2. MANAGE VEHICLES - add (Car, Motorcycle, Truck)");
        Vehicle corolla = vehicles.addVehicle(new Car("Toyota", "Corolla", 2024, new BigDecimal("3200000"),
                FuelType.PETROL, 4, 470, true));
        Vehicle mt07 = vehicles.addVehicle(new Motorcycle("Yamaha", "MT-07", 2025, new BigDecimal("1450000"),
                FuelType.PETROL, 689, MotorcycleType.SPORT));
        Vehicle nqr = vehicles.addVehicle(new Truck("Isuzu", "NQR", 2023, new BigDecimal("6800000"),
                FuelType.DIESEL, new BigDecimal("5000"), 2));
        Vehicle accent = vehicles.addVehicle(new Car("Hyundai", "Accent", 2024, new BigDecimal("2600000"),
                FuelType.PETROL, 4, 390, true));
        Vehicle symbol = vehicles.addVehicle(new Car("Renault", "Symbol", 2022, new BigDecimal("1900000"),
                FuelType.LPG, 4, 510, false));
        vehicles.findAll().forEach(v -> info(v.displayInfo()));
        expectError("Invalid vehicle (price = 0)", () -> vehicles.addVehicle(new Car("Fiat", "Tipo", 2023,
                BigDecimal.ZERO, FuelType.DIESEL, 4, 480, true)));

        title("3. MANAGE VEHICLES - search, modify, delete");
        info("Search brand contains 'toy':");
        vehicles.search("toy", null, null, null, null).forEach(v -> info("   " + v.displayInfo()));
        info("Search Motorcycle only:");
        vehicles.search(null, null, null, null, Motorcycle.class).forEach(v -> info("   " + v.displayInfo()));
        Vehicle toModify = vehicles.findById(accent.getId());
        toModify.setPrice(new BigDecimal("2550000"));
        Vehicle modified = vehicles.updateVehicle(toModify);
        ok("Price modified: " + modified.displayInfo());
        vehicles.deleteVehicle(symbol.getId());
        ok("Vehicle #" + symbol.getId() + " deleted. Remaining in stock: " + vehicles.findAll().size());

        title("4. MANAGE CUSTOMERS - register, update, search");
        Customer karim = customers.register(Customer.individual("Benali", "Karim", "12 Rue des Freres, Batna",
                "0550123456", "karim.benali@mail.dz"));
        Customer company = customers.register(Customer.company("SARL TransAlger", "Mebarki", "Nadia",
                "Zone industrielle, Batna", "0661987654", "contact@transalger.dz"));
        customers.findAll().forEach(c -> info(c.displayInfo()));
        karim.setAddress("45 Cite 1000 logements, Batna");
        ok("Updated: " + customers.update(karim).displayInfo());
        info("Search 'trans': " + customers.searchByName("trans").size() + " result(s)");
        expectError("Invalid e-mail", () -> customers.register(Customer.individual("Test", "User", "-",
                "0555000000", "not-an-email")));

        title("5. SELL A VEHICLE - CREDIT SALE with promotion (down payment 640,000 DZD, 4 installments)");
        Sale credit = sales.creditSale(karim.getCustomerId(), corolla.getId(), seller.getUserId(), null,
                "WINTER2026", new BigDecimal("640000"), 4, PaymentMethod.CASH);
        info(credit.toString());
        info("Vehicle status after sale: " + vehicles.findById(corolla.getId()).getStatus());
        payments.installmentsOf(credit.getSaleId()).forEach(i -> info("   " + i));
        payments.paymentHistory(credit.getSaleId()).forEach(p -> info("   " + p.getDetails()));

        title("6. SELL A VEHICLE - CASH SALE with manual discount (5 %)");
        Sale cash = sales.cashSale(company.getCustomerId(), accent.getId(), seller.getUserId(),
                new BigDecimal("5"), null, PaymentMethod.TRANSFER);
        info(cash.toString());
        payments.paymentHistory(cash.getSaleId()).forEach(p -> info("   " + p.getDetails()));

        title("7. BUSINESS RULES - error cases (nothing must be saved)");
        expectError("Sell an already SOLD vehicle", () -> sales.cashSale(company.getCustomerId(), corolla.getId(),
                seller.getUserId(), null, null, PaymentMethod.CASH));
        expectError("Discount above the seller limit (15 %)", () -> sales.cashSale(karim.getCustomerId(),
                mt07.getId(), seller.getUserId(), new BigDecimal("15"), null, PaymentMethod.CASH));
        expectError("Expired promotion code", () -> sales.cashSale(karim.getCustomerId(), mt07.getId(),
                seller.getUserId(), null, "OLD2025", PaymentMethod.CASH));
        expectError("Stock manager cannot register a sale", () -> sales.cashSale(karim.getCustomerId(),
                mt07.getId(), stock.getUserId(), null, null, PaymentMethod.CASH));
        expectError("Delete a sold vehicle", () -> vehicles.deleteVehicle(corolla.getId()));
        expectError("Credit sale with down payment >= total", () -> sales.creditSale(karim.getCustomerId(),
                mt07.getId(), seller.getUserId(), null, null, new BigDecimal("2000000"), 3, PaymentMethod.CASH));
        info("Motorcycle still " + vehicles.findById(mt07.getId()).getStatus() + " after all the failed attempts");

        title("8. STOCK - reserve / cancel reservation");
        vehicles.reserve(nqr.getId());
        ok("Truck reserved: " + vehicles.findById(nqr.getId()).getStatus());
        expectError("Sell a RESERVED vehicle", () -> sales.cashSale(karim.getCustomerId(), nqr.getId(),
                seller.getUserId(), null, null, PaymentMethod.CASH));
        vehicles.cancelReservation(nqr.getId());
        ok("Reservation cancelled: " + vehicles.findById(nqr.getId()).getStatus());

        title("9. MANAGE PAYMENTS - installments of the credit sale");
        Installment first = payments.installmentsOf(credit.getSaleId()).get(0);
        expectError("Wrong amount for installment 1", () -> payments.payInstallment(credit.getSaleId(),
                first.getInstallmentId(), new BigDecimal("1000"), PaymentMethod.CASH));
        expectError("Installment payment on a CASH sale", () -> payments.payNextInstallment(cash.getSaleId(),
                PaymentMethod.CASH));
        Payment p1 = payments.payInstallment(credit.getSaleId(), first.getInstallmentId(), first.getAmount(),
                PaymentMethod.TRANSFER);
        ok("Recorded: " + p1.getDetails());
        expectError("Pay installment 1 twice", () -> payments.payInstallment(credit.getSaleId(),
                first.getInstallmentId(), first.getAmount(), PaymentMethod.CASH));
        showSale(credit.getSaleId());
        for (int i = 0; i < 3; i++) {
            ok("Recorded: " + payments.payNextInstallment(credit.getSaleId(), PaymentMethod.CASH).getDetails());
        }
        showSale(credit.getSaleId());
        expectError("Payment on a COMPLETED sale", () -> payments.payNextInstallment(credit.getSaleId(),
                PaymentMethod.CASH));

        title("10. CUSTOMER PURCHASE HISTORY");
        List<Sale> history = customers.purchaseHistory(karim.getCustomerId());
        history.forEach(s -> info(s + " | " + s.getVehicle().getBrand() + " " + s.getVehicle().getModel()));

        title("11. REPORTS");
        ReportService.SalesSummary sum = reports.salesSummary(today.minusDays(1), today.plusDays(1));
        info("Sales summary: " + sum.count() + " sale(s) (" + sum.cashCount() + " cash / " + sum.creditCount()
                + " credit), total " + Money.format(sum.totalAmount()) + ", discounts "
                + Money.format(sum.totalDiscount()) + ", cash collected " + Money.format(sum.collected()));
        info("Stock by status: " + reports.stockByStatus());
        info("Available vehicles by type: " + reports.availableByType());
        info("Sold vehicles:");
        reports.soldVehicles().forEach(v -> info("   " + v.displayInfo()));
        info("Customer activity:");
        reports.customerActivity().forEach(a -> info("   " + a.name() + " - " + a.purchases() + " purchase(s) - "
                + Money.format(a.totalSpent())));
        info("Installments marked overdue today: " + payments.markOverdueInstallments(today));

        title("12. DATABASE CHECK - data re-read from MySQL with a brand new EntityManager");
        long nbVehicles = JpaUtil.read(em -> em.createQuery("SELECT COUNT(v) FROM Vehicle v", Long.class)
                .getSingleResult());
        long nbSold = JpaUtil.read(em -> em.createQuery("SELECT COUNT(v) FROM Vehicle v WHERE v.status = :s",
                Long.class).setParameter("s", VehicleStatus.SOLD).getSingleResult());
        long nbPayments = JpaUtil.read(em -> em.createQuery("SELECT COUNT(p) FROM Payment p", Long.class)
                .getSingleResult());
        info("vehicles in DB: " + nbVehicles + " | sold: " + nbSold + " | payments: " + nbPayments);
        System.out.println("\nDemo finished. Check the tables with MySQL Workbench / phpMyAdmin (database showroom_db).");
    }

    private static void showSale(Long saleId) {
        Sale s = sales.findById(saleId);
        BigDecimal remaining = JpaUtil.read(em -> em.find(Sale.class, saleId).getRemainingAmount());
        info(s + " | remaining to pay: " + Money.format(remaining));
    }

    // ------------------------------------------------------------------ console helpers

    private static void title(String text) {
        System.out.println("\n==== " + text + " ====");
    }

    private static void info(String text) {
        System.out.println("  " + text);
    }

    private static void ok(String text) {
        System.out.println("  [OK]   " + text);
    }

    /** Runs an action that MUST be rejected by a business rule. */
    private static void expectError(String scenario, Runnable action) {
        try {
            action.run();
            System.out.println("  [FAIL] " + scenario + " -> should have been rejected!");
        } catch (BusinessException e) {
            System.out.println("  [OK]   " + scenario + " -> rejected: " + e.getMessage());
        }
    }
}
