package com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook;

import java.util.UUID;

/** Evento interno publicado apos persistir um webhook novo; dispara o processamento assincrono. */
public record EventoPagamentoRegistrado(UUID idEvento) {
}
