package com.finquest.api.service;

import com.finquest.api.model.Jogador;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Login com o Google (botão "Entrar com o Google" do front).
 *
 * Como funciona:
 *  1. O front mostra o botão do Google. O jogador escolhe a conta e o Google devolve ao front
 *     um "ID token" (credential), que é um JWT assinado pelo Google dizendo quem é a pessoa.
 *  2. O front manda esse token pra POST /auth/google.
 *  3. Aqui a gente pergunta ao próprio Google (endpoint tokeninfo) se o token é verdadeiro
 *     e confere se ele foi emitido PARA O NOSSO APP (campo "aud" igual ao nosso client id).
 *     Sem essa conferência, um token emitido pra qualquer outro site serviria pra entrar aqui.
 *  4. Se o e-mail já tem conta, entra nela. Se não tem, cria a conta na hora.
 *
 * O client id vem da variável de ambiente GOOGLE_CLIENT_ID (não é segredo, mas fica fora do código
 * pra cada ambiente usar o seu).
 */
@Service
public class GoogleAuthService {

    private static final String TOKENINFO = "https://oauth2.googleapis.com/tokeninfo?id_token={t}";
    private static final Set<String> EMISSORES = Set.of("accounts.google.com", "https://accounts.google.com");

    @Value("${google.client-id:}")
    private String clientId;

    @Autowired
    private JogadorService jogadorService;

    private final RestTemplate http = new RestTemplate();

    public boolean configurado() {
        return clientId != null && !clientId.isBlank();
    }

    /** Valida o token do Google e devolve o jogador (já existente ou recém-criado). */
    public Jogador entrar(String credential) {
        if (!configurado()) throw new IllegalStateException("Login com Google não configurado (falta GOOGLE_CLIENT_ID)");
        if (credential == null || credential.isBlank()) throw new IllegalArgumentException("Token do Google ausente");

        Map<?, ?> info;
        try {
            info = http.getForObject(TOKENINFO, Map.class, credential);
        } catch (RestClientException e) {
            // O Google responde 400 quando o token é inválido ou expirou
            throw new IllegalArgumentException("Token do Google inválido");
        }
        if (info == null) throw new IllegalArgumentException("Token do Google inválido");

        if (!clientId.equals(info.get("aud"))) throw new IllegalArgumentException("Token não foi emitido para o FinQuest");
        if (!EMISSORES.contains(String.valueOf(info.get("iss")))) throw new IllegalArgumentException("Emissor do token inválido");
        if (!"true".equals(String.valueOf(info.get("email_verified")))) throw new IllegalArgumentException("E-mail do Google não verificado");

        String email = String.valueOf(info.get("email")).toLowerCase();
        return jogadorService.buscarPorEmail(email).orElseGet(() -> {
            Jogador novo = new Jogador();
            Object nome = info.get("name");
            novo.setNomePlayer(nome != null ? nome.toString() : email.substring(0, email.indexOf('@')));
            novo.setEmail(email);
            // Conta do Google não tem senha nossa: gravamos uma aleatória (com hash) que ninguém sabe,
            // então o login por e-mail e senha fica fechado pra essa conta.
            novo.setSenha(UUID.randomUUID().toString() + UUID.randomUUID());
            return jogadorService.cadastrar(novo);
        });
    }
}
