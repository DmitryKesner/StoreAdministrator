
package com.pfas.service;

import com.pfas.HibernateConfig;
import com.pfas.Product;
import com.pfas.Seller;
import com.pfas.Store;

import org.hibernate.Session;

public class DashboardService {

    public long getProductsCount() {
        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            return session.createQuery(
                    "select count(p) from Product p",
                    Long.class
            ).getSingleResult();
        }
    }

    public long getSellersCount() {
        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            return session.createQuery(
                    "select count(s) from Seller s",
                    Long.class
            ).getSingleResult();
        }
    }

    public long getStoresCount() {
        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            return session.createQuery(
                    "select count(s) from Store s",
                    Long.class
            ).getSingleResult();
        }
    }
}
