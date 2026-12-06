package com.finquest.api.security;

import com.finquest.api.model.Jogador;
import com.finquest.api.repository.JogadorRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Responde "quem está logado?" e barra quem tenta mexer nos dados de outro jogador.
 *
 * O token JWT diz o e-mail de quem fez a requisição. Antes desta classe, a API só conferia
 * SE havia token, e não DE QUEM era: qualquer conta logada podia ver a carteira de outra,
 * dar moedas pra outra, etc. Agora toda rota com id de jogador compara esse id com o dono do token.
 *
 * Admins (e-mails na variável ADMIN_EMAILS, separados por vírgula) podem usar as rotas de
 * gestão de conteúdo (cadastrar/apagar lição, questão, missão...) e passam pela checagem de dono.
 */
@Component
public class DonoDoRecurso {

    private final JogadorRepository jogadorRepository;
    private final Set<String> admins;

    public DonoDoRecurso(JogadorRepository jogadorRepository,
                         @Value("${app.admin-emails:}") String adminEmails) {
        this.jogadorRepository = jogadorRepository;
        this.admins = Arrays.stream(adminEmails.split(","))
                .map(String::trim).map(String::toLowerCase)
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toSet());
    }

    /** E-mail de quem está logado (vem do token), ou null se ninguém. */
    public String emailLogado() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || "anonymousUser".equals(a.getName())) return null;
        return a.getName();
    }

    public boolean ehAdmin() {
        String e = emailLogado();
        return e != null && admins.contains(e.toLowerCase());
    }

    /** Id do jogador logado. */
    public Long idLogado() {
        String e = emailLogado();
        if (e == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Não autenticado");
        return jogadorRepository.findByEmail(e).map(Jogador::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Conta não encontrada"));
    }

    /** Barra (403) se o id pedido não for o do jogador logado. */
    public void exigir(Long jogadorId) {
        if (jogadorId == null || ehAdmin()) return;
        if (!jogadorId.equals(idLogado())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você só pode acessar os seus próprios dados");
        }
    }

    public void exigirAdmin() {
        if (!ehAdmin()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Rota restrita à administração do FinQuest");
    }
}
