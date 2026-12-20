package com.showroom.service;

import com.showroom.exception.BusinessException;
import com.showroom.model.Customer;
import com.showroom.model.Sale;
import com.showroom.model.enums.CustomerType;
import com.showroom.util.JpaUtil;
import java.util.List;

/** Customer management (use case "Manage customers"). */
public class CustomerService {

    public Customer register(Customer customer) {
        validate(customer);
        return JpaUtil.inTransaction(em -> {
            em.persist(customer);
            return customer;
        });
    }

    public Customer update(Customer customer) {
        validate(customer);
        if (customer.getCustomerId() == null) {
            throw new BusinessException("Cannot update a customer that has not been registered.");
        }
        return JpaUtil.inTransaction(em -> {
            if (em.find(Customer.class, customer.getCustomerId()) == null) {
                throw new BusinessException("Customer #" + customer.getCustomerId() + " does not exist.");
            }
            return em.merge(customer);
        });
    }

    public Customer findById(Long id) {
        return JpaUtil.read(em -> em.find(Customer.class, id));
    }

    public List<Customer> findAll() {
        return JpaUtil.read(em -> em.createQuery("SELECT c FROM Customer c ORDER BY c.customerId", Customer.class)
                .getResultList());
    }

    /** Search by last name, first name or company name (partial, case-insensitive). */
    public List<Customer> searchByName(String text) {
        String pattern = "%" + (text == null ? "" : text.trim().toLowerCase()) + "%";
        return JpaUtil.read(em -> em.createQuery(
                "SELECT c FROM Customer c WHERE LOWER(c.lastName) LIKE :p OR LOWER(c.firstName) LIKE :p "
                        + "OR LOWER(c.companyName) LIKE :p ORDER BY c.customerId", Customer.class)
                .setParameter("p", pattern).getResultList());
    }

    /** Purchase history of a customer, most recent first. */
    public List<Sale> purchaseHistory(Long customerId) {
        return JpaUtil.read(em -> em.createQuery(
                "SELECT s FROM Sale s WHERE s.customer.customerId = :id ORDER BY s.saleDate DESC, s.saleId DESC",
                Sale.class).setParameter("id", customerId).getResultList());
    }

    private void validate(Customer c) {
        if (c == null || c.getType() == null) {
            throw new BusinessException("Customer type (individual / company) is required.");
        }
        if (c.getPhone() == null || c.getPhone().isBlank()) {
            throw new BusinessException("Phone number is required.");
        }
        if (c.getType() == CustomerType.INDIVIDUAL
                && (isBlank(c.getLastName()) || isBlank(c.getFirstName()))) {
            throw new BusinessException("Last name and first name are required for an individual.");
        }
        if (c.getType() == CustomerType.COMPANY && isBlank(c.getCompanyName())) {
            throw new BusinessException("Company name is required for a company.");
        }
        if (!isBlank(c.getEmail()) && !c.getEmail().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new BusinessException("Invalid e-mail address: " + c.getEmail());
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
