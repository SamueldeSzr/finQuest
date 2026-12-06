package com.finquest.api.repository;

import com.finquest.api.model.Ativo;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AtivoRepository extends MongoRepository<Ativo, Long> {
    Optional<Ativo> findByCodigo(String codigo);
    List<Ativo> findByTipo(String tipo);
}
