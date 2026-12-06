package com.finquest.api.repository;

import com.finquest.api.model.ProgressoMissao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProgressoMissaoRepository extends JpaRepository<ProgressoMissao, Long> {
    Optional<ProgressoMissao> findByJogadorIdAndMissaoIdAndChavePeriodo(Long jogadorId, Long missaoId, String chavePeriodo);
}
