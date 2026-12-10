package com.finquest.api.repository;

import com.finquest.api.model.Carteira;
import com.finquest.api.model.Jogador;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CarteiraRepository extends JpaRepository<Carteira,Long> {
    Optional<Carteira> findByJogador(Jogador jogador);

    /** [jogadorId, creditosTotais] de todas as carteiras, sem carregar os jogadores (usado pelo ranking). */
    @Query("select c.jogador.id, c.creditosTotais from Carteira c where c.jogador is not null")
    List<Object[]> saldosPorJogador();

}
