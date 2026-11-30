package com.techup.gestao_patrimonio_imobiliario.core.assinatura.webhook;

/**
 * O evento ainda nao pode ser aplicado (ex.: chegou antes do evento que cria o
 * registro local). Fica pendente e e reprocessado pelo agendamento.
 */
public class EventoPendenteException extends RuntimeException {

    public EventoPendenteException(String message) {
        super(message);
    }
}
