package com.finquest.api.controller;

import com.finquest.api.dto.JogadorResponse;
import com.finquest.api.model.Jogador;
import com.finquest.api.service.JogadorService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/jogadores")
public class JogadorController {

    @Autowired
    private JogadorService jogadorService;

    @PostMapping("/cadastrar")
    public ResponseEntity<JogadorResponse> cadastrar(@RequestBody @Valid Jogador jogador) {
        Jogador novo = jogadorService.cadastrar(jogador);
        JogadorResponse response = JogadorResponse.de(novo);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<JogadorResponse>> listarTodos() {
        List<Jogador> jogadores = jogadorService.listarTodos();
        List<JogadorResponse> response = jogadores.stream()
                .map(j -> JogadorResponse.de(j))
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<JogadorResponse> buscarPorId(@PathVariable Long id) {
        return jogadorService.buscarPorId(id)
                .map(j -> JogadorResponse.de(j))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/xp")
    public ResponseEntity<JogadorResponse> darXp(@PathVariable Long id, @RequestParam int quantidade) {
        try {
            Jogador atualizado = jogadorService.darXp(id, quantidade);
            JogadorResponse response = JogadorResponse.de(atualizado);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable long id) {
        jogadorService.deletar(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/xp")
    public ResponseEntity<Jogador> darXp(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        return ResponseEntity.ok(jogadorService.darXp(id, body.get("xp")));
    }
}