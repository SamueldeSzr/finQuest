package com.finquest.api.model;

import jakarta.persistence.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.util.Date;

@Data
@Entity
@Table(name = "transacoes")
public class Transacao {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private double valor;

    @NotBlank
    private String tipo;

    @NotBlank
    private String descricao;

    @NotNull
    private Date data;

    // Não vai na resposta: o extrato é sempre do próprio jogador, repetir e-mail/endereço em cada linha é desperdício
    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "jogador_id")
    private Jogador jogador;
}
