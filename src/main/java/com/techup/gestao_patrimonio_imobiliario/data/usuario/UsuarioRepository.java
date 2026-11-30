package com.techup.gestao_patrimonio_imobiliario.data.usuario;

import java.util.Optional;
import java.util.UUID;

import com.techup.gestao_patrimonio_imobiliario.core.enums.ProvedorAutenticacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface UsuarioRepository extends JpaRepository<UsuarioEntity, UUID> {

    Optional<UsuarioEntity> findByEmail(String email);

    Optional<UsuarioEntity> findByEmailIgnoreCase(String email);

    Optional<UsuarioEntity> findByProvedorAutenticacaoAndIdUsuarioProvedor(
            ProvedorAutenticacao provedorAutenticacao, String idUsuarioProvedor);

    boolean existsByEmail(String email);

    boolean existsByTelefone(String telefone);

    /** Bloqueia a linha do usuario ate o fim da transacao (serializa operacoes concorrentes do mesmo usuario). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UsuarioEntity u where u.id = :id")
    Optional<UsuarioEntity> findComBloqueioById(@Param("id") UUID id);
}
