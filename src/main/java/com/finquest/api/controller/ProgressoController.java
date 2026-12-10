package com.finquest.api.controller;

import com.finquest.api.model.Progresso;
import com.finquest.api.service.ProgressoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/progresso")
public class ProgressoController {

    @Autowired
    private ProgressoService progressoService;

    // Endpoint para marcar lição como concluída
    @PostMapping("/concluir")
    public ResponseEntity<?> concluirLicao(@RequestBody Map<String, Object> payload) {
        // Espera JSON com { "jogadorId": 1, "licaoId": 5 }. "pontuacao" ainda pode vir (front antigo), mas é ignorada:
        // os acertos são contados no back, pelas respostas dadas em POST /questoes/{id}/conferir.
        Long jogadorId = Long.valueOf(payload.get("jogadorId").toString());
        Long licaoId = Long.valueOf(payload.get("licaoId").toString());
        try {
            // Devolve o progresso + o que o jogador ganhou (xpGanho, moedasGanhas, ofensivaAtual, moedas...)
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(progressoService.concluirComRecompensa(jogadorId, licaoId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("erro", e.getMessage()));
        }
    }

    // Verificar se uma lição foi concluída
    @GetMapping("/verificar")
    public ResponseEntity<Boolean> verificarConclusao(@RequestParam Long jogadorId, @RequestParam Long licaoId) {
        boolean concluida = progressoService.isLicaoConcluida(jogadorId, licaoId);
        return ResponseEntity.ok(concluida);
    }

    // Listar todo o progresso de um jogador
    @GetMapping("/jogador/{jogadorId}")
    public ResponseEntity<List<Progresso>> listarProgressoPorJogador(@PathVariable Long jogadorId) {
        List<Progresso> progressos = progressoService.listarProgressoPorJogador(jogadorId);
        return ResponseEntity.ok(progressos);
    }

    // Buscar progresso específico de uma lição para um jogador
    @GetMapping("/jogador/{jogadorId}/licao/{licaoId}")
    public ResponseEntity<Progresso> buscarProgresso(@PathVariable Long jogadorId, @PathVariable Long licaoId) {
        return progressoService.buscarPorJogadorELicao(jogadorId, licaoId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // (Opcional) Deletar um registro de progresso
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable Long id) {
        progressoService.deletar(id);
        return ResponseEntity.noContent().build();
    }
}