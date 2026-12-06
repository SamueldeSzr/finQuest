package com.finquest.api.model;

import jakarta.persistence.*;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Quanto um jogador avançou numa missão DENTRO de um período.
 * chavePeriodo identifica o período: "2026-12-06" (diária) ou "2026-W49" (semanal).
 * Quando o dia/semana vira, a chave muda e o progresso começa do zero num documento novo,
 * sem precisar de tarefa agendada pra "zerar" nada.
 */
@Data
@Entity
@Table(name = "progresso_missoes")
public class ProgressoMissao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long jogadorId;
    private Long missaoId;
    private String chavePeriodo;

    private int progresso = 0;
    private boolean concluida = false;
    private LocalDateTime dataConclusao;
}
