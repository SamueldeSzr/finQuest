package com.finquest.api.service;

import com.finquest.api.model.Licao;
import com.finquest.api.model.Nivel;
import com.finquest.api.repository.LicaoRepository;
import com.finquest.api.repository.NivelRepository;
import com.finquest.api.repository.ProgressoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Liberação das trilhas (decisão de 06/12, substitui "trilha abre por XP"):
 * a trilha 1 está sempre aberta; a trilha N abre quando o jogador concluiu TODAS as lições da trilha N − 1.
 *
 * "Trilha" no app = Nivel no banco (numeroNivel 1, 2, 3...). Cada Licao aponta pro Nivel pelo nivelId.
 */
@Service
public class TrilhaService {

    @Autowired
    private NivelRepository nivelRepository;

    @Autowired
    private LicaoRepository licaoRepository;

    @Autowired
    private ProgressoRepository progressoRepository;

    private boolean concluiuTodas(Long jogadorId, Nivel trilha) {
        List<Licao> licoes = licaoRepository.findByNivelId(trilha.getId());
        return licoes.stream().allMatch(l ->
                progressoRepository.existsByJogadorIdAndLicaoIdAndConcluidaTrue(jogadorId, l.getId()));
    }

    public boolean trilhaLiberada(Long jogadorId, Nivel trilha) {
        if (trilha.getNumeroNivel() == null || trilha.getNumeroNivel() <= 1) return true;
        // Quem já concluiu alguma lição desta trilha não fica trancado fora dela
        // (as trilhas foram reorganizadas em 07/12 e lições mudaram de lugar).
        if (licaoRepository.findByNivelId(trilha.getId()).stream().anyMatch(l ->
                progressoRepository.existsByJogadorIdAndLicaoIdAndConcluidaTrue(jogadorId, l.getId()))) return true;
        return nivelRepository.findAll().stream()
                .filter(n -> Objects.equals(n.getNumeroNivel(), trilha.getNumeroNivel() - 1))
                .findFirst()
                .map(anterior -> concluiuTodas(jogadorId, anterior))
                .orElse(true); // não existe trilha anterior cadastrada: não trava
    }

    /** A lição pode ser feita se a trilha dela está liberada. */
    public boolean licaoLiberada(Long jogadorId, Licao licao) {
        return nivelRepository.findById(licao.getNivelId())
                .map(trilha -> trilhaLiberada(jogadorId, trilha))
                .orElse(true);
    }

    /** Todas as trilhas, em ordem, com o que a tela precisa: liberada e quantas lições já foram concluídas. */
    public List<Map<String, Object>> trilhasDoJogador(Long jogadorId) {
        List<Nivel> trilhas = new ArrayList<>(nivelRepository.findAll());
        trilhas.sort(Comparator.comparing(Nivel::getNumeroNivel, Comparator.nullsLast(Integer::compare)));
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Nivel t : trilhas) {
            List<Licao> licoes = licaoRepository.findByNivelId(t.getId());
            long concluidas = licoes.stream().filter(l ->
                    progressoRepository.existsByJogadorIdAndLicaoIdAndConcluidaTrue(jogadorId, l.getId())).count();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", t.getId());
            item.put("numeroNivel", t.getNumeroNivel());
            item.put("titulo", t.getTitulo());
            item.put("descricao", t.getDescricao());
            item.put("liberada", trilhaLiberada(jogadorId, t));
            item.put("licoesConcluidas", concluidas);
            item.put("totalLicoes", licoes.size());
            lista.add(item);
        }
        return lista;
    }
}
