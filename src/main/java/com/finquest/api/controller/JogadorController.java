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
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(novo));
    }

    @GetMapping
    public ResponseEntity<List<JogadorResponse>> listarTodos() {
        return ResponseEntity.ok(jogadorService.listarTodos().stream().map(this::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<JogadorResponse> buscarPorId(@PathVariable Long id) {
        return jogadorService.buscarPorId(id)
                .map(this::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/xp")
    public ResponseEntity<JogadorResponse> darXp(@PathVariable Long id, @RequestParam int quantidade) {
        try {
            return ResponseEntity.ok(toResponse(jogadorService.darXp(id, quantidade)));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** Troca o avatar: corpo {"avatar": 3}, de 1 a 8. Só o próprio jogador (DonoInterceptor confere o {id}). */
    @PutMapping("/{id}/avatar")
    public ResponseEntity<?> trocarAvatar(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object v = body == null ? null : body.get("avatar");
        if (!(v instanceof Integer avatar)) {
            return ResponseEntity.badRequest().body(Map.of("erro", "Avatar tem que ser um número de 1 a 8"));
        }
        try {
            return jogadorService.trocarAvatar(id, avatar)
                    .<ResponseEntity<?>>map(j -> ResponseEntity.ok(toResponse(j)))
                    .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("erro", e.getMessage()));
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

    private JogadorResponse toResponse(Jogador j) {
        return JogadorResponse.de(j);
    }
}
