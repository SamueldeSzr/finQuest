package com.finquest.api.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Entity
@Table(name = "questoes")
public class Questao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "O enunciado é obrigatório")
    @Column(columnDefinition = "TEXT")
    private String enunciado;

    @NotBlank(message = "A alternativa A é obrigatória")
    private String alternativaA;

    @NotBlank(message = "A alternativa B é obrigatória")
    private String alternativaB;

    private String alternativaC;

    private String alternativaD;

    // Gabarito: a API aceita no cadastro (admin), mas nunca devolve. Quem confere é o back, em POST /questoes/{id}/conferir.
    @NotBlank(message = "A resposta correta é obrigatória")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String respostaCorreta; // "A", "B", "C" ou "D"

    // Explicação de cada alternativa: por que a certa está certa e por que cada errada está errada.
    // Também não sai nas listagens (a da certa entregaria o gabarito): vem só na resposta de POST /questoes/{id}/conferir.
    @Column(columnDefinition = "TEXT")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String explicacaoA;

    @Column(columnDefinition = "TEXT")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String explicacaoB;

    @Column(columnDefinition = "TEXT")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String explicacaoC;

    @Column(columnDefinition = "TEXT")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String explicacaoD;

    @NotNull(message = "O ID da lição é obrigatório")
    private Long licaoId;

    private Integer xpRecompensa = 10;

    /** Explicação da alternativa ("A" a "D"); null se a questão não tem. */
    public String explicacaoDe(String letra) {
        if (letra == null) return null;
        return switch (letra.trim().toUpperCase()) {
            case "A" -> explicacaoA;
            case "B" -> explicacaoB;
            case "C" -> explicacaoC;
            case "D" -> explicacaoD;
            default -> null;
        };
    }
}
