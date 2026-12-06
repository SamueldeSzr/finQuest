package com.finquest.api.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DBRef;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Date;

@Data
@Document(collection = "transacoes")
public class Transacao {
    @Id
    private Long id;

    private double valor;

    @NotBlank
    private String tipo;

    @NotBlank
    private String descricao;

    @NotNull
    private Date data;

    @DBRef
    private Jogador jogador;
}
