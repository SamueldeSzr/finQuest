package com.finquest.api.service;

import com.finquest.api.model.Questao;
import com.finquest.api.model.RespostaQuiz;
import com.finquest.api.repository.QuestaoRepository;
import com.finquest.api.repository.RespostaQuizRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class QuestaoService {

    @Autowired
    private QuestaoRepository questaoRepository;

    @Autowired
    private JogadorService jogadorService;

    @Autowired
    private VidaService vidaService;

    @Autowired
    private RespostaQuizRepository respostaQuizRepository;

    public Questao cadastrar(Questao questao) {
        return questaoRepository.save(questao);
    }

    public List<Questao> listarTodas() {
        return questaoRepository.findAll();
    }

    public List<Questao> listarPorLicao(Long licaoId) {
        return questaoRepository.findByLicaoId(licaoId);
    }

    public Optional<Questao> buscarPorId(Long id) {
        return questaoRepository.findById(id);
    }

    public boolean verificarResposta(Long questaoId, Long jogadorId, String respostaInformada) {
        Questao questao = questaoRepository.findById(questaoId)
                .orElseThrow(() -> new RuntimeException("Questão não encontrada"));

        if (!vidaService.temVida(jogadorId)) {
            throw new IllegalStateException("Sem vidas. Espere a recarga ou compre uma vida.");
        }

        boolean correta = questao.getRespostaCorreta().equalsIgnoreCase(respostaInformada);

        if (correta) {
            jogadorService.darXp(jogadorId, questao.getXpRecompensa());
        } else {
            vidaService.perderVida(jogadorId);
        }

        return correta;
    }

    /**
     * Confere a resposta de uma questão do quiz (POST /questoes/{id}/conferir).
     * O gabarito não sai mais da API: o front manda a letra e recebe se acertou e qual era a certa.
     * Errar tira 1 vida aqui mesmo (antes o front chamava /vidas/perder). XP e moedas continuam vindo só
     * da conclusão da lição, como antes. Sem vidas e errou: IllegalStateException, e a certa não é revelada.
     */
    public Map<String, Object> conferir(Long questaoId, Long jogadorId, String resposta) {
        Questao questao = questaoRepository.findById(questaoId)
                .orElseThrow(() -> new IllegalArgumentException("Questão não encontrada"));
        String letra = resposta == null ? "" : resposta.trim().toUpperCase();
        if (!List.of("A", "B", "C", "D").contains(letra)) throw new IllegalArgumentException("Resposta deve ser A, B, C ou D.");

        boolean correta = letra.equalsIgnoreCase(questao.getRespostaCorreta());
        Map<String, Object> r = new LinkedHashMap<>();
        if (!correta) r.put("vidas", vidaService.estado(vidaService.perderVida(jogadorId))); // sem vidas: para aqui
        registrarResposta(jogadorId, questao, correta);
        r.put("correta", correta);
        r.put("respostaCorreta", questao.getRespostaCorreta().toUpperCase());
        return r;
    }

    /** Guarda a resposta pra contar os acertos quando a lição for concluída (ver RespostaQuiz). */
    private void registrarResposta(Long jogadorId, Questao questao, boolean correta) {
        RespostaQuiz resposta = respostaQuizRepository.findByJogadorIdAndQuestaoId(jogadorId, questao.getId())
                .orElseGet(RespostaQuiz::new);
        resposta.setJogadorId(jogadorId);
        resposta.setQuestaoId(questao.getId());
        resposta.setLicaoId(questao.getLicaoId());
        resposta.setCorreta(correta);
        resposta.setRespondidaEm(LocalDateTime.now());
        respostaQuizRepository.save(resposta);
    }

    public void deletar(Long id) {
        questaoRepository.deleteById(id);
    }
}