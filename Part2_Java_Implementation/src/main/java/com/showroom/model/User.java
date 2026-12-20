package com.showroom.model;

import com.showroom.model.enums.Role;
import com.showroom.util.PasswordUtil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Internal user (administrator, seller, stock manager). Table name is app_user because USER is a reserved word. */
@Entity
@Table(name = "app_user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 50)
    private String login;

    @Column(name = "password_hash", nullable = false, length = 200)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean active = true;

    protected User() {
    }

    public User(String name, String login, String rawPassword, Role role) {
        this.name = name;
        this.login = login;
        this.role = role;
        setPassword(rawPassword);
    }

    /** The password is never stored in clear text (PBKDF2 hash + salt). */
    public void setPassword(String rawPassword) {
        this.passwordHash = PasswordUtil.hash(rawPassword);
    }

    public boolean authenticate(String rawPassword) {
        return active && PasswordUtil.verify(rawPassword, passwordHash);
    }

    public void deactivate() {
        this.active = false;
    }

    public Long getUserId() { return userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLogin() { return login; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public boolean isActive() { return active; }

    @Override
    public String toString() {
        return String.format("#%s %s (%s) - %s - %s", userId, name, login, role, active ? "active" : "inactive");
    }
}
