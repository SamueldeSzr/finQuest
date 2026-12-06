package com.finquest.api.controller;

import com.finquest.api.model.Missao;
import com.finquest.api.service.MissaoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * POST   /missoes                    -> grupo cadastra uma missão nova
 * GET    /missoes/listar             -> catálogo inteiro (ativas e inativas)
 * GET    /missoes/jogador/{id}       -> missões ativas com o progresso do jogador hoje/nesta semana
 * DELETE /missoes/delete/{id}        -> remove uma missão
 */
@RestController
@RequestMapping("/missoes")
public class MissaoController {

    @Autowired
    private MissaoService missaoService;

    @PostMapping
    public ResponseEntity<?> cadastrar(@RequestBody @Valid Missao missao) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(missaoService.cadastrar(missao));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("erro", e.getMessage()));
        }
    }

    @GetMapping("/listar")
    public ResponseEntity<List<Missao>> listarTodas() {
        return ResponseEntity.ok(missaoService.listarTodas());
    }

    @GetMapping("/jogador/{jogadorId}")
    public ResponseEntity<?> missoesDoJogador(@PathVariable Long jogadorId) {
        return ResponseEntity.ok(missaoService.missoesDoJogador(jogadorId));
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> deletar(@PathVariable Long id) {
        missaoService.deletar(id);
        return ResponseEntity.noContent().build();
    }
}
