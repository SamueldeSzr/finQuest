package com.finquest.api.security;

import com.finquest.api.repository.ObjetivoRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.List;
import java.util.Map;

/**
 * Roda antes de cada rota e aplica as regras de dono (ver DonoDoRecurso):
 *  1. Rotas de gestão de conteúdo e de "ver todo mundo": só admin.
 *  2. Id de jogador na URL ({jogadorId}, ou {id} em /jogadores/{id}/...) ou no ?jogadorId=: tem que ser o seu.
 *  3. Rotas de meta por id (/objetivos/...): a meta tem que ser sua.
 * Ids que vêm no CORPO da requisição são conferidos em DonoNoCorpo.
 */
@Component
public class DonoInterceptor implements HandlerInterceptor {

    private static final AntPathMatcher P = new AntPathMatcher();

    /** "MÉTODO caminho": só admin. */
    private static final List<String> SO_ADMIN = List.of(
            "GET /jogadores",
            "GET /conquistas/listar", "GET /conquistas/buscar/*", "POST /conquistas", "DELETE /conquistas/delete/*",
            "GET /objetivos/listar",
            "POST /licoes", "DELETE /licoes/delete/*",
            "POST /questoes", "DELETE /questoes/delete/*",
            // Responder pela rota antiga dava XP a cada acerto, quantas vezes quisesse: o quiz usa /questoes/{id}/conferir
            "POST /questoes/*/responder",
            "POST /niveis", "DELETE /niveis/deletar/*",
            "POST /termos", "DELETE /termos/*",
            "POST /missoes", "DELETE /missoes/delete/*",
            "DELETE /progresso/*",
            "POST /simulador/precos/atualizar",
            // Dar XP/moedas direto: só admin. O jogador ganha pelas regras do jogo (POST /progresso/concluir,
            // missões, troféus), senão qualquer um se daria moedas e subiria no ranking.
            "PUT /carteiras/adicionar/*", "PUT /carteiras/debitar/*",
            "PATCH /jogadores/*/xp", "PUT /jogadores/*/xp",
            "POST /transacoes/registrar/*"
    );

    private final DonoDoRecurso dono;
    private final ObjetivoRepository objetivoRepository;

    public DonoInterceptor(DonoDoRecurso dono, ObjetivoRepository objetivoRepository) {
        this.dono = dono;
        this.objetivoRepository = objetivoRepository;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if (dono.emailLogado() == null) return true; // rota pública (login, cadastro...): o Spring Security já decidiu
        String metodo = req.getMethod();
        String caminho = req.getRequestURI();

        for (String regra : SO_ADMIN) {
            String[] r = regra.split(" ");
            if (r[0].equals(metodo) && P.match(r[1], caminho)) {
                dono.exigirAdmin();
                return true;
            }
        }

        Map<String, String> vars = (Map<String, String>) req.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (vars != null) {
            if (vars.containsKey("jogadorId")) dono.exigir(Long.valueOf(vars.get("jogadorId")));
            if (caminho.startsWith("/jogadores/") && vars.containsKey("id")) dono.exigir(Long.valueOf(vars.get("id")));
            if (caminho.startsWith("/objetivos/") && vars.containsKey("id")) {
                objetivoRepository.findById(Long.valueOf(vars.get("id")))
                        .ifPresent(o -> dono.exigir(o.getJogadorId()));
            }
        }
        String q = req.getParameter("jogadorId");
        if (q != null) dono.exigir(Long.valueOf(q));
        return true;
    }
}
