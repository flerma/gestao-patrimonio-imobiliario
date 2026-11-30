package com.techup.gestao_patrimonio_imobiliario.core.assinatura;

/** Operacao incompativel com a situacao atual da assinatura (HTTP 409). */
public class AssinaturaConflitoException extends RuntimeException {

    public AssinaturaConflitoException(String message) {
        super(message);
    }
}
