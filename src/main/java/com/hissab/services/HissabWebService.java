package com.hissab.services;

import javax.jws.WebMethod;
import javax.jws.WebParam;
import javax.jws.WebService;
import javax.jws.soap.SOAPBinding;

@WebService(
    name = "HissabWebService",
    targetNamespace = "http://services.hissab.com/"
)
@SOAPBinding(style = SOAPBinding.Style.DOCUMENT, use = SOAPBinding.Use.LITERAL)
public interface HissabWebService {

    @WebMethod(operationName = "calculerExpression")
    String calculerExpression(
        @WebParam(name = "expression", targetNamespace = "") String expression
    );

    @WebMethod(operationName = "calculerExpressionImage")
    String calculerExpressionImage(
        @WebParam(name = "imageBase64", targetNamespace = "") String imageBase64
    );

    @WebMethod(operationName = "obtenirHistorique")
    String obtenirHistorique(
        @WebParam(name = "limit", targetNamespace = "") int limit
    );

    @WebMethod(operationName = "validerExpression")
    String validerExpression(
        @WebParam(name = "expression", targetNamespace = "") String expression
    );
}
