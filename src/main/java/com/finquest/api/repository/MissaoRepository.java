package com.finquest.api.repository;

import com.finquest.api.model.Missao;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MissaoRepository extends MongoRepository<Missao, Long> {
    List<Missao> findByAtivaTrue();
    List<Missao> findByAtivaTrueAndEvento(String evento);
}
