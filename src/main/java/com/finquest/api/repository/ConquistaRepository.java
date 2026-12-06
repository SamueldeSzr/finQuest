package com.finquest.api.repository;

import com.finquest.api.model.Conquista;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ConquistaRepository extends MongoRepository<Conquista, Long> {
    List<Conquista> findByJogadorId(Long jogadorId);
    boolean existsByJogadorIdAndCodigo(Long jogadorId, String codigo);
}
