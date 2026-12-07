package com.finquest.api.dados;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finquest.api.model.Licao;
import com.finquest.api.model.Nivel;
import com.finquest.api.model.Questao;
import com.finquest.api.model.Termo;
import com.finquest.api.repository.LicaoRepository;
import com.finquest.api.repository.NivelRepository;
import com.finquest.api.repository.QuestaoRepository;
import com.finquest.api.repository.TermoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Conteúdo das trilhas (aulas, termos e quiz) mora em resources/conteudo/trilhas.json.
 * Toda vez que a API sobe, este arquivo é aplicado no banco:
 *  - trilha (Nivel) achada pelo numeroNivel; lição achada pela "chave" (fixa), então pode mudar de trilha e de
 *    ordem sem trocar de id; trilha que sai do arquivo e fica vazia é apagada;
 *  - termos e questões são atualizados no lugar, na ordem do arquivo (mantém os ids, cria os que faltam,
 *    apaga os que sobram).
 * Assim o banco local e o de produção ficam iguais sem ninguém mexer no banco na mão.
 * O progresso dos jogadores aponta pra lição, que nunca é apagada, então nada se perde.
 * Atenção: o que for editado pelas rotas de admin em lições que estão no arquivo é sobrescrito no próximo deploy.
 */
@Component
@Order(2)
public class ConteudoTrilhas implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ConteudoTrilhas.class);
    private static final String ARQUIVO = "conteudo/trilhas.json";

    private final NivelRepository nivelRepository;
    private final LicaoRepository licaoRepository;
    private final TermoRepository termoRepository;
    private final QuestaoRepository questaoRepository;

    public ConteudoTrilhas(NivelRepository nivelRepository, LicaoRepository licaoRepository,
                           TermoRepository termoRepository, QuestaoRepository questaoRepository) {
        this.nivelRepository = nivelRepository;
        this.licaoRepository = licaoRepository;
        this.termoRepository = termoRepository;
        this.questaoRepository = questaoRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        JsonNode raiz;
        try (InputStream in = new ClassPathResource(ARQUIVO).getInputStream()) {
            raiz = new ObjectMapper().readTree(in);
        }
        int licoes = 0;
        List<Licao> todas = licaoRepository.findAll();
        Set<Integer> numeros = new HashSet<>();
        for (JsonNode n : raiz.get("niveis")) {
            Nivel nivel = salvarNivel(n);
            numeros.add(nivel.getNumeroNivel());
            for (JsonNode l : n.get("licoes")) {
                Licao licao = salvarLicao(nivel, l, todas);
                salvarTermos(licao.getId(), l.get("termos"));
                salvarQuestoes(licao.getId(), l.get("questoes"));
                licoes++;
            }
        }
        // Trilha que saiu do arquivo e ficou sem lição nenhuma: apaga (senão aparece vazia no mapa)
        for (Nivel n : nivelRepository.findAll()) {
            if (!numeros.contains(n.getNumeroNivel()) && licaoRepository.findByNivelId(n.getId()).isEmpty()) {
                nivelRepository.delete(n);
            }
        }
        log.info("Conteúdo das trilhas aplicado: {} trilhas, {} lições", raiz.get("niveis").size(), licoes);
    }

    private Nivel salvarNivel(JsonNode n) {
        int numero = n.get("numeroNivel").asInt();
        Nivel nivel = nivelRepository.findAll().stream()
                .filter(x -> Objects.equals(x.getNumeroNivel(), numero))
                .findFirst().orElseGet(Nivel::new);
        nivel.setNumeroNivel(numero);
        nivel.setTitulo(n.get("titulo").asText());
        nivel.setDescricao(n.get("descricao").asText());
        return nivelRepository.save(nivel);
    }

    /** Acha a lição pela chave; se ela ainda não tem chave (banco antigo), pelo título. Senão cria. */
    private Licao salvarLicao(Nivel nivel, JsonNode l, List<Licao> todas) {
        int ordem = l.get("ordem").asInt();
        String chave = l.get("chave").asText();
        String titulo = l.get("titulo").asText();
        Licao licao = todas.stream().filter(x -> chave.equals(x.getChave())).findFirst()
                .or(() -> todas.stream().filter(x -> x.getChave() == null && titulo.equals(x.getTitulo())).findFirst())
                .orElseGet(Licao::new);
        licao.setChave(chave);
        licao.setNivelId(nivel.getId());
        licao.setOrdemNoNivel(ordem);
        licao.setTitulo(l.get("titulo").asText());
        licao.setConteudo(l.get("conteudo").asText());
        return licaoRepository.save(licao);
    }

    /** termos: [nome, definicao, exemplo] */
    private void salvarTermos(Long licaoId, JsonNode termos) {
        List<Termo> atuais = new ArrayList<>(termoRepository.findByLicaoIdOrderByOrdem(licaoId));
        atuais.sort(Comparator.comparing(Termo::getOrdem, Comparator.nullsFirst(Integer::compare)).thenComparing(Termo::getId));
        for (int i = 0; i < termos.size(); i++) {
            JsonNode t = termos.get(i);
            Termo termo = i < atuais.size() ? atuais.get(i) : new Termo();
            termo.setLicaoId(licaoId);
            termo.setOrdem(i + 1);
            termo.setNome(t.get(0).asText());
            termo.setDefinicao(t.get(1).asText());
            termo.setExemplo(t.get(2).asText());
            termoRepository.save(termo);
        }
        if (atuais.size() > termos.size()) termoRepository.deleteAll(atuais.subList(termos.size(), atuais.size()));
    }

    /** questoes: [enunciado, A, B, C, D, letraCerta] */
    private void salvarQuestoes(Long licaoId, JsonNode questoes) {
        List<Questao> atuais = new ArrayList<>(questaoRepository.findByLicaoId(licaoId));
        atuais.sort(Comparator.comparing(Questao::getId));
        for (int i = 0; i < questoes.size(); i++) {
            JsonNode q = questoes.get(i);
            Questao questao = i < atuais.size() ? atuais.get(i) : new Questao();
            questao.setLicaoId(licaoId);
            questao.setEnunciado(q.get(0).asText());
            questao.setAlternativaA(q.get(1).asText());
            questao.setAlternativaB(q.get(2).asText());
            questao.setAlternativaC(q.get(3).asText());
            questao.setAlternativaD(q.get(4).asText());
            questao.setRespostaCorreta(q.get(5).asText());
            questaoRepository.save(questao);
        }
        if (atuais.size() > questoes.size()) questaoRepository.deleteAll(atuais.subList(questoes.size(), atuais.size()));
    }
}
