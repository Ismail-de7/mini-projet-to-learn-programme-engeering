package com.showroom.service;

import com.showroom.exception.BusinessException;
import com.showroom.model.User;
import com.showroom.model.enums.Role;
import com.showroom.util.JpaUtil;
import java.util.List;

/** Internal user management (use case "Manage users") and authentication. */
public class UserService {

    public User createUser(String name, String login, String rawPassword, Role role) {
        if (name == null || name.isBlank() || login == null || login.isBlank() || role == null) {
            throw new BusinessException("Name, login and role are required.");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new BusinessException("The password must contain at least 6 characters.");
        }
        return JpaUtil.inTransaction(em -> {
            Long existing = em.createQuery("SELECT COUNT(u) FROM User u WHERE u.login = :l", Long.class)
                    .setParameter("l", login.trim()).getSingleResult();
            if (existing > 0) {
                throw new BusinessException("The login '" + login + "' is already used.");
            }
            User user = new User(name.trim(), login.trim(), rawPassword, role);
            em.persist(user);
            return user;
        });
    }

    public User authenticate(String login, String rawPassword) {
        User user = JpaUtil.read(em -> em.createQuery("SELECT u FROM User u WHERE u.login = :l", User.class)
                .setParameter("l", login).getResultStream().findFirst().orElse(null));
        if (user == null || !user.authenticate(rawPassword)) {
            throw new BusinessException("Invalid login or password, or inactive account.");
        }
        return user;
    }

    public User changeRole(Long userId, Role role) {
        return JpaUtil.inTransaction(em -> {
            User u = find(em, userId);
            u.setRole(role);
            return u;
        });
    }

    public User deactivate(Long userId) {
        return JpaUtil.inTransaction(em -> {
            User u = find(em, userId);
            u.deactivate();
            return u;
        });
    }

    public List<User> findAll() {
        return JpaUtil.read(em -> em.createQuery("SELECT u FROM User u ORDER BY u.userId", User.class)
                .getResultList());
    }

    private User find(jakarta.persistence.EntityManager em, Long id) {
        User u = em.find(User.class, id);
        if (u == null) {
            throw new BusinessException("User #" + id + " does not exist.");
        }
        return u;
    }
}
