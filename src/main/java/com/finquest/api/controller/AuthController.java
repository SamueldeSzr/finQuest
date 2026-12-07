package com.finquest.api.controller;

import com.finquest.api.dto.LoginRequest;
import com.finquest.api.model.Jogador;
import com.finquest.api.security.JwtUtil;
import com.finquest.api.service.CurvaNivel;
import com.finquest.api.service.GoogleAuthService;
import com.finquest.api.service.JogadorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private JogadorService jogadorService;

    @Autowired
    private GoogleAuthService googleAuthService;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getSenha())
            );

            String token = jwtUtil.gerarToken(request.getEmail());

            Optional<Jogador> jogadorOpt = jogadorService.buscarPorEmail(request.getEmail());
            if (jogadorOpt.isPresent()) {
                return ResponseEntity.ok(respostaDeLogin(jogadorOpt.get(), token));
            }

            // Fallback: só o token (não deve acontecer se o utilizador existe)
            Map<String, String> fallback = new HashMap<>();
            fallback.put("token", token);
            return ResponseEntity.ok(fallback);

        } catch (AuthenticationException e) {
            return ResponseEntity.status(401).body("Credenciais inválidas");
        }
    }

    /** Login com o Google: recebe o "credential" que o botão do Google entregou ao front. */
    @PostMapping("/google")
    public ResponseEntity<?> google(@RequestBody Map<String, String> corpo) {
        try {
            Jogador j = googleAuthService.entrar(corpo.get("credential"));
            return ResponseEntity.ok(respostaDeLogin(j, jwtUtil.gerarToken(j.getEmail())));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(503).body(Map.of("erro", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(401).body(Map.of("erro", e.getMessage()));
        }
    }

    /** Diz ao front se o botão do Google deve aparecer (só quando o client id está configurado). */
    @GetMapping("/google/configurado")
    public Map<String, Boolean> googleConfigurado() {
        return Map.of("configurado", googleAuthService.configurado());
    }

    /** Mesmo formato de resposta pros dois logins (e-mail/senha e Google). */
    private Map<String, Object> respostaDeLogin(Jogador j, String token) {
        Map<String, Object> response = new HashMap<>();
        response.put("token", token);
        response.put("id", j.getId());
        response.put("nomePlayer", j.getNomePlayer());
        response.put("email", j.getEmail());
        response.put("nivelAtual", j.getNivelAtual());
        response.put("xpPlayer", j.getXpPlayer());
        response.put("vidasJogador", j.getVidasJogador());
        response.put("xpNivelAtual", CurvaNivel.xpParaNivel(j.getNivelAtual()));
        response.put("xpProximoNivel", CurvaNivel.xpParaNivel(j.getNivelAtual() + 1));
        response.put("avatar", j.getAvatar());
        return response;
    }
}
