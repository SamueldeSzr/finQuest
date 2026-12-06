package com.finquest.api.repository;

import com.finquest.api.model.OperacaoInvestimento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OperacaoInvestimentoRepository extends JpaRepository<OperacaoInvestimento, Long> {
    List<OperacaoInvestimento> findByJogadorIdOrderByDataAsc(Long jogadorId);
}
