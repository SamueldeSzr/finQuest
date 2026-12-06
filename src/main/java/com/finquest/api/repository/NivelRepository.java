package com.finquest.api.repository;

import com.finquest.api.model.Nivel;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NivelRepository extends MongoRepository<Nivel, Long> {
    // vazio
}