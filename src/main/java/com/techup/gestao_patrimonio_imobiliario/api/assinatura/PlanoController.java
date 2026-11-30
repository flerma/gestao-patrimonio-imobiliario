package com.techup.gestao_patrimonio_imobiliario.api.assinatura;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.techup.gestao_patrimonio_imobiliario.core.assinatura.AssinaturaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/planos")
@Tag(name = "Planos", description = "Planos de assinatura disponiveis (publico, para a pagina de precos)")
public class PlanoController {

    private final AssinaturaService assinaturaService;

    public PlanoController(AssinaturaService assinaturaService) {
        this.assinaturaService = assinaturaService;
    }

    @GetMapping
    @Operation(summary = "Listar planos", description = "Planos ativos, do menor para o maior valor. Nao exige login.")
    public List<PlanoResponse> listar() {
        return assinaturaService.listarPlanos().stream().map(PlanoResponse::from).toList();
    }
}
