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
     * O gabarito não sai mais da API: o front manda a letra e recebe se acertou, qual era a certa
     * e a explicação da alternativa escolhida e da certa.
     * Errar tira 1 vida aqui mesmo (antes o front chamava /vidas/perder). XP e moedas continuam vindo só
     * da conclusão da lição, como antes. Sem vidas e errou: IllegalStateException, e a certa não é revelada.
     * revisao = true: é a rodada do fim da lição em que as erradas voltam (ver RespostaQuiz).
     */
    public Map<String, Object> conferir(Long questaoId, Long jogadorId, String resposta, boolean revisao) {
        Questao questao = questaoRepository.findById(questaoId)
                .orElseThrow(() -> new IllegalArgumentException("Questão não encontrada"));
        String letra = resposta == null ? "" : resposta.trim().toUpperCase();
        if (!List.of("A", "B", "C", "D").contains(letra)) throw new IllegalArgumentException("Resposta deve ser A, B, C ou D.");

        String certa = questao.getRespostaCorreta().trim().toUpperCase();
        boolean correta = letra.equals(certa);
        Map<String, Object> r = new LinkedHashMap<>();
        if (!correta) r.put("vidas", vidaService.estado(vidaService.perderVida(jogadorId))); // sem vidas: para aqui
        registrarResposta(jogadorId, questao, correta, revisao);
        r.put("correta", correta);
        r.put("respostaCorreta", certa);
        r.put("explicacao", questao.explicacaoDe(letra));        // da alternativa que o jogador escolheu
        r.put("explicacaoCorreta", questao.explicacaoDe(certa)); // da certa (igual à de cima quando acertou)
        return r;
    }

    /**
     * Guarda a resposta pra contar os acertos quando a lição for concluída (ver RespostaQuiz).
     * Na revisão, uma questão que já estava errada continua errada pra pontuação e só fica "corrigida" ao acertar.
     */
    private void registrarResposta(Long jogadorId, Questao questao, boolean correta, boolean revisao) {
        Optional<RespostaQuiz> existente = respostaQuizRepository.findByJogadorIdAndQuestaoId(jogadorId, questao.getId());
        RespostaQuiz resposta = existente.orElseGet(RespostaQuiz::new);
        if (revisao && existente.isPresent() && !resposta.isCorreta()) {
            resposta.setCorrigida(correta);
        } else {
            resposta.setCorreta(correta);
            resposta.setCorrigida(false);
        }
        resposta.setJogadorId(jogadorId);
        resposta.setQuestaoId(questao.getId());
        resposta.setLicaoId(questao.getLicaoId());
        resposta.setRespondidaEm(LocalDateTime.now());
        respostaQuizRepository.save(resposta);
    }

    public void deletar(Long id) {
        questaoRepository.deleteById(id);
    }
}