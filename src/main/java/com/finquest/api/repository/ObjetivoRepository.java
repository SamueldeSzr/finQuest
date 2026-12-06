package com.finquest.api.repository;

import com.finquest.api.model.Objetivo;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ObjetivoRepository extends MongoRepository<Objetivo, Long> {
    List<Objetivo> findByJogadorId(Long jogadorId);
    List<Objetivo> findByJogadorIdAndConcluido(Long jogadorId, boolean concluido);
}
