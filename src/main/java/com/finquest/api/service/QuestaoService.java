package com.finquest.api.service;

import com.finquest.api.model.Questao;
import com.finquest.api.model.RespostaQuiz;
import com.finquest.api.repository.QuestaoRepository;
import com.finquest.api.repository.RespostaQuizRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class QuestaoService {

    private static final List<String> LETRAS = List.of("A", "B", "C", "D");
    private static final ObjectMapper JSON = new ObjectMapper();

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
     * O gabarito não sai da API: o front manda a resposta e recebe se acertou, qual era a certa
     * e as explicações. Errar tira 1 vida aqui mesmo. XP e moedas continuam vindo só da conclusão da lição.
     * Sem vidas e errou: IllegalStateException, e a certa não é revelada.
     * revisao = true: é a rodada do fim da lição em que as erradas voltam (ver RespostaQuiz).
     *
     * Formato da resposta por tipo (ver Questao):
     *  - escolha: "B";
     *  - golpe: uma letra por mensagem, G (golpe) ou S (seguro), na ordem A, B, C, D: "GSSG";
     *  - ordenar: as letras dos itens na ordem escolhida: "CADB";
     *  - calcular: o número digitado ("1210", "1.210,50", "R$ 1210").
     * golpe e ordenar devolvem também "itens": cada item com a explicação e se o jogador acertou aquele item.
     * Pra contar como acerto, tem que acertar tudo.
     */
    public Map<String, Object> conferir(Long questaoId, Long jogadorId, String resposta, boolean revisao) {
        Questao questao = questaoRepository.findById(questaoId)
                .orElseThrow(() -> new IllegalArgumentException("Questão não encontrada"));
        Map<String, Object> correcao = switch (questao.getTipo()) {
            case Questao.GOLPE -> corrigirGolpe(questao, resposta);
            case Questao.ORDENAR -> corrigirOrdenar(questao, resposta);
            case Questao.CALCULAR -> corrigirCalcular(questao, resposta);
            default -> corrigirEscolha(questao, resposta);
        };
        boolean correta = (boolean) correcao.get("correta");
        Map<String, Object> r = new LinkedHashMap<>();
        if (!correta) r.put("vidas", vidaService.estado(vidaService.perderVida(jogadorId))); // sem vidas: para aqui
        registrarResposta(jogadorId, questao, correta, revisao);
        r.putAll(correcao);
        return r;
    }

    private Map<String, Object> corrigirEscolha(Questao questao, String resposta) {
        String letra = normalizar(resposta);
        if (!List.of("A", "B", "C", "D").contains(letra)) throw new IllegalArgumentException("Resposta deve ser A, B, C ou D.");
        String certa = normalizar(questao.getRespostaCorreta());
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("correta", letra.equals(certa));
        r.put("respostaCorreta", certa);
        r.put("explicacao", questao.explicacaoDe(letra));        // da alternativa que o jogador escolheu
        r.put("explicacaoCorreta", questao.explicacaoDe(certa)); // da certa (igual à de cima quando acertou)
        return r;
    }

    /** golpe: cada mensagem é G (golpe) ou S (seguro). */
    private Map<String, Object> corrigirGolpe(Questao questao, String resposta) {
        String dada = normalizar(resposta).replaceAll("[^A-Z]", "");
        String certa = normalizar(questao.getRespostaCorreta());
        int n = questao.getItens().size();
        if (dada.length() != n || !dada.matches("[GS]+")) {
            throw new IllegalArgumentException("Classifique cada uma das " + n + " mensagens como G (golpe) ou S (seguro).");
        }
        List<Map<String, Object>> itens = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String letra = LETRAS.get(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("letra", letra);
            item.put("resposta", String.valueOf(dada.charAt(i)));
            item.put("certa", String.valueOf(certa.charAt(i)));
            item.put("acertou", dada.charAt(i) == certa.charAt(i));
            item.put("explicacao", questao.explicacaoDe(letra));
            itens.add(item);
        }
        return resultadoPorItens(dada.equals(certa), certa, itens);
    }

    /** ordenar: as letras dos itens na ordem escolhida. Devolve os itens já na ordem certa. */
    private Map<String, Object> corrigirOrdenar(Questao questao, String resposta) {
        String dada = normalizar(resposta).replaceAll("[^A-Z]", "");
        String certa = normalizar(questao.getRespostaCorreta());
        int n = questao.getItens().size();
        List<String> letras = LETRAS.subList(0, n);
        if (dada.length() != n || !dada.chars().mapToObj(c -> String.valueOf((char) c)).sorted().toList().equals(letras)) {
            throw new IllegalArgumentException("Mande a ordem com cada item uma vez só, tipo \"" + String.join("", letras) + "\".");
        }
        List<Map<String, Object>> itens = new ArrayList<>();
        for (int pos = 0; pos < n; pos++) {
            String letra = String.valueOf(certa.charAt(pos));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("letra", letra);
            item.put("posicao", pos + 1);
            item.put("acertou", dada.charAt(pos) == certa.charAt(pos)); // o jogador pôs este item nesta posição
            item.put("explicacao", questao.explicacaoDe(letra));
            itens.add(item);
        }
        return resultadoPorItens(dada.equals(certa), certa, itens);
    }

    private Map<String, Object> resultadoPorItens(boolean correta, String certa, List<Map<String, Object>> itens) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("correta", correta);
        r.put("respostaCorreta", certa);
        r.put("explicacao", null);
        r.put("explicacaoCorreta", null);
        r.put("itens", itens);
        return r;
    }

    /** calcular: compara o número digitado com o gabarito, com a tolerância de "dados" (padrão: 1 centavo). */
    private Map<String, Object> corrigirCalcular(Questao questao, String resposta) {
        Double dada = numero(resposta);
        if (dada == null) throw new IllegalArgumentException("Digite só o número, por exemplo 1210 ou 1.210,50.");
        double certa = numero(questao.getRespostaCorreta());
        double tolerancia = 0.01;
        if (questao.getDados() != null && !questao.getDados().isBlank()) {
            try {
                JsonNode d = JSON.readTree(questao.getDados());
                if (d.has("tolerancia")) tolerancia = d.get("tolerancia").asDouble();
            } catch (Exception ignorado) { /* dados mal formados: fica a tolerância padrão */ }
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("correta", Math.abs(dada - certa) <= tolerancia + 1e-9);
        r.put("respostaCorreta", questao.getRespostaCorreta().trim());
        r.put("explicacao", questao.getExplicacaoA());        // a conta resolvida
        r.put("explicacaoCorreta", questao.getExplicacaoA());
        return r;
    }

    /**
     * Lê número do jeito que a pessoa digita: "1210", "1.210", "1.210,50", "1210,5", "12.5", "R$ 1.210".
     * Com vírgula, a vírgula é o decimal. Sem vírgula, ponto seguido de 3 dígitos é milhar ("1.210" = 1210).
     */
    public static Double numero(String texto) {
        if (texto == null) return null;
        String t = texto.replaceAll("(?i)r\\$|%|\\s", "");
        if (t.contains(",")) t = t.replace(".", "").replace(",", ".");
        else if (t.matches("-?\\d{1,3}(\\.\\d{3})+")) t = t.replace(".", "");
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String normalizar(String s) {
        return s == null ? "" : s.trim().toUpperCase();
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