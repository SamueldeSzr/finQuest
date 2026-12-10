package com.finquest.api.repository;

import com.finquest.api.model.RespostaQuiz;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RespostaQuizRepository extends JpaRepository<RespostaQuiz, Long> {
    Optional<RespostaQuiz> findByJogadorIdAndQuestaoId(Long jogadorId, Long questaoId);
    List<RespostaQuiz> findByJogadorIdAndLicaoId(Long jogadorId, Long licaoId);
}
