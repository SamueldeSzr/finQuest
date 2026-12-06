package com.finquest.api.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DBRef;
import lombok.Data;

@Data
@Document(collection = "carteiras")
public class Carteira {
    @Id
    private Long id;

    private double creditosGanhos = 0.0;
    private double creditosGastos = 0.0;
    private double creditosTotais = 0.0;

    @DBRef
    private Jogador jogador;
}
