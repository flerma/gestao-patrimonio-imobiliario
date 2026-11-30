package com.techup.gestao_patrimonio_imobiliario.data.assinatura;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanoAssinaturaRepository extends JpaRepository<PlanoAssinaturaEntity, UUID> {

    List<PlanoAssinaturaEntity> findAllByAtivoTrueOrderByValorMensalAsc();

    Optional<PlanoAssinaturaEntity> findByCodigoAndAtivoTrue(String codigo);
}
