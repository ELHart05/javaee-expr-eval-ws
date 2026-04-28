package com.hissab.ejb;

import javax.ejb.Local;

import com.hissab.entities.CalculTrace;
import java.util.List;

@Local
public interface TraceEJBLocal {
    void enregistrerTrace(String expression, Double resultat, String typeInput, Long dureeMs);
    List<CalculTrace> obtenirHistorique();
    List<CalculTrace> obtenirHistorique(int limit);
    void supprimerTrace(Long id);
    CalculTrace obtenirTrace(Long id);
}