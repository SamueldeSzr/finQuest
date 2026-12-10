package com.finquest.api.service;

import com.finquest.api.model.Ativo;
import com.finquest.api.model.Jogador;
import com.finquest.api.model.Posicao;
import com.finquest.api.repository.AtivoRepository;
import com.finquest.api.repository.CarteiraRepository;
import com.finquest.api.repository.JogadorRepository;
import com.finquest.api.repository.PosicaoRepository;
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
    private PosicaoRepository posicaoRepository;

    @Autowired
    private AtivoRepository ativoRepository;

    /**
     * Lê jogadores, carteiras, posições e preços de uma vez (4 consultas) e monta o ranking em memória.
     * Antes eram 2+ consultas por jogador, e o ranking ficava mais lento a cada cadastro.
     * Lê sem criar carteira: olhar o ranking não deve gravar nada.
     */
    private List<Map<String, Object>> rankingCompleto() {
        Map<Long, Double> moedasPorJogador = new HashMap<>();
        for (Object[] linha : carteiraRepository.saldosPorJogador()) {
            moedasPorJogador.put((Long) linha[0], ((Number) linha[1]).doubleValue());
        }
        Map<String, Double> precos = new HashMap<>();
        for (Ativo a : ativoRepository.findAll()) {
            if (a.getPrecoAtual() != null) precos.put(a.getCodigo(), a.getPrecoAtual());
        }
        // Valor atual das aplicações de cada jogador no simulador (cotas × preço de hoje)
        Map<Long, Double> investidoPorJogador = new HashMap<>();
        for (Posicao p : posicaoRepository.findAll()) {
            Double preco = precos.get(p.getCodigo());
            if (preco != null && p.getJogadorId() != null) {
                investidoPorJogador.merge(p.getJogadorId(), p.getCotas() * preco, Double::sum);
            }
        }

        List<Map<String, Object>> linhas = new ArrayList<>();
        for (Jogador j : jogadorRepository.findAll()) {
            double moedas = moedasPorJogador.getOrDefault(j.getId(), 0.0);
            double investido = investidoPorJogador.getOrDefault(j.getId(), 0.0);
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
