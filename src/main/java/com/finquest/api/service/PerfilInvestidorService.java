package com.finquest.api.service;

import com.finquest.api.model.Jogador;
import com.finquest.api.repository.JogadorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Questionário de perfil de investidor (combinado em 06/12).
 *
 * CUIDADO (regra do grupo): o app NÃO recomenda investimentos. O resultado só descreve o perfil
 * e explica, de forma educativa, que tipos de ativo pessoas com esse perfil costumam estudar.
 * Nunca aponta um ativo específico (nada de "compre PETR4").
 *
 * 5 perguntas, cada alternativa vale 1, 2 ou 3 pontos. Soma 5 a 15:
 *   5–8 conservador · 9–11 moderado · 12–15 arrojado
 */
@Service
public class PerfilInvestidorService {

    public record Pergunta(int numero, String texto, List<String> alternativas) {}

    public static final List<Pergunta> QUESTIONARIO = List.of(
            new Pergunta(1, "Qual é o seu principal objetivo com o dinheiro?", List.of(
                    "Proteger o que eu já tenho",
                    "Fazer o dinheiro crescer aos poucos",
                    "Fazer o dinheiro crescer o máximo possível, aceitando riscos")),
            new Pergunta(2, "Por quanto tempo você pretende deixar o dinheiro investido?", List.of(
                    "Menos de 1 ano",
                    "De 1 a 5 anos",
                    "Mais de 5 anos")),
            new Pergunta(3, "Se o seu investimento caísse 20% em um mês, o que você faria?", List.of(
                    "Tiraria tudo para não perder mais",
                    "Esperaria o valor se recuperar",
                    "Aproveitaria para investir mais")),
            new Pergunta(4, "Quanto você já conhece de investimentos?", List.of(
                    "Nada ou quase nada",
                    "Já conheço ou usei renda fixa (poupança, CDB, Tesouro)",
                    "Já conheço ou usei ações, fundos imobiliários ou cripto")),
            new Pergunta(5, "Você tem uma reserva de emergência?", List.of(
                    "Não tenho",
                    "Tenho uma parte",
                    "Tenho completa (de 3 a 6 meses de gastos)"))
    );

    private static final Map<String, String> DESCRICAO = Map.of(
            "CONSERVADOR", "Você prioriza segurança e evita ver o dinheiro oscilar. Pessoas com esse perfil costumam "
                    + "estudar primeiro a renda fixa (Tesouro Selic, CDB, LCI, LCA), que varia pouco no dia a dia.",
            "MODERADO", "Você aceita alguma oscilação em troca de chance de ganhar mais. Pessoas com esse perfil "
                    + "costumam estudar como combinar renda fixa com uma parte em renda variável, como fundos imobiliários e fundos de índice.",
            "ARROJADO", "Você tolera quedas fortes pensando no longo prazo. Pessoas com esse perfil costumam estudar "
                    + "renda variável (ações, fundos de índice, cripto), sem esquecer que ela pode cair bastante em pouco tempo."
    );

    @Autowired
    private JogadorRepository jogadorRepository;

    public Map<String, Object> questionario() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("perguntas", QUESTIONARIO);
        r.put("instrucao", "Responda cada pergunta com o número da alternativa (1, 2 ou 3).");
        r.put("aviso", SimuladorService.AVISO);
        return r;
    }

    public Map<String, Object> responder(Long jogadorId, List<Integer> respostas) {
        if (respostas == null || respostas.size() != QUESTIONARIO.size()) {
            throw new IllegalArgumentException("Envie " + QUESTIONARIO.size() + " respostas.");
        }
        int soma = 0;
        for (Integer r : respostas) {
            if (r == null || r < 1 || r > 3) throw new IllegalArgumentException("Cada resposta tem que ser 1, 2 ou 3.");
            soma += r;
        }
        String perfil = soma <= 8 ? "CONSERVADOR" : soma <= 11 ? "MODERADO" : "ARROJADO";

        Jogador j = jogadorRepository.findById(jogadorId)
                .orElseThrow(() -> new IllegalArgumentException("Jogador não encontrado"));
        j.setPerfilInvestidor(perfil);
        jogadorRepository.save(j);
        return resultado(perfil, soma);
    }

    public Map<String, Object> perfilDoJogador(Long jogadorId) {
        Jogador j = jogadorRepository.findById(jogadorId)
                .orElseThrow(() -> new IllegalArgumentException("Jogador não encontrado"));
        if (j.getPerfilInvestidor() == null) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("perfil", null);
            r.put("aviso", SimuladorService.AVISO);
            return r;
        }
        return resultado(j.getPerfilInvestidor(), null);
    }

    private Map<String, Object> resultado(String perfil, Integer pontos) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("perfil", perfil);
        if (pontos != null) r.put("pontos", pontos);
        r.put("descricao", DESCRICAO.get(perfil));
        r.put("aviso", SimuladorService.AVISO);
        return r;
    }
}
