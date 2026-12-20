package com.showroom.model;

import com.showroom.model.enums.CustomerType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A customer: an individual (lastName + firstName) or a company (companyName + contact person). */
@Entity
@Table(name = "customer")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "last_name", length = 60)
    private String lastName;

    @Column(name = "first_name", length = 60)
    private String firstName;

    @Column(name = "company_name", length = 100)
    private String companyName;

    @Column(length = 200)
    private String address;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(length = 100)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "customer_type", nullable = false, length = 15)
    private CustomerType type;

    protected Customer() {
    }

    /** Creates an individual customer. */
    public static Customer individual(String lastName, String firstName, String address, String phone, String email) {
        Customer c = new Customer();
        c.type = CustomerType.INDIVIDUAL;
        c.lastName = lastName;
        c.firstName = firstName;
        c.address = address;
        c.phone = phone;
        c.email = email;
        return c;
    }

    /** Creates a company customer (contact person is optional). */
    public static Customer company(String companyName, String contactLastName, String contactFirstName,
                                   String address, String phone, String email) {
        Customer c = new Customer();
        c.type = CustomerType.COMPANY;
        c.companyName = companyName;
        c.lastName = contactLastName;
        c.firstName = contactFirstName;
        c.address = address;
        c.phone = phone;
        c.email = email;
        return c;
    }

    public boolean isCompany() {
        return type == CustomerType.COMPANY;
    }

    public String getFullName() {
        if (isCompany()) {
            return companyName;
        }
        return (lastName + " " + firstName).trim();
    }

    public String displayInfo() {
        return String.format("#%s %s (%s) - %s - %s - %s", customerId, getFullName(), type, phone,
                email == null ? "-" : email, address == null ? "-" : address);
    }

    public Long getCustomerId() { return customerId; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public CustomerType getType() { return type; }
    public void setType(CustomerType type) { this.type = type; }

    @Override
    public String toString() {
        return displayInfo();
    }
}
