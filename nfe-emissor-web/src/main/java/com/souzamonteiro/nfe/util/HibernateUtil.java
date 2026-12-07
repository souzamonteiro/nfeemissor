package com.souzamonteiro.nfe.util;

import java.util.HashMap;
import java.util.Map;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;

public class HibernateUtil {
    
    private static final String PERSISTENCE_UNIT = "nfePU";
    private static EntityManagerFactory emf;
    
    public static EntityManager getEntityManager() {
        return getEntityManagerFactory().createEntityManager();
    }

    private static synchronized EntityManagerFactory getEntityManagerFactory() {
        if (emf == null || !emf.isOpen()) {
            Map<String, String> propriedades = new HashMap<>();
            String[] variaveis = {"NFE_DB_URL", "NFE_DB_USER", "NFE_DB_PASSWORD"};
            String[] campos = {"url", "user", "password"};
            boolean exigir = "1".equals(System.getenv("NFE_REQUIRE_DB_ENV"));
            for (int i = 0; i < variaveis.length; i++) {
                String valor = System.getenv(variaveis[i]);
                if (valor != null && !valor.trim().isEmpty()) {
                    propriedades.put("javax.persistence.jdbc." + campos[i], valor);
                } else if (exigir) {
                    throw new IllegalStateException("Configure " + variaveis[i] + " no ambiente do Tomcat.");
                }
            }
            emf = Persistence.createEntityManagerFactory(PERSISTENCE_UNIT, propriedades);
        }
        return emf;
    }
    
    public static synchronized void closeEntityManagerFactory() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
    }
}