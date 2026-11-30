package com.souzamonteiro.nfe.dao;

import com.souzamonteiro.nfe.model.Venda;
import javax.persistence.EntityManager;
import javax.persistence.TypedQuery;
import java.io.Serializable;
import java.util.List;

public class VendaDAO extends GenericDAO<Venda> implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    public VendaDAO() {
        super(Venda.class);
    }
    
    @Override
    public List<Venda> findAll() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                "SELECT v FROM Venda v WHERE v.pedidoLoja IS NULL OR v.pixConfirmadoEm IS NOT NULL OR v.mpPagoEm IS NOT NULL", Venda.class
            ).getResultList();
        } finally {
            em.close();
        }
    }

    public List<Venda> findPendentes() {
        EntityManager em = getEntityManager();
        try {
            TypedQuery<Venda> query = em.createQuery(
                "SELECT v FROM Venda v WHERE v.status = 'PENDENTE' ORDER BY v.dataVenda", 
                Venda.class
            );
            return query.getResultList();
        } finally {
            em.close();
        }
    }
    
    public List<Venda> findEmitidas() {
        EntityManager em = getEntityManager();
        try {
            TypedQuery<Venda> query = em.createQuery(
                "SELECT v FROM Venda v WHERE v.status = 'EMITIDA' ORDER BY v.dataVenda DESC", 
                Venda.class
            );
            return query.getResultList();
        } finally {
            em.close();
        }
    }  
}