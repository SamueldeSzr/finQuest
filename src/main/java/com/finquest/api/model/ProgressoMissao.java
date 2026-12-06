package com.finquest.api.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Quanto um jogador avançou numa missão DENTRO de um período.
 * chavePeriodo identifica o período: "2026-12-06" (diária) ou "2026-W49" (semanal).
 * Quando o dia/semana vira, a chave muda e o progresso começa do zero num documento novo,
 * sem precisar de tarefa agendada pra "zerar" nada.
 */
@Data
@Document(collection = "progresso_missoes")
public class ProgressoMissao {

    @Id
    private Long id;

    private Long jogadorId;
    private Long missaoId;
    private String chavePeriodo;

    private int progresso = 0;
    private boolean concluida = false;
    private LocalDateTime dataConclusao;
}
