package com.finquest.api.repository;

import com.finquest.api.model.Posicao;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PosicaoRepository extends MongoRepository<Posicao, Long> {
    List<Posicao> findByJogadorId(Long jogadorId);
    Optional<Posicao> findByJogadorIdAndCodigo(Long jogadorId, String codigo);
}
