package com.hissab.ejb;


import javax.ejb.Stateless;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.TypedQuery;

import com.hissab.entities.CalculTrace;

import java.util.List;
import java.util.ArrayList;
import java.util.logging.Logger;

@Stateless
public class TraceEJB implements TraceEJBLocal {

    private static final Logger LOGGER = Logger.getLogger(TraceEJB.class.getName());

    @PersistenceContext(unitName = "HissabPU")
    private EntityManager em;

    @Override
    public void enregistrerTrace(String expression, Double resultat, String typeInput, Long dureeMs) {
        LOGGER.info("Enregistrement trace: " + expression + " = " + resultat + " (" + typeInput + ")");
        try {
            if (em == null) {
                LOGGER.severe("EntityManager est null");
                return;
            }
            CalculTrace trace = new CalculTrace(expression, resultat, typeInput, dureeMs);
            em.persist(trace);
            em.flush();
            LOGGER.info("Trace persisté avec ID: " + trace.getId());
        } catch (Exception e) {
            LOGGER.severe("Erreur dans enregistrerTrace: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            throw new RuntimeException("Echec de sauvegarde de la trace", e);
        }
    }

    @Override
    public List<CalculTrace> obtenirHistorique() {
        return obtenirHistorique(-1); // Default limit
    }

    @Override
    public List<CalculTrace> obtenirHistorique(int limit) {
        LOGGER.info("Récupération historique avec limite: " + limit);
        try {
            if (em == null) {
                LOGGER.severe("EntityManager est null");
                return new ArrayList<>();
            }
            String jpql = "SELECT c FROM CalculTrace c ORDER BY c.dateCalcul DESC";
            TypedQuery<CalculTrace> query = em.createQuery(jpql, CalculTrace.class);
            if (limit != -1) {
                query.setMaxResults(limit);
            }
            List<CalculTrace> traces = query.getResultList();
            LOGGER.info("Récupéré " + traces.size() + " traces");
            return traces;
        } catch (Exception e) {
            LOGGER.severe("Erreur dans obtenirHistorique: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    @Override
    public void supprimerTrace(Long id) {
        LOGGER.info("Suppression trace id: " + id);
        try {
            if (em == null) {
                LOGGER.severe("EntityManager est null");
                return;
            }
            CalculTrace trace = em.find(CalculTrace.class, id);
            if (trace != null) {
                em.remove(trace);
                em.flush();
                LOGGER.info("Trace supprimé avec succès");
            } else {
                LOGGER.warning("Trace id=" + id + " introuvable");
            }
        } catch (Exception e) {
            LOGGER.severe("Erreur dans supprimerTrace: " + e.getMessage());
            throw new RuntimeException("Echec de suppression de la trace", e);
        }
    }

    @Override
    public CalculTrace obtenirTrace(Long id) {
        LOGGER.info("Récupération trace id: " + id);
        try {
            if (em == null) {
                LOGGER.severe("EntityManager est null");
                return null;
            }
            return em.find(CalculTrace.class, id);
        } catch (Exception e) {
            LOGGER.severe("Erreur dans obtenirTrace: " + e.getMessage());
            return null;
        }
    }
}