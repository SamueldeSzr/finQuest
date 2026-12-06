package com.finquest.api.service;

import com.finquest.api.model.Jogador;
import com.finquest.api.repository.JogadorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/**
 * Regras da ofensiva do FinQuest (combinadas em 06/12):
 * - o dia conta quando o jogador conclui pelo menos 1 lição;
 * - um dia inteiro sem lição zera a ofensiva;
 * - cada dia novo de ofensiva dá moedas, e a cada 7 dias seguidos vem um bônus.
 *
 * Igual às vidas, não há tarefa agendada: a quebra da ofensiva é percebida na próxima leitura.
 */
@Service
public class OfensivaService {

    public static final double MOEDAS_POR_DIA = 5.0;
    public static final double BONUS_7_DIAS = 50.0;
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Autowired
    private JogadorRepository jogadorRepository;

    @Autowired
    private CarteiraService carteiraService;

    @Autowired
    private TransacaoService transacaoService;

    @Autowired
    private TrofeuService trofeuService;

    private LocalDate hoje() {
        return LocalDate.now(FUSO);
    }

    /** Se o último dia de ofensiva foi antes de ontem, ela quebrou: volta a zero. */
    public Jogador verificarQuebra(Jogador jogador) {
        LocalDate ultimo = jogador.getUltimoDiaOfensiva();
        if (jogador.getOfensivaAtual() > 0 && ultimo != null && ultimo.isBefore(hoje().minusDays(1))) {
            jogador.setOfensivaAtual(0);
            return jogadorRepository.save(jogador);
        }
        return jogador;
    }

    /** Chamado quando o jogador conclui uma lição. Conta o dia só na primeira lição de cada dia. */
    public Jogador registrarAtividade(Long jogadorId) {
        Jogador jogador = jogadorRepository.findById(jogadorId)
                .orElseThrow(() -> new IllegalArgumentException("Jogador não encontrado"));
        LocalDate hoje = hoje();
        LocalDate ultimo = jogador.getUltimoDiaOfensiva();

        if (hoje.equals(ultimo)) return jogador; // hoje já contou

        if (ultimo != null && ultimo.equals(hoje.minusDays(1))) {
            jogador.setOfensivaAtual(jogador.getOfensivaAtual() + 1); // emendou com ontem
        } else {
            jogador.setOfensivaAtual(1); // primeira vez ou quebrou: recomeça
        }
        jogador.setUltimoDiaOfensiva(hoje);
        jogador.setMaiorOfensiva(Math.max(jogador.getMaiorOfensiva(), jogador.getOfensivaAtual()));
        jogador = jogadorRepository.save(jogador);

        int dias = jogador.getOfensivaAtual();
        carteiraService.adicionarCredito(jogador, MOEDAS_POR_DIA);
        transacaoService.registrar(jogador, MOEDAS_POR_DIA, "GANHO", "Ofensiva: dia " + dias);
        if (dias % 7 == 0) {
            carteiraService.adicionarCredito(jogador, BONUS_7_DIAS);
            transacaoService.registrar(jogador, BONUS_7_DIAS, "GANHO", "Bônus de ofensiva: " + dias + " dias seguidos");
        }
        if (dias >= 3) trofeuService.conceder(jogadorId, "serie_3");
        if (dias >= 7) trofeuService.conceder(jogadorId, "serie_7");
        return jogador;
    }

    public Map<String, Object> estado(Long jogadorId) {
        Jogador jogador = jogadorRepository.findById(jogadorId)
                .orElseThrow(() -> new IllegalArgumentException("Jogador não encontrado"));
        jogador = verificarQuebra(jogador);
        Map<String, Object> estado = new HashMap<>();
        estado.put("ofensivaAtual", jogador.getOfensivaAtual());
        estado.put("maiorOfensiva", jogador.getMaiorOfensiva());
        estado.put("feitaHoje", hoje().equals(jogador.getUltimoDiaOfensiva()));
        estado.put("diasParaBonus", 7 - (jogador.getOfensivaAtual() % 7));
        return estado;
    }
}
