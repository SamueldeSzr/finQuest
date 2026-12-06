package com.finquest.api.service;

import com.finquest.api.model.Jogador;
import com.finquest.api.repository.JogadorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Regras de vidas do FinQuest (combinadas em 06/12):
 * - máximo de 5 vidas;
 * - perde 1 vida a cada questão errada;
 * - recupera 1 vida a cada 30 minutos;
 * - pode comprar 1 vida por 50 moedas.
 *
 * A recarga é "preguiçosa": não existe um relógio rodando no servidor. Toda vez que o
 * jogador é lido, a conta é feita com base em quanto tempo passou desde ultimaRecargaVida.
 */
@Service
public class VidaService {

    public static final int VIDAS_MAX = 5;
    public static final long MINUTOS_POR_VIDA = 30;
    public static final double PRECO_VIDA = 50.0;

    @Autowired
    private JogadorRepository jogadorRepository;

    @Autowired
    private CarteiraService carteiraService;

    @Autowired
    private TransacaoService transacaoService;

    /** Soma as vidas que voltaram com o tempo e salva se algo mudou. */
    public Jogador recarregar(Jogador jogador) {
        if (jogador.getVidasJogador() >= VIDAS_MAX) return jogador;

        LocalDateTime agora = LocalDateTime.now();
        LocalDateTime ultima = jogador.getUltimaRecargaVida();

        // Jogador antigo (do PostgreSQL) sem data de recarga: começa com vidas cheias
        if (ultima == null) {
            jogador.setVidasJogador(VIDAS_MAX);
            jogador.setUltimaRecargaVida(agora);
            return jogadorRepository.save(jogador);
        }

        long ganhas = Duration.between(ultima, agora).toMinutes() / MINUTOS_POR_VIDA;
        if (ganhas <= 0) return jogador;

        int novas = (int) Math.min(VIDAS_MAX, jogador.getVidasJogador() + ganhas);
        jogador.setVidasJogador(novas);
        // Se ainda não encheu, o relógio da próxima vida continua de onde parou
        jogador.setUltimaRecargaVida(novas >= VIDAS_MAX ? agora : ultima.plusMinutes(ganhas * MINUTOS_POR_VIDA));
        return jogadorRepository.save(jogador);
    }

    public Jogador buscar(Long jogadorId) {
        Jogador jogador = jogadorRepository.findById(jogadorId)
                .orElseThrow(() -> new IllegalArgumentException("Jogador não encontrado"));
        return recarregar(jogador);
    }

    public boolean temVida(Long jogadorId) {
        return buscar(jogadorId).getVidasJogador() > 0;
    }

    /** Questão errada: tira 1 vida. */
    public Jogador perderVida(Long jogadorId) {
        Jogador jogador = buscar(jogadorId);
        if (jogador.getVidasJogador() <= 0) {
            throw new IllegalStateException("Sem vidas. Espere a recarga ou compre uma vida.");
        }
        // Estava cheio: o relógio da recarga começa agora
        if (jogador.getVidasJogador() >= VIDAS_MAX) {
            jogador.setUltimaRecargaVida(LocalDateTime.now());
        }
        jogador.setVidasJogador(jogador.getVidasJogador() - 1);
        return jogadorRepository.save(jogador);
    }

    /** Troca 50 moedas da carteira por 1 vida. */
    public Jogador comprarVida(Long jogadorId) {
        Jogador jogador = buscar(jogadorId);
        if (jogador.getVidasJogador() >= VIDAS_MAX) {
            throw new IllegalStateException("As vidas já estão cheias.");
        }
        try {
            carteiraService.debitarCredito(jogador, PRECO_VIDA);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Moedas insuficientes. Uma vida custa " + (int) PRECO_VIDA + " moedas.");
        }
        transacaoService.registrar(jogador, PRECO_VIDA, "GASTO", "Compra de 1 vida");
        jogador.setVidasJogador(jogador.getVidasJogador() + 1);
        return jogadorRepository.save(jogador);
    }

    /** O que o front precisa para desenhar os corações e o cronômetro. */
    public Map<String, Object> estado(Jogador jogador) {
        Map<String, Object> estado = new HashMap<>();
        estado.put("vidas", jogador.getVidasJogador());
        estado.put("vidasMax", VIDAS_MAX);
        estado.put("precoVida", PRECO_VIDA);
        Long segundos = null;
        if (jogador.getVidasJogador() < VIDAS_MAX && jogador.getUltimaRecargaVida() != null) {
            LocalDateTime proxima = jogador.getUltimaRecargaVida().plusMinutes(MINUTOS_POR_VIDA);
            segundos = Math.max(0, Duration.between(LocalDateTime.now(), proxima).getSeconds());
        }
        estado.put("proximaVidaEmSegundos", segundos); // null = vidas cheias
        return estado;
    }
}
