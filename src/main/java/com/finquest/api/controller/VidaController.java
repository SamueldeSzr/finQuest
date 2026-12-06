package com.finquest.api.controller;

import com.finquest.api.service.VidaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.function.Supplier;

/**
 * GET  /jogadores/{id}/vidas          -> estado das vidas (quantas, máximo, segundos até a próxima)
 * POST /jogadores/{id}/vidas/perder   -> tira 1 vida (chamar quando o jogador erra uma questão)
 * POST /jogadores/{id}/vidas/comprar  -> troca 50 moedas por 1 vida
 */
@RestController
@RequestMapping("/jogadores/{id}/vidas")
public class VidaController {

    @Autowired
    private VidaService vidaService;

    @GetMapping
    public ResponseEntity<?> estado(@PathVariable Long id) {
        return responder(() -> vidaService.estado(vidaService.buscar(id)));
    }

    @PostMapping("/perder")
    public ResponseEntity<?> perder(@PathVariable Long id) {
        return responder(() -> vidaService.estado(vidaService.perderVida(id)));
    }

    @PostMapping("/comprar")
    public ResponseEntity<?> comprar(@PathVariable Long id) {
        return responder(() -> vidaService.estado(vidaService.comprarVida(id)));
    }

    private ResponseEntity<?> responder(Supplier<Map<String, Object>> acao) {
        try {
            return ResponseEntity.ok(acao.get());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("erro", e.getMessage()));
        }
    }
}
