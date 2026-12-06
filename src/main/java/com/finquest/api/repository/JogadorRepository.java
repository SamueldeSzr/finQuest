package com.finquest.api.repository;

import com.finquest.api.model.Jogador;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JogadorRepository extends MongoRepository<Jogador,Long> {
    Optional<Jogador> findByEmail(String email);
}
