package com.finquest.api.controller;

import com.finquest.api.service.RankingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * GET /ranking?limite=10           -> top N por patrimônio (padrão 10)
 * GET /ranking/jogador/{jogadorId} -> posição do jogador e total de jogadores
 */
@RestController
@RequestMapping("/ranking")
public class RankingController {

    @Autowired
    private RankingService rankingService;

    @GetMapping
    public ResponseEntity<?> top(@RequestParam(defaultValue = "10") int limite) {
        return ResponseEntity.ok(rankingService.top(limite));
    }

    @GetMapping("/jogador/{jogadorId}")
    public ResponseEntity<?> doJogador(@PathVariable Long jogadorId) {
        try {
            return ResponseEntity.ok(rankingService.doJogador(jogadorId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", e.getMessage()));
        }
    }
}
