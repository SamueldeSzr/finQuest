package com.finquest.api.repository;

import com.finquest.api.model.Questao;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QuestaoRepository extends MongoRepository<Questao, Long> {
    List<Questao> findByLicaoId(Long licaoId);
}
