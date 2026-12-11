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
import java.util.Map;
import java.util.stream.Collectors;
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
 * Só grava o que mudou: se o arquivo é igual ao banco, a subida só faz as leituras iniciais.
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

    // Tudo lido de uma vez no começo; só vai pro banco o que mudou de verdade.
    // Antes cada trilha/lição/termo/questão era regravado em toda subida (centenas de comandos),
    // o que deixava a API lenta pra acordar no plano grátis do Render.
    private List<Nivel> niveisAtuais;
    private Map<Long, List<Termo>> termosAtuais;
    private Map<Long, List<Questao>> questoesAtuais;
    private int gravados;

    @Override
    public void run(String... args) throws Exception {
        JsonNode raiz;
        try (InputStream in = new ClassPathResource(ARQUIVO).getInputStream()) {
            raiz = new ObjectMapper().readTree(in);
        }
        gravados = 0;
        niveisAtuais = new ArrayList<>(nivelRepository.findAll());
        termosAtuais = termoRepository.findAll().stream()
                .filter(t -> t.getLicaoId() != null)
                .collect(Collectors.groupingBy(Termo::getLicaoId));
        questoesAtuais = questaoRepository.findAll().stream()
                .filter(q -> q.getLicaoId() != null)
                .collect(Collectors.groupingBy(Questao::getLicaoId));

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
        Set<Long> trilhasComLicao = new HashSet<>();
        todas.forEach(l -> trilhasComLicao.add(l.getNivelId()));
        for (Nivel n : niveisAtuais) {
            if (!numeros.contains(n.getNumeroNivel()) && !trilhasComLicao.contains(n.getId())) {
                nivelRepository.delete(n);
                gravados++;
            }
        }
        log.info("Conteúdo das trilhas aplicado: {} trilhas, {} lições, {} registros alterados",
                raiz.get("niveis").size(), licoes, gravados);
    }

    private Nivel salvarNivel(JsonNode n) {
        int numero = n.get("numeroNivel").asInt();
        Nivel nivel = niveisAtuais.stream()
                .filter(x -> Objects.equals(x.getNumeroNivel(), numero))
                .findFirst().orElse(null);
        String titulo = n.get("titulo").asText(), descricao = n.get("descricao").asText();
        if (nivel != null && Objects.equals(nivel.getTitulo(), titulo) && Objects.equals(nivel.getDescricao(), descricao)) {
            return nivel;
        }
        if (nivel == null) nivel = new Nivel();
        nivel.setNumeroNivel(numero);
        nivel.setTitulo(titulo);
        nivel.setDescricao(descricao);
        gravados++;
        Nivel salvo = nivelRepository.save(nivel);
        niveisAtuais.removeIf(x -> Objects.equals(x.getId(), salvo.getId()));
        niveisAtuais.add(salvo);
        return salvo;
    }

    /** Acha a lição pela chave; se ela ainda não tem chave (banco antigo), pelo título. Senão cria. */
    private Licao salvarLicao(Nivel nivel, JsonNode l, List<Licao> todas) {
        int ordem = l.get("ordem").asInt();
        String chave = l.get("chave").asText();
        String titulo = l.get("titulo").asText();
        String conteudo = l.get("conteudo").asText();
        Licao licao = todas.stream().filter(x -> chave.equals(x.getChave())).findFirst()
                .or(() -> todas.stream().filter(x -> x.getChave() == null && titulo.equals(x.getTitulo())).findFirst())
                .orElse(null);
        if (licao != null && chave.equals(licao.getChave()) && Objects.equals(licao.getNivelId(), nivel.getId())
                && Objects.equals(licao.getOrdemNoNivel(), ordem) && titulo.equals(licao.getTitulo())
                && conteudo.equals(licao.getConteudo())) {
            return licao;
        }
        boolean nova = licao == null;
        if (nova) licao = new Licao();
        licao.setChave(chave);
        licao.setNivelId(nivel.getId());
        licao.setOrdemNoNivel(ordem);
        licao.setTitulo(titulo);
        licao.setConteudo(conteudo);
        gravados++;
        Licao salva = licaoRepository.save(licao);
        if (nova) todas.add(salva);
        return salva;
    }

    /** termos: [nome, definicao, exemplo] */
    private void salvarTermos(Long licaoId, JsonNode termos) {
        List<Termo> atuais = new ArrayList<>(termosAtuais.getOrDefault(licaoId, List.of()));
        atuais.sort(Comparator.comparing(Termo::getOrdem, Comparator.nullsFirst(Integer::compare)).thenComparing(Termo::getId));
        for (int i = 0; i < termos.size(); i++) {
            JsonNode t = termos.get(i);
            String nome = t.get(0).asText(), definicao = t.get(1).asText(), exemplo = t.get(2).asText();
            Termo termo = i < atuais.size() ? atuais.get(i) : new Termo();
            if (termo.getId() != null && Objects.equals(termo.getOrdem(), i + 1) && nome.equals(termo.getNome())
                    && definicao.equals(termo.getDefinicao()) && exemplo.equals(termo.getExemplo())) continue;
            termo.setLicaoId(licaoId);
            termo.setOrdem(i + 1);
            termo.setNome(nome);
            termo.setDefinicao(definicao);
            termo.setExemplo(exemplo);
            termoRepository.save(termo);
            gravados++;
        }
        if (atuais.size() > termos.size()) {
            List<Termo> sobra = atuais.subList(termos.size(), atuais.size());
            gravados += sobra.size();
            termoRepository.deleteAll(sobra);
        }
    }

    /** questoes: [enunciado, A, B, C, D, letraCerta, [explicacaoA, explicacaoB, explicacaoC, explicacaoD]] (explicações opcionais) */
    private void salvarQuestoes(Long licaoId, JsonNode questoes) {
        List<Questao> atuais = new ArrayList<>(questoesAtuais.getOrDefault(licaoId, List.of()));
        atuais.sort(Comparator.comparing(Questao::getId));
        for (int i = 0; i < questoes.size(); i++) {
            JsonNode q = questoes.get(i);
            String[] v = new String[6];
            for (int k = 0; k < 6; k++) v[k] = q.get(k).asText();
            String[] e = new String[4];
            JsonNode exps = q.get(6);
            for (int k = 0; k < 4; k++) e[k] = exps != null && exps.has(k) ? exps.get(k).asText() : null;
            Questao questao = i < atuais.size() ? atuais.get(i) : new Questao();
            if (questao.getId() != null && v[0].equals(questao.getEnunciado()) && v[1].equals(questao.getAlternativaA())
                    && v[2].equals(questao.getAlternativaB()) && v[3].equals(questao.getAlternativaC())
                    && v[4].equals(questao.getAlternativaD()) && v[5].equals(questao.getRespostaCorreta())
                    && Objects.equals(e[0], questao.getExplicacaoA()) && Objects.equals(e[1], questao.getExplicacaoB())
                    && Objects.equals(e[2], questao.getExplicacaoC()) && Objects.equals(e[3], questao.getExplicacaoD())) continue;
            questao.setLicaoId(licaoId);
            questao.setEnunciado(v[0]);
            questao.setAlternativaA(v[1]);
            questao.setAlternativaB(v[2]);
            questao.setAlternativaC(v[3]);
            questao.setAlternativaD(v[4]);
            questao.setRespostaCorreta(v[5]);
            questao.setExplicacaoA(e[0]);
            questao.setExplicacaoB(e[1]);
            questao.setExplicacaoC(e[2]);
            questao.setExplicacaoD(e[3]);
            questaoRepository.save(questao);
            gravados++;
        }
        if (atuais.size() > questoes.size()) {
            List<Questao> sobra = atuais.subList(questoes.size(), atuais.size());
            gravados += sobra.size();
            questaoRepository.deleteAll(sobra);
        }
    }
}
