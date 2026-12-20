package com.showroom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.showroom.exception.BusinessException;
import com.showroom.model.Car;
import com.showroom.model.Customer;
import com.showroom.model.Installment;
import com.showroom.model.Motorcycle;
import com.showroom.model.Payment;
import com.showroom.model.Sale;
import com.showroom.model.User;
import com.showroom.model.Vehicle;
import com.showroom.model.enums.FuelType;
import com.showroom.model.enums.InstallmentStatus;
import com.showroom.model.enums.MotorcycleType;
import com.showroom.model.enums.PaymentMethod;
import com.showroom.model.enums.Role;
import com.showroom.model.enums.SaleStatus;
import com.showroom.model.enums.VehicleStatus;
import com.showroom.service.CustomerService;
import com.showroom.service.PaymentService;
import com.showroom.service.PromotionService;
import com.showroom.service.ReportService;
import com.showroom.service.SaleService;
import com.showroom.service.UserService;
import com.showroom.service.VehicleService;
import com.showroom.util.JpaUtil;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests: real JPA/Hibernate persistence on an in-memory H2 database.تاع باز دوني */
class ShowroomTest {

    private final VehicleService vehicles = new VehicleService();
    private final CustomerService customers = new CustomerService();
    private final UserService users = new UserService();
    private final PromotionService promotions = new PromotionService();
    private final SaleService sales = new SaleService();
    private final PaymentService payments = new PaymentService();
    private final ReportService reports = new ReportService();

    private User seller;
    private User admin;
    private Customer customer;

    @BeforeAll
    static void useTestDatabase() {
        System.setProperty("showroom.pu", "showroomTestPU");
    }

    @AfterAll
    static void closeFactory() {
        JpaUtil.close();
    }

    @BeforeEach
    void setUp() {
        String id = UUID.randomUUID().toString().substring(0, 8);
        seller = users.createUser("Seller " + id, "s" + id, "secret123", Role.SELLER);
        admin = users.createUser("Admin " + id, "a" + id, "secret123", Role.ADMINISTRATOR);
        customer = customers.register(Customer.individual("Benali", "Karim", "Batna", "0550123456", null));
    }

    private Vehicle newCar(String price) {
        return vehicles.addVehicle(new Car("Toyota", "Corolla", 2024, new BigDecimal(price), FuelType.PETROL,
                4, 470, true));
    }

    // ---------------------------------------------------------------- vehicles / ORM persistence

    @Test
    void vehicleIsPersistedAndReloadedWithItsSubclassAttributes() {
        Vehicle saved = vehicles.addVehicle(new Motorcycle("Yamaha", "MT-07", 2025, new BigDecimal("1450000"),
                FuelType.PETROL, 689, MotorcycleType.SPORT));
        Vehicle loaded = vehicles.findById(saved.getId());
        assertTrue(loaded instanceof Motorcycle);
        assertEquals(689, ((Motorcycle) loaded).getEngineCapacity());
        assertEquals(VehicleStatus.AVAILABLE, loaded.getStatus());
    }

    @Test
    void vehicleCanBeUpdatedAndDeletedWhenNeverSold() {
        Vehicle v = newCar("2000000");
        Vehicle toUpdate = vehicles.findById(v.getId());
        toUpdate.setPrice(new BigDecimal("1900000"));
        vehicles.updateVehicle(toUpdate);
        assertEquals(0, new BigDecimal("1900000").compareTo(vehicles.findById(v.getId()).getPrice()));
        vehicles.deleteVehicle(v.getId());
        assertEquals(null, vehicles.findById(v.getId()));
    }

    @Test
    void invalidVehicleIsRejected() {
        assertThrows(BusinessException.class, () -> newCar("0"));
    }

    @Test
    void vehicleStatusTransitionsAreControlled() {
        Vehicle v = newCar("2000000");
        vehicles.reserve(v.getId());
        assertEquals(VehicleStatus.RESERVED, vehicles.findById(v.getId()).getStatus());
        vehicles.cancelReservation(v.getId());
        assertEquals(VehicleStatus.AVAILABLE, vehicles.findById(v.getId()).getStatus());
    }

    // ---------------------------------------------------------------- cash sale

    @Test
    void cashSaleMarksVehicleSoldAndIsCompleted() {
        Vehicle v = newCar("2000000");
        Sale s = sales.cashSale(customer.getCustomerId(), v.getId(), seller.getUserId(), null, null,
                PaymentMethod.CASH);
        assertEquals(SaleStatus.COMPLETED, s.getStatus());
        assertEquals(VehicleStatus.SOLD, vehicles.findById(v.getId()).getStatus());
        List<Payment> history = payments.paymentHistory(s.getSaleId());
        assertEquals(1, history.size());
        assertEquals(0, new BigDecimal("2000000").compareTo(history.get(0).getAmount()));
    }

    @Test
    void vehicleCannotBeSoldTwice() {
        Vehicle v = newCar("2000000");
        sales.cashSale(customer.getCustomerId(), v.getId(), seller.getUserId(), null, null, PaymentMethod.CASH);
        assertThrows(BusinessException.class, () -> sales.cashSale(customer.getCustomerId(), v.getId(),
                seller.getUserId(), null, null, PaymentMethod.CASH));
        assertThrows(BusinessException.class, () -> vehicles.deleteVehicle(v.getId()));
    }

    @Test
    void reservedVehicleCannotBeSold() {
        Vehicle v = newCar("2000000");
        vehicles.reserve(v.getId());
        assertThrows(BusinessException.class, () -> sales.cashSale(customer.getCustomerId(), v.getId(),
                seller.getUserId(), null, null, PaymentMethod.CASH));
    }

    // ---------------------------------------------------------------- discounts

    @Test
    void sellerDiscountAboveLimitIsRejectedAndNothingIsSaved() {
        Vehicle v = newCar("2000000");
        assertThrows(BusinessException.class, () -> sales.cashSale(customer.getCustomerId(), v.getId(),
                seller.getUserId(), new BigDecimal("15"), null, PaymentMethod.CASH));
        assertEquals(VehicleStatus.AVAILABLE, vehicles.findById(v.getId()).getStatus());
    }

    @Test
    void administratorMayGrantLargerDiscountAndAmountIsCorrect() {
        Vehicle v = newCar("2000000");
        Sale s = sales.cashSale(customer.getCustomerId(), v.getId(), admin.getUserId(), new BigDecimal("20"),
                null, PaymentMethod.CASH);
        assertEquals(0, new BigDecimal("1600000").compareTo(s.getTotalAmount()));
        assertEquals(0, new BigDecimal("400000").compareTo(s.getDiscountAmount()));
    }

    @Test
    void validPromotionIsAppliedAndExpiredOneRejected() {
        String code = "P" + UUID.randomUUID().toString().substring(0, 6);
        String old = "O" + UUID.randomUUID().toString().substring(0, 6);
        promotions.create(code, "Test promo", new BigDecimal("5"), LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(10));
        promotions.create(old, "Old promo", new BigDecimal("5"), LocalDate.now().minusDays(30),
                LocalDate.now().minusDays(20));
        Vehicle v = newCar("3200000");
        Sale s = sales.cashSale(customer.getCustomerId(), v.getId(), seller.getUserId(), null, code,
                PaymentMethod.CASH);
        assertEquals(0, new BigDecimal("3040000").compareTo(s.getTotalAmount()));
        Vehicle v2 = newCar("3200000");
        assertThrows(BusinessException.class, () -> sales.cashSale(customer.getCustomerId(), v2.getId(),
                seller.getUserId(), null, old, PaymentMethod.CASH));
    }

    // ---------------------------------------------------------------- credit sale and installments

    @Test
    void creditSaleGeneratesScheduleWhoseSumEqualsRemainingAmount() {
        Vehicle v = newCar("1000000");
        Sale s = sales.creditSale(customer.getCustomerId(), v.getId(), seller.getUserId(), null, null,
                new BigDecimal("2"), 3, PaymentMethod.CASH);   // remaining 999,998.00 / 3 (rounding)
        List<Installment> list = payments.installmentsOf(s.getSaleId());
        assertEquals(3, list.size());
        BigDecimal sum = list.stream().map(Installment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal("999998.00").compareTo(sum));
        assertEquals(SaleStatus.CONFIRMED, sales.findById(s.getSaleId()).getStatus());
        assertEquals(VehicleStatus.SOLD, vehicles.findById(v.getId()).getStatus());
    }

    @Test
    void paymentsCompleteTheCreditSale() {
        Vehicle v = newCar("1200000");
        Sale s = sales.creditSale(customer.getCustomerId(), v.getId(), seller.getUserId(), null, null,
                new BigDecimal("200000"), 2, PaymentMethod.CASH);
        payments.payNextInstallment(s.getSaleId(), PaymentMethod.TRANSFER);
        assertEquals(SaleStatus.CONFIRMED, sales.findById(s.getSaleId()).getStatus());
        payments.payNextInstallment(s.getSaleId(), PaymentMethod.CASH);
        assertEquals(SaleStatus.COMPLETED, sales.findById(s.getSaleId()).getStatus());
        assertEquals(3, payments.paymentHistory(s.getSaleId()).size());   // down payment + 2 installments
        assertTrue(payments.installmentsOf(s.getSaleId()).stream()
                .allMatch(i -> i.getStatus() == InstallmentStatus.PAID));
        assertThrows(BusinessException.class, () -> payments.payNextInstallment(s.getSaleId(), PaymentMethod.CASH));
    }

    @Test
    void wrongOrRepeatedInstallmentPaymentIsRejected() {
        Vehicle v = newCar("1200000");
        Sale s = sales.creditSale(customer.getCustomerId(), v.getId(), seller.getUserId(), null, null,
                new BigDecimal("200000"), 2, PaymentMethod.CASH);
        Installment first = payments.installmentsOf(s.getSaleId()).get(0);
        assertThrows(BusinessException.class, () -> payments.payInstallment(s.getSaleId(),
                first.getInstallmentId(), new BigDecimal("10"), PaymentMethod.CASH));
        payments.payInstallment(s.getSaleId(), first.getInstallmentId(), first.getAmount(), PaymentMethod.CASH);
        assertThrows(BusinessException.class, () -> payments.payInstallment(s.getSaleId(),
                first.getInstallmentId(), first.getAmount(), PaymentMethod.CASH));
    }

    @Test
    void installmentPaymentOnCashSaleIsRejected() {
        Vehicle v = newCar("2000000");
        Sale s = sales.cashSale(customer.getCustomerId(), v.getId(), seller.getUserId(), null, null,
                PaymentMethod.CASH);
        assertThrows(BusinessException.class, () -> payments.payNextInstallment(s.getSaleId(), PaymentMethod.CASH));
    }

    @Test
    void invalidCreditParametersAreRejected() {
        Vehicle v = newCar("1000000");
        assertThrows(BusinessException.class, () -> sales.creditSale(customer.getCustomerId(), v.getId(),
                seller.getUserId(), null, null, new BigDecimal("1000000"), 3, PaymentMethod.CASH));
        assertThrows(BusinessException.class, () -> sales.creditSale(customer.getCustomerId(), v.getId(),
                seller.getUserId(), null, null, BigDecimal.ZERO, 0, PaymentMethod.CASH));
        assertEquals(VehicleStatus.AVAILABLE, vehicles.findById(v.getId()).getStatus());
    }

    @Test
    void cancelledSaleReturnsTheVehicleToStock() {
        Vehicle v = newCar("1000000");
        Sale s = sales.creditSale(customer.getCustomerId(), v.getId(), seller.getUserId(), null, null,
                BigDecimal.ZERO, 2, PaymentMethod.CASH);
        sales.cancelSale(s.getSaleId());
        assertEquals(VehicleStatus.AVAILABLE, vehicles.findById(v.getId()).getStatus());
        assertEquals(SaleStatus.CANCELLED, sales.findById(s.getSaleId()).getStatus());
    }

    // ---------------------------------------------------------------- users, customers, reports

    @Test
    void passwordIsHashedAndAuthenticationWorks() {
        User u = users.authenticate(seller.getLogin(), "secret123");
        assertEquals(seller.getUserId(), u.getUserId());
        assertFalse(u.toString().contains("secret123"));
        assertThrows(BusinessException.class, () -> users.authenticate(seller.getLogin(), "bad"));
        users.deactivate(seller.getUserId());
        assertThrows(BusinessException.class, () -> users.authenticate(seller.getLogin(), "secret123"));
    }

    @Test
    void inactiveSellerCannotSell() {
        Vehicle v = newCar("2000000");
        users.deactivate(seller.getUserId());
        assertThrows(BusinessException.class, () -> sales.cashSale(customer.getCustomerId(), v.getId(),
                seller.getUserId(), null, null, PaymentMethod.CASH));
    }

    @Test
    void customerPurchaseHistoryAndReports() {
        Customer c = customers.register(Customer.company("SARL Test " + UUID.randomUUID(), null, null,
                "Batna", "0661000000", "contact@test.dz"));
        Vehicle v = newCar("2000000");
        sales.cashSale(c.getCustomerId(), v.getId(), seller.getUserId(), null, null, PaymentMethod.CASH);
        assertEquals(1, customers.purchaseHistory(c.getCustomerId()).size());
        ReportService.SalesSummary sum = reports.salesSummary(LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(1));
        assertTrue(sum.count() >= 1);
        assertTrue(reports.stockByStatus().get(VehicleStatus.SOLD) >= 1);
        assertTrue(reports.customerActivity().stream().anyMatch(a -> a.customerId().equals(c.getCustomerId())));
    }

    @Test
    void invalidCustomerIsRejected() {
        assertThrows(BusinessException.class, () -> customers.register(
                Customer.individual("Only", "", "x", "0555", null)));
        assertThrows(BusinessException.class, () -> customers.register(
                Customer.individual("A", "B", "x", "0555", "bad-email")));
    }
}
