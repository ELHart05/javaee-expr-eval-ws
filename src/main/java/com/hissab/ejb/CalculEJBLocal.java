package com.hissab.ejb;

import javax.ejb.Local;

@Local
public interface CalculEJBLocal {
    double calculerExpression(String expression) throws Exception;
    double calculerExpressionImage(byte[] imageData) throws Exception;
    String extractExpressionFromImage(byte[] imageData) throws Exception;
    boolean validerExpression(String expression);
}