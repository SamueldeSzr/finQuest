package com.finquest.api.service;

import com.finquest.api.model.Jogador;
import com.finquest.api.model.Missao;
import com.finquest.api.model.ProgressoMissao;
import com.finquest.api.repository.MissaoRepository;
import com.finquest.api.repository.ProgressoMissaoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.util.*;

/**
 * Missões diárias e semanais (combinadas em 06/12): iguais pra todos, cadastradas pelo grupo,
 * dão moeda e XP ao serem cumpridas. Cada missão paga no máximo uma vez por período.
 *
 * Quem gera os eventos são os outros services (ex.: ProgressoService ao concluir lição).
 */
@Service
public class MissaoService {

    public static final String DIARIA = "DIARIA";
    public static final String SEMANAL = "SEMANAL";
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Autowired
    private MissaoRepository missaoRepository;

    @Autowired
    private ProgressoMissaoRepository progressoMissaoRepository;

    @Autowired
    private JogadorService jogadorService;

    @Autowired
    private CarteiraService carteiraService;

    @Autowired
    private TransacaoService transacaoService;

    /** "2026-12-06" pra diária, "2026-W49" pra semanal (semana ISO, começa na segunda). */
    public String chavePeriodo(String periodo) {
        LocalDate hoje = LocalDate.now(FUSO);
        if (SEMANAL.equals(periodo)) {
            return hoje.get(IsoFields.WEEK_BASED_YEAR) + "-W" + String.format("%02d", hoje.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
        }
        return hoje.toString();
    }

    private ProgressoMissao progressoAtual(Long jogadorId, Missao missao) {
        String chave = chavePeriodo(missao.getPeriodo());
        return progressoMissaoRepository.findByJogadorIdAndMissaoIdAndChavePeriodo(jogadorId, missao.getId(), chave)
                .orElseGet(() -> {
                    ProgressoMissao p = new ProgressoMissao();
                    p.setJogadorId(jogadorId);
                    p.setMissaoId(missao.getId());
                    p.setChavePeriodo(chave);
                    return p;
                });
    }

    /**
     * Soma "quantidade" em todas as missões ativas daquele evento.
     * Devolve os títulos das missões que foram cumpridas AGORA (pra o front mostrar um aviso).
     */
    public List<String> registrarEvento(Long jogadorId, String evento, int quantidade) {
        List<String> cumpridas = new ArrayList<>();
        if (quantidade <= 0) return cumpridas;

        for (Missao missao : missaoRepository.findByAtivaTrueAndEvento(evento)) {
            ProgressoMissao p = progressoAtual(jogadorId, missao);
            if (p.isConcluida()) continue;

            p.setProgresso(Math.min(missao.getMeta(), p.getProgresso() + quantidade));
            if (p.getProgresso() >= missao.getMeta()) {
                p.setConcluida(true);
                p.setDataConclusao(LocalDateTime.now());
                progressoMissaoRepository.save(p);
                pagar(jogadorId, missao);
                cumpridas.add(missao.getTitulo());
            } else {
                progressoMissaoRepository.save(p);
            }
        }
        return cumpridas;
    }

    private void pagar(Long jogadorId, Missao missao) {
        int xp = missao.getXpRecompensa() == null ? 0 : missao.getXpRecompensa();
        int moedas = missao.getMoedaRecompensa() == null ? 0 : missao.getMoedaRecompensa();
        if (xp > 0) jogadorService.darXp(jogadorId, xp);
        if (moedas > 0) {
            Jogador j = jogadorService.buscarPorId(jogadorId).orElseThrow();
            carteiraService.adicionarCredito(j, moedas);
            transacaoService.registrar(j, moedas, "GANHO", "Missão cumprida: " + missao.getTitulo());
        }
    }

    /** Missões ativas com o progresso do jogador no período atual. */
    public List<Map<String, Object>> missoesDoJogador(Long jogadorId) {
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Missao m : missaoRepository.findByAtivaTrue()) {
            ProgressoMissao p = progressoAtual(jogadorId, m);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", m.getId());
            item.put("titulo", m.getTitulo());
            item.put("descricao", m.getDescricao());
            item.put("periodo", m.getPeriodo());
            item.put("progresso", p.getProgresso());
            item.put("meta", m.getMeta());
            item.put("concluida", p.isConcluida());
            item.put("xpRecompensa", m.getXpRecompensa());
            item.put("moedaRecompensa", m.getMoedaRecompensa());
            lista.add(item);
        }
        lista.sort(Comparator.comparing(i -> (String) i.get("periodo"))); // DIARIA antes de SEMANAL
        return lista;
    }

    public Missao cadastrar(Missao missao) {
        if (!DIARIA.equals(missao.getPeriodo()) && !SEMANAL.equals(missao.getPeriodo())) {
            throw new IllegalArgumentException("periodo tem que ser DIARIA ou SEMANAL");
        }
        return missaoRepository.save(missao);
    }

    public List<Missao> listarTodas() {
        return missaoRepository.findAll();
    }

    public void deletar(Long id) {
        missaoRepository.deleteById(id);
    }
}
