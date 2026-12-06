package com.finquest.api.repository;

import com.finquest.api.model.ProgressoMissao;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProgressoMissaoRepository extends MongoRepository<ProgressoMissao, Long> {
    Optional<ProgressoMissao> findByJogadorIdAndMissaoIdAndChavePeriodo(Long jogadorId, Long missaoId, String chavePeriodo);
}
