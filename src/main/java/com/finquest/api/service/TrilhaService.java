package com.finquest.api.service;

import com.finquest.api.model.Licao;
import com.finquest.api.model.Nivel;
import com.finquest.api.model.Questao;
import com.finquest.api.model.Termo;
import com.finquest.api.repository.LicaoRepository;
import com.finquest.api.repository.NivelRepository;
import com.finquest.api.repository.ProgressoRepository;
import com.finquest.api.repository.QuestaoRepository;
import com.finquest.api.repository.TermoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Liberação das trilhas (decisão de 06/12, substitui "trilha abre por XP"):
 * a trilha 1 está sempre aberta; a trilha N abre quando o jogador concluiu TODAS as lições da trilha N − 1.
 * Quem já concluiu alguma lição de uma trilha não fica trancado fora dela
 * (as trilhas foram reorganizadas em 07/12 e lições mudaram de lugar).
 *
 * "Trilha" no app = Nivel no banco (numeroNivel 1, 2, 3...). Cada Licao aponta pro Nivel pelo nivelId.
 *
 * Desempenho: tudo é lido de uma vez (trilhas, lições e lições concluídas do jogador) e calculado em memória.
 * Antes era uma consulta por lição, repetida pra cada trilha, e a tela do mapa fazia 100+ consultas.
 */
@Service
public class TrilhaService {

    @Autowired
    private NivelRepository nivelRepository;

    @Autowired
    private LicaoRepository licaoRepository;

    @Autowired
    private ProgressoRepository progressoRepository;

    @Autowired
    private TermoRepository termoRepository;

    @Autowired
    private QuestaoRepository questaoRepository;

    /** Fotografia do que é preciso pra decidir liberação: trilhas em ordem, lições por trilha e o que o jogador concluiu. */
    private record Estado(List<Nivel> trilhas, Map<Long, List<Licao>> licoesPorTrilha, Set<Long> concluidas) {

        List<Licao> licoes(Nivel t) {
            return licoesPorTrilha.getOrDefault(t.getId(), List.of());
        }

        long concluidasEm(Nivel t) {
            return licoes(t).stream().filter(l -> concluidas.contains(l.getId())).count();
        }

        boolean liberada(Nivel t) {
            if (t.getNumeroNivel() == null || t.getNumeroNivel() <= 1) return true;
            if (concluidasEm(t) > 0) return true;
            return trilhas.stream()
                    .filter(n -> Objects.equals(n.getNumeroNivel(), t.getNumeroNivel() - 1))
                    .findFirst()
                    .map(anterior -> concluidasEm(anterior) == licoes(anterior).size())
                    .orElse(true); // não existe trilha anterior cadastrada: não trava
        }
    }

    private Estado estado(Long jogadorId) {
        List<Nivel> trilhas = new ArrayList<>(nivelRepository.findAll());
        trilhas.sort(Comparator.comparing(Nivel::getNumeroNivel, Comparator.nullsLast(Integer::compare)));
        Map<Long, List<Licao>> porTrilha = licaoRepository.findAll().stream()
                .filter(l -> l.getNivelId() != null)
                .sorted(Comparator.comparing(Licao::getOrdemNoNivel, Comparator.nullsLast(Integer::compare))
                        .thenComparing(Licao::getId))
                .collect(Collectors.groupingBy(Licao::getNivelId, LinkedHashMap::new, Collectors.toList()));
        Set<Long> concluidas = new HashSet<>(progressoRepository.licoesConcluidas(jogadorId));
        return new Estado(trilhas, porTrilha, concluidas);
    }

    public boolean trilhaLiberada(Long jogadorId, Nivel trilha) {
        return estado(jogadorId).liberada(trilha);
    }

    /** A lição pode ser feita se a trilha dela está liberada. */
    public boolean licaoLiberada(Long jogadorId, Licao licao) {
        Estado e = estado(jogadorId);
        return e.trilhas().stream()
                .filter(t -> Objects.equals(t.getId(), licao.getNivelId()))
                .findFirst()
                .map(e::liberada)
                .orElse(true);
    }

    /** Todas as trilhas, em ordem, com o que a tela precisa: liberada e quantas lições já foram concluídas. */
    public List<Map<String, Object>> trilhasDoJogador(Long jogadorId) {
        Estado e = estado(jogadorId);
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Nivel t : e.trilhas()) lista.add(resumo(e, t));
        return lista;
    }

    private Map<String, Object> resumo(Estado e, Nivel t) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", t.getId());
        item.put("numeroNivel", t.getNumeroNivel());
        item.put("titulo", t.getTitulo());
        item.put("descricao", t.getDescricao());
        item.put("liberada", e.liberada(t));
        item.put("licoesConcluidas", e.concluidasEm(t));
        item.put("totalLicoes", e.licoes(t).size());
        return item;
    }

    /**
     * Tudo que o mapa de trilhas e a tela de aulas precisam numa resposta só (GET /niveis/mapa/{jogadorId}):
     * trilhas em ordem (com liberada e contagem), e dentro de cada uma as lições em ordem, com "concluida",
     * os termos e as questões. São 5 consultas ao banco no total, seja qual for o número de lições.
     * Substitui as ~50 requisições que o front fazia (lições + 2 por lição).
     */
    public List<Map<String, Object>> mapa(Long jogadorId) {
        Estado e = estado(jogadorId);

        Map<Long, List<Termo>> termos = termoRepository.findAll().stream()
                .filter(t -> t.getLicaoId() != null)
                .sorted(Comparator.comparing(Termo::getOrdem, Comparator.nullsFirst(Integer::compare))
                        .thenComparing(Termo::getId))
                .collect(Collectors.groupingBy(Termo::getLicaoId));
        Map<Long, List<Questao>> questoes = questaoRepository.findAll().stream()
                .filter(q -> q.getLicaoId() != null)
                .sorted(Comparator.comparing(Questao::getId))
                .collect(Collectors.groupingBy(Questao::getLicaoId));

        List<Map<String, Object>> lista = new ArrayList<>();
        for (Nivel t : e.trilhas()) {
            Map<String, Object> item = resumo(e, t);
            List<Map<String, Object>> licoes = new ArrayList<>();
            for (Licao l : e.licoes(t)) {
                Map<String, Object> li = new LinkedHashMap<>();
                li.put("id", l.getId());
                li.put("nivelId", l.getNivelId());
                li.put("ordemNoNivel", l.getOrdemNoNivel());
                li.put("titulo", l.getTitulo());
                li.put("conteudo", l.getConteudo());
                li.put("xpRecompensa", l.getXpRecompensa());
                li.put("moedaRecompensa", l.getMoedaRecompensa());
                li.put("concluida", e.concluidas().contains(l.getId()));
                li.put("termos", termos.getOrDefault(l.getId(), List.of()));
                li.put("questoes", questoes.getOrDefault(l.getId(), List.of()));
                licoes.add(li);
            }
            item.put("licoes", licoes);
            lista.add(item);
        }
        return lista;
    }
}
