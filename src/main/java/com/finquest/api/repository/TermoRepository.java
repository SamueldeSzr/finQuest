package com.finquest.api.repository;

import com.finquest.api.model.Termo;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TermoRepository extends MongoRepository<Termo, Long> {
    List<Termo> findByLicaoIdOrderByOrdem(Long licaoId);
}
