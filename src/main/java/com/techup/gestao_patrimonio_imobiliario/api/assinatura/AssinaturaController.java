package com.techup.gestao_patrimonio_imobiliario.api.assinatura;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.AssinaturaService;
import com.techup.gestao_patrimonio_imobiliario.core.assinatura.ContratacaoAssinaturaService;
import com.techup.gestao_patrimonio_imobiliario.core.auth.AutenticacaoAtual;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.AssinaturaEntity;
import com.techup.gestao_patrimonio_imobiliario.data.assinatura.PlanoAssinaturaEntity;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Assinatura do usuario autenticado. A contratacao e oferecida apenas no site;
 * o aplicativo usa consulta, historico, limites e cancelamento.
 */
@RestController
@RequestMapping("/api/assinaturas")
@Tag(name = "Assinaturas", description = "Contratacao, consulta e cancelamento da assinatura")
public class AssinaturaController {

    private final AssinaturaService assinaturaService;
    private final ContratacaoAssinaturaService contratacaoService;

    public AssinaturaController(AssinaturaService assinaturaService, ContratacaoAssinaturaService contratacaoService) {
        this.assinaturaService = assinaturaService;
        this.contratacaoService = contratacaoService;
    }

    @GetMapping("/minha")
    @Operation(summary = "Consultar assinatura atual")
    public AssinaturaResponse minha() {
        return AssinaturaResponse.from(assinaturaService.situacaoAtual(AutenticacaoAtual.usuarioId()));
    }

    @PostMapping("/contratar")
    @Operation(summary = "Iniciar contratacao do plano Profissional",
            description = "Cria o checkout no provedor e devolve a URL para redirecionar o navegador. "
                    + "O plano so e liberado apos a confirmacao do pagamento (webhook).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Checkout criado (ou reaproveitado, se ainda valido)"),
            @ApiResponse(responseCode = "409", description = "Usuario ja possui assinatura ou contratacao em andamento"),
            @ApiResponse(responseCode = "502", description = "Provedor recusou a operacao"),
            @ApiResponse(responseCode = "503", description = "Pagamentos nao configurados neste ambiente"),
            @ApiResponse(responseCode = "504", description = "Resultado incerto; tentar novamente em alguns minutos")
    })
    public ContratacaoResponse contratar() {
        return ContratacaoResponse.from(
                contratacaoService.contratar(AutenticacaoAtual.usuarioId(), PlanoAssinaturaEntity.CODIGO_PROFISSIONAL));
    }

    @PostMapping("/cancelar")
    @Operation(summary = "Cancelar renovacao",
            description = "Interrompe as cobrancas futuras. O acesso continua ate o fim do periodo pago; nenhum dado e excluido.")
    public AssinaturaResponse cancelar() {
        UUID usuarioId = AutenticacaoAtual.usuarioId();
        AssinaturaEntity assinatura = assinaturaService.cancelarRenovacao(usuarioId);
        return AssinaturaResponse.from(assinatura, assinaturaService.temAcesso(assinatura));
    }

    @GetMapping("/pagamentos")
    @Operation(summary = "Historico de mensalidades")
    public List<PagamentoAssinaturaResponse> pagamentos() {
        return assinaturaService.pagamentos(AutenticacaoAtual.usuarioId()).stream()
                .map(PagamentoAssinaturaResponse::from)
                .toList();
    }

    @GetMapping("/limites")
    @Operation(summary = "Limites do plano vigente")
    public LimitesPlanoResponse limites() {
        return LimitesPlanoResponse.from(assinaturaService.limites(AutenticacaoAtual.usuarioId()));
    }
}
