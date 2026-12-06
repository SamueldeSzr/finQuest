package com.finquest.api.controller;

import com.finquest.api.service.OfensivaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * GET /jogadores/{id}/ofensiva -> { ofensivaAtual, maiorOfensiva, feitaHoje, diasParaBonus }
 * A ofensiva sobe sozinha quando o front chama POST /progresso/concluir.
 */
@RestController
@RequestMapping("/jogadores/{id}/ofensiva")
public class OfensivaController {

    @Autowired
    private OfensivaService ofensivaService;

    @GetMapping
    public ResponseEntity<?> estado(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(ofensivaService.estado(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", e.getMessage()));
        }
    }
}
