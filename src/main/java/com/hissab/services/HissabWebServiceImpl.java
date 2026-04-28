package com.hissab.services;

import com.hissab.ejb.CalculEJBLocal;
import com.hissab.ejb.TraceEJBLocal;
import com.hissab.entities.CalculTrace;

import javax.ejb.EJB;
import javax.ejb.Stateless;
import javax.jws.WebService;
import javax.jws.WebMethod;
import javax.jws.WebParam;
import javax.naming.InitialContext;
import javax.naming.NamingException;

import java.util.Base64;
import java.util.List;
import java.util.logging.Logger;

@Stateless
@WebService(
    endpointInterface = "com.hissab.services.HissabWebService",
    serviceName = "HissabService",
    portName = "HissabPort",
    targetNamespace = "http://services.hissab.com/"
)
public class HissabWebServiceImpl implements HissabWebService {

    private static final Logger LOGGER = Logger.getLogger(HissabWebServiceImpl.class.getName());

    @EJB
    private CalculEJBLocal calculEJB;

    @EJB
    private TraceEJBLocal traceEJB;

    // Manual JNDI lookup as fallback
    private CalculEJBLocal getCalculEJB() {
        if (calculEJB != null) {
            return calculEJB;
        }
        try {
            InitialContext ctx = new InitialContext();
            String[] jndiNames = {
                "java:global/HissabProject/CalculEJB!com.hissab.ejb.CalculEJBLocal",
                "java:app/CalculEJB!com.hissab.ejb.CalculEJBLocal",
                "java:module/CalculEJB!com.hissab.ejb.CalculEJBLocal",
                "java:global/CalculEJB!com.hissab.ejb.CalculEJBLocal",
                "java:comp/env/CalculEJB"
            };
            for (String jndiName : jndiNames) {
                try {
                    LOGGER.info("Trying JNDI lookup: " + jndiName);
                    CalculEJBLocal ejb = (CalculEJBLocal) ctx.lookup(jndiName);
                    LOGGER.info("Found CalculEJB at " + jndiName);
                    return ejb;
                } catch (NamingException e) {
                    LOGGER.fine("Not found at: " + jndiName);
                }
            }
        } catch (Exception e) {
            LOGGER.severe("JNDI lookup failed: " + e.getMessage());
        }
        return null;
    }

    private TraceEJBLocal getTraceEJB() {
        if (traceEJB != null) {
            return traceEJB;
        }
        LOGGER.warning("TraceEJB injection failed, attempting manual JNDI lookup...");
        try {
            InitialContext ctx = new InitialContext();
            String[] jndiNames = {
                "java:global/HissabProject/TraceEJB!com.hissab.ejb.TraceEJBLocal",
                "java:app/TraceEJB!com.hissab.ejb.TraceEJBLocal",
                "java:module/TraceEJB!com.hissab.ejb.TraceEJBLocal",
                "java:global/TraceEJB!com.hissab.ejb.TraceEJBLocal",
                "java:comp/env/TraceEJB"
            };
            for (String jndiName : jndiNames) {
                try {
                    LOGGER.info("Trying JNDI lookup: " + jndiName);
                    TraceEJBLocal ejb = (TraceEJBLocal) ctx.lookup(jndiName);
                    LOGGER.info("Found TraceEJB at " + jndiName);
                    return ejb;
                } catch (NamingException e) {
                    LOGGER.fine("Not found at: " + jndiName);
                }
            }
        } catch (Exception e) {
            LOGGER.severe("TraceEJB JNDI lookup failed: " + e.getMessage());
        }
        return null;
    }

    @Override
    @WebMethod(operationName = "calculerExpression")
    public String calculerExpression(@WebParam(name = "expression") String expression) {
        LOGGER.info("SOAP calculerExpression called with: '" + expression + "'");
        try {
            CalculEJBLocal calcEJB = getCalculEJB();
            if (calcEJB == null) {
                LOGGER.severe("CalculEJB instance not available");
                return "ERROR: CalculEJB not available";
            }
            if (expression == null || expression.trim().isEmpty()) {
                LOGGER.warning("Expression parameter is null or empty");
                return "ERROR: Expression is empty";
            }
            String trimmedExpression = expression.trim();

            long startTime = System.currentTimeMillis();
            double result = calcEJB.calculerExpression(trimmedExpression);
            long duration = System.currentTimeMillis() - startTime;

            LOGGER.info("Calculation result: " + result + " (" + duration + "ms)");

            try {
                TraceEJBLocal traceEJBInstance = getTraceEJB();
                if (traceEJBInstance != null) {
                    traceEJBInstance.enregistrerTrace(trimmedExpression, result, "STRING", duration);
                } else {
                    LOGGER.warning("TraceEJB not available, skipping trace");
                }
            } catch (Exception traceError) {
                LOGGER.warning("Failed to save trace: " + traceError.getMessage());
            }

            return String.valueOf(result);

        } catch (Exception e) {
            LOGGER.severe("Error in calculerExpression: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return "ERROR: " + e.getMessage();
        }
    }

    @Override
    @WebMethod(operationName = "calculerExpressionImage")
    public String calculerExpressionImage(@WebParam(name = "imageBase64") String imageBase64) {
        LOGGER.info("SOAP calculerExpressionImage called");
        try {
            CalculEJBLocal calcEJB = getCalculEJB();
            if (calcEJB == null) {
                return "ERROR: CalculEJB not available";
            }
            if (imageBase64 == null || imageBase64.trim().isEmpty()) {
                return "ERROR: Image data is empty";
            }

            byte[] imageData = Base64.getDecoder().decode(imageBase64.trim());
            long startTime = System.currentTimeMillis();

            String extractedExpression = calcEJB.extractExpressionFromImage(imageData);
            double result = calcEJB.calculerExpression(extractedExpression);
            long duration = System.currentTimeMillis() - startTime;

            try {
                TraceEJBLocal traceEJBInstance = getTraceEJB();
                if (traceEJBInstance != null) {
                    traceEJBInstance.enregistrerTrace(extractedExpression, result, "IMAGE", duration);
                }
            } catch (Exception traceError) {
                LOGGER.warning("Failed to save trace: " + traceError.getMessage());
            }

            return String.format("Expression: %s | Result: %s", extractedExpression, result);

        } catch (Exception e) {
            LOGGER.severe("Error in calculerExpressionImage: " + e.getMessage());
            return "ERROR: " + e.getMessage();
        }
    }

    @Override
    @WebMethod(operationName = "obtenirHistorique")
    public String obtenirHistorique(@WebParam(name = "limit") int limit) {
        LOGGER.info("SOAP obtenirHistorique called with limit=" + limit);
        try {
            TraceEJBLocal traceEJBInstance = getTraceEJB();
            if (traceEJBInstance == null) {
                LOGGER.severe("TraceEJB not available");
                return "ERROR: TraceEJB not available - database connection may be missing";
            }

            List<CalculTrace> traces = traceEJBInstance.obtenirHistorique(limit);
            if (traces.isEmpty()) {
                return "No history available";
            }

            StringBuilder result = new StringBuilder();
            for (CalculTrace trace : traces) {
                if (trace != null) {
                    result.append(String.format("%s = %s (%s) - %s\n",
                        trace.getExpression() != null ? trace.getExpression() : "null",
                        trace.getResultat() != null ? trace.getResultat() : "null",
                        trace.getTypeInput() != null ? trace.getTypeInput() : "null",
                        trace.getDateCalcul() != null ? trace.getDateCalcul().toString() : "null"
                    ));
                }
            }
            return result.toString();

        } catch (Exception e) {
            LOGGER.severe("Error in obtenirHistorique: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return "ERROR: " + e.getMessage();
        }
    }

    @Override
    @WebMethod(operationName = "validerExpression")
    public String validerExpression(@WebParam(name = "expression") String expression) {
        LOGGER.info("SOAP validerExpression called with: '" + expression + "'");
        try {
            CalculEJBLocal calcEJB = getCalculEJB();
            if (calcEJB == null || expression == null) {
                return "false";
            }
            boolean isValid = calcEJB.validerExpression(expression.trim());
            LOGGER.info("Validation result for '" + expression + "': " + isValid);
            return String.valueOf(isValid);
        } catch (Exception e) {
            LOGGER.severe("Error in validerExpression: " + e.getMessage());
            return "false";
        }
    }
}
