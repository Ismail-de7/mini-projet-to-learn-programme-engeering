package com.showroom.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;
import java.util.function.Function;

/**
 * Central access point to JPA. Every business operation runs in ONE transaction:
 * either everything is saved, or nothing (rollback on any exception).
 */
public final class JpaUtil {
    private static EntityManagerFactory factory;

    private JpaUtil() {
    }

    public static synchronized EntityManagerFactory getFactory() {
        if (factory == null) {
            String unit = System.getProperty("showroom.pu", "showroomPU");
            factory = Persistence.createEntityManagerFactory(unit);
        }
        return factory;
    }

    public static EntityManager createEntityManager() {
        return getFactory().createEntityManager();
    }

    /** Executes work inside a transaction; commits on success, rolls back on any RuntimeException. */
    public static <T> T inTransaction(Function<EntityManager, T> work) {
        EntityManager em = createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            T result = work.apply(em);
            tx.commit();
            return result;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /** Executes a read-only query with a short-lived EntityManager. */
    public static <T> T read(Function<EntityManager, T> work) {
        EntityManager em = createEntityManager();
        try {
            return work.apply(em);
        } finally {
            em.close();
        }
    }

    public static synchronized void close() {
        if (factory != null && factory.isOpen()) {
            factory.close();
        }
        factory = null;
    }
}
