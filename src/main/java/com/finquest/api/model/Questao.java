package com.finquest.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

import jakarta.validation.constraints.AssertTrue;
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

    public static final String ESCOLHA = "escolha";   // múltipla escolha, A a D (o tipo de sempre)
    public static final String GOLPE = "golpe";       // "golpe ou não?": cada item (A a D) é uma mensagem; gabarito tipo "GSSG"
    public static final String ORDENAR = "ordenar";   // pôr os itens (A a D) em ordem; gabarito = letras na ordem certa, tipo "CADB"
    public static final String CALCULAR = "calcular"; // digita um número; gabarito = o número ("1210" ou "12.5")

    /** escolha (padrão), golpe, ordenar ou calcular. Linha antiga no banco (null) conta como escolha. */
    private String tipo = ESCOLHA;

    /**
     * Extras públicos do tipo, em JSON. Não entregam o gabarito.
     * ordenar: {"topo": "Mais cara", "base": "Mais barata"}; calcular: {"prefixo": "R$", "sufixo": "", "tolerancia": 1}.
     */
    @Column(columnDefinition = "TEXT")
    private String dados;

    @NotBlank(message = "O enunciado é obrigatório")
    @Column(columnDefinition = "TEXT")
    private String enunciado;

    // escolha: as alternativas. golpe: as mensagens. ordenar: os itens a ordenar. calcular: não usa.
    // São varchar(255) no banco de produção (o ddl-auto=update não aumenta coluna): cada item até 255 letras.
    private String alternativaA;

    private String alternativaB;

    private String alternativaC;

    private String alternativaD;

    // Gabarito: a API aceita no cadastro (admin), mas nunca devolve. Quem confere é o back, em POST /questoes/{id}/conferir.
    @NotBlank(message = "A resposta correta é obrigatória")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String respostaCorreta; // escolha: "A" a "D". golpe: "GSSG". ordenar: "CADB". calcular: "1210".

    // golpe e ordenar: explicação de cada item (A a D). calcular: a conta resolvida fica na explicacaoA.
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

    public String getTipo() {
        return tipo == null || tipo.isBlank() ? ESCOLHA : tipo.trim().toLowerCase();
    }

    /** Itens preenchidos, na ordem A, B, C, D (alternativas, mensagens ou itens a ordenar) */
    @JsonIgnore
    public java.util.List<String> getItens() {
        return java.util.stream.Stream.of(alternativaA, alternativaB, alternativaC, alternativaD)
                .filter(x -> x != null && !x.isBlank()).toList();
    }

    /** Cadastro pelo admin: cada tipo pede o que precisa (escolha e golpe precisam de 2 itens; ordenar, de 3). */
    @JsonIgnore
    @AssertTrue(message = "Questão incompleta para o tipo informado")
    public boolean isCompleta() {
        int n = getItens().size();
        return switch (getTipo()) {
            case ESCOLHA, GOLPE -> n >= 2;
            case ORDENAR -> n >= 3;
            case CALCULAR -> true;
            default -> false;
        };
    }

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
