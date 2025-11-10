package org.example.demo1;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

public class DBUtil {
    private static SessionFactory sessionFactory;
    private DBUtil() {}

    public static SessionFactory getSessionFactory() {
        if (sessionFactory == null) {
            try {
                Configuration configuration = new Configuration().configure();
                sessionFactory = configuration.buildSessionFactory();
                System.out.println("✅ Hibernate session factory created.");
            } catch (Exception e) {
                System.err.println("❌ Unable to build SessionFactory");
                e.printStackTrace();
            }
        }
        return sessionFactory;
    }
}
