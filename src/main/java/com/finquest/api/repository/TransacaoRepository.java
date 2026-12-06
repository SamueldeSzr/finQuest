package com.finquest.api.repository;

import com.finquest.api.model.Jogador;
import com.finquest.api.model.Transacao;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TransacaoRepository extends MongoRepository<Transacao,Long> {
    List<Transacao> findByJogador(Jogador jogador);


}
