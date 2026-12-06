package com.finquest.api.model;

import jakarta.persistence.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Missão do catálogo: igual pra todos os jogadores, cadastrada pelo grupo (POST /missoes).
 * Exemplo: { titulo: "Maratona", periodo: "DIARIA", evento: "CONCLUIR_LICAO", meta: 3, ... }
 *
 * periodo: DIARIA (zera todo dia) ou SEMANAL (zera toda segunda-feira)
 * evento:  o que conta pra missão
 *   CONCLUIR_LICAO   -> cada lição concluída
 *   ACERTAR_QUESTAO  -> cada questão certa (vem da pontuação ao concluir a lição)
 *   LICAO_SEM_ERROS  -> cada lição concluída sem errar
 *   INVESTIR         -> cada investimento no simulador (quando o simulador existir)
 */
@Data
@Entity
@Table(name = "missoes")
public class Missao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String titulo;

    @Column(columnDefinition = "TEXT")

    private String descricao;

    @NotBlank
    private String periodo;

    @NotBlank
    private String evento;

    @NotNull
    private Integer meta;

    private Integer xpRecompensa = 0;
    private Integer moedaRecompensa = 0;

    private boolean ativa = true;
}
