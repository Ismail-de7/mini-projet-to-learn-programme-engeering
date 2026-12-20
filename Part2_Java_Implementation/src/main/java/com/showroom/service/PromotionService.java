package com.showroom.service;

import com.showroom.exception.BusinessException;
import com.showroom.model.Promotion;
import com.showroom.util.JpaUtil;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Promotions defined by the administration. */
public class PromotionService {

    public Promotion create(String code, String name, BigDecimal rate, LocalDate start, LocalDate end) {
        if (code == null || code.isBlank() || name == null || name.isBlank()) {
            throw new BusinessException("Promotion code and name are required.");
        }
        if (rate == null || rate.signum() <= 0 || rate.compareTo(new BigDecimal("50")) > 0) {
            throw new BusinessException("A promotion rate must be between 0 (excluded) and 50 %.");
        }
        if (start == null || end == null || end.isBefore(start)) {
            throw new BusinessException("Invalid promotion period.");
        }
        return JpaUtil.inTransaction(em -> {
            Long existing = em.createQuery("SELECT COUNT(p) FROM Promotion p WHERE p.code = :c", Long.class)
                    .setParameter("c", code.trim()).getSingleResult();
            if (existing > 0) {
                throw new BusinessException("The promotion code '" + code + "' already exists.");
            }
            Promotion p = new Promotion(code.trim(), name.trim(), rate, start, end);
            em.persist(p);
            return p;
        });
    }

    public List<Promotion> findAll() {
        return JpaUtil.read(em -> em.createQuery("SELECT p FROM Promotion p ORDER BY p.promotionId",
                Promotion.class).getResultList());
    }
}
