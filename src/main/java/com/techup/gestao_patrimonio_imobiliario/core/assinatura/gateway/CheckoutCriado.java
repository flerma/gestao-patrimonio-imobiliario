package com.techup.gestao_patrimonio_imobiliario.core.assinatura.gateway;

/** Resultado da criacao do checkout: id no provedor e URL para onde o navegador sera redirecionado. */
public record CheckoutCriado(String idExterno, String url) {
}
