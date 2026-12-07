package com.finquest.api.service;

import com.finquest.api.model.Carteira;
import com.finquest.api.model.Jogador;
import com.finquest.api.repository.CarteiraRepository;
import com.finquest.api.repository.JogadorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Leaderboard do FinQuest (combinado em 06/12): ranking por PATRIMÔNIO TOTAL,
 * ou seja, moedas na carteira + valor atual do que está investido no simulador.
 * Assim quem investe bem sobe, e quem investe não é punido por ter tirado moeda da carteira.
 *
 * Desempate: maior nível, depois quem se cadastrou primeiro (menor id).
 */
@Service
public class RankingService {

    @Autowired
    private JogadorRepository jogadorRepository;

    @Autowired
    private CarteiraRepository carteiraRepository;

    @Autowired
    private SimuladorService simuladorService;

    private double moedas(Jogador j) {
        // Lê sem criar carteira: olhar o ranking não deve gravar nada
        return carteiraRepository.findByJogador(j).map(Carteira::getCreditosTotais).orElse(0.0);
    }

    /** Valor atual das aplicações do jogador no simulador (cotas × preço de hoje). */
    private double investido(Jogador j) {
        return simuladorService.valorInvestido(j.getId());
    }

    private List<Map<String, Object>> rankingCompleto() {
        List<Map<String, Object>> linhas = new ArrayList<>();
        for (Jogador j : jogadorRepository.findAll()) {
            double moedas = moedas(j);
            double investido = investido(j);
            Map<String, Object> l = new LinkedHashMap<>();
            l.put("jogadorId", j.getId());
            l.put("nomePlayer", j.getNomePlayer()); // só nome e nível: e-mail e senha nunca saem aqui
            l.put("nivelAtual", j.getNivelAtual());
            l.put("avatar", j.getAvatar());
            l.put("moedas", moedas);
            l.put("investido", investido);
            l.put("patrimonio", moedas + investido);
            linhas.add(l);
        }
        linhas.sort(Comparator
                .comparing((Map<String, Object> l) -> (Double) l.get("patrimonio")).reversed()
                .thenComparing(l -> (Integer) l.get("nivelAtual"), Comparator.reverseOrder())
                .thenComparing(l -> (Long) l.get("jogadorId")));
        for (int i = 0; i < linhas.size(); i++) linhas.get(i).put("posicao", i + 1);
        return linhas;
    }

    /** Os N primeiros. */
    public List<Map<String, Object>> top(int limite) {
        List<Map<String, Object>> todos = rankingCompleto();
        return todos.subList(0, Math.min(Math.max(limite, 1), todos.size()));
    }

    /** A linha do próprio jogador (posição dele mesmo fora do top) e o total de jogadores. */
    public Map<String, Object> doJogador(Long jogadorId) {
        List<Map<String, Object>> todos = rankingCompleto();
        Map<String, Object> linha = todos.stream()
                .filter(l -> jogadorId.equals(l.get("jogadorId")))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Jogador não encontrado"));
        Map<String, Object> r = new LinkedHashMap<>(linha);
        r.put("totalJogadores", todos.size());
        return r;
    }
}
