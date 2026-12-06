package com.finquest.api.controller;

import com.finquest.api.model.Jogador;
import com.finquest.api.service.JogadorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.security.Principal;
import java.util.List;
import java.util.Map;

/**
 * Mentor IA (chat de dúvidas). O front NÃO fala mais direto com o Gemini:
 * se falasse, a chave do Gemini teria que ir dentro do site, e qualquer visitante poderia copiá-la.
 * Agora o front manda a pergunta pra cá, e só o back conhece a chave (variável GEMINI_API_KEY).
 */
@RestController
@RequestMapping("/mentor")
public class MentorController {

    private static final String URL =
            "https://generativelanguage.googleapis.com/v1beta/models/{modelo}:generateContent";

    @Value("${gemini.api-key:}")
    private String chave;

    @Value("${gemini.modelo:gemini-3.5-flash-lite}")
    private String modelo;

    @Autowired
    private JogadorService jogadorService;

    private final RestTemplate http = criarHttp();

    // Limite de tempo: se o Gemini travar, o chat responde erro em vez de ficar carregando pra sempre
    private static RestTemplate criarHttp() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(10_000);
        f.setReadTimeout(30_000);
        return new RestTemplate(f);
    }

    @PostMapping("/perguntar")
    public ResponseEntity<?> perguntar(@RequestBody Map<String, String> corpo, Principal principal) {
        if (chave == null || chave.isBlank()) {
            return ResponseEntity.status(503).body(Map.of("erro", "Mentor IA não configurado (falta GEMINI_API_KEY)"));
        }
        String mensagem = corpo.getOrDefault("mensagem", "").trim();
        if (mensagem.isEmpty()) return ResponseEntity.badRequest().body(Map.of("erro", "Mensagem vazia"));
        if (mensagem.length() > 1000) return ResponseEntity.badRequest().body(Map.of("erro", "Mensagem longa demais"));

        // Quem pergunta sai do token JWT, não do corpo: ninguém se passa por outro jogador
        Jogador j = jogadorService.buscarPorEmail(principal.getName()).orElse(null);
        String nome = j != null ? j.getNomePlayer() : "Jogador";
        int nivel = j != null ? j.getNivelAtual() : 1;

        Map<String, Object> payload = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text",
                        "Mentor IA do FinQuest. Utilizador: " + nome + ", nível " + nivel + ". "
                        + "Responde de forma curta, didática e motivadora sobre finanças pessoais e investimentos. "
                        + "Nunca recomende comprar ou vender um investimento específico: explique conceitos e "
                        + "lembre que o FinQuest não faz recomendação de investimento."))),
                "contents", List.of(Map.of("parts", List.of(Map.of("text", mensagem))))
        );

        try {
            // A chave vai no cabeçalho, não na URL, pra não aparecer em log de erro
            HttpHeaders h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            h.set("x-goog-api-key", chave);
            Map<?, ?> r = http.postForObject(URL, new HttpEntity<>(payload, h), Map.class, modelo);
            String texto = extrairTexto(r);
            return ResponseEntity.ok(Map.of("resposta", texto != null ? texto : "Não consegui responder agora. Tenta de novo."));
        } catch (RestClientException e) {
            return ResponseEntity.status(502).body(Map.of("erro", "Não foi possível conectar ao serviço de IA."));
        }
    }

    // candidates[0].content.parts[0].text
    private String extrairTexto(Map<?, ?> r) {
        try {
            Map<?, ?> cand = (Map<?, ?>) ((List<?>) r.get("candidates")).get(0);
            Map<?, ?> content = (Map<?, ?>) cand.get("content");
            Map<?, ?> part = (Map<?, ?>) ((List<?>) content.get("parts")).get(0);
            return (String) part.get("text");
        } catch (RuntimeException e) {
            return null;
        }
    }
}
