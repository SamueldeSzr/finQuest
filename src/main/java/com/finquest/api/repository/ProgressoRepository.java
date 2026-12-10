package com.finquest.api.repository;

import com.finquest.api.model.Progresso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProgressoRepository extends JpaRepository<Progresso, Long> {
    List<Progresso> findByJogadorId(Long jogadorId);
    Optional<Progresso> findByJogadorIdAndLicaoId(Long jogadorId, Long licaoId);
    boolean existsByJogadorIdAndLicaoIdAndConcluidaTrue(Long jogadorId, Long licaoId);

    /** Ids das lições que o jogador já concluiu, numa consulta só (evita uma consulta por lição). */
    @Query("select p.licaoId from Progresso p where p.jogadorId = :jogadorId and p.concluida = true")
    List<Long> licoesConcluidas(@Param("jogadorId") Long jogadorId);
}