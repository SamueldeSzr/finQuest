package com.finquest.api.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Document(collection = "conquistas")
public class Conquista {

    @Id
    private Long id;

    // Identificador fixo do troféu no catálogo (ex.: "primeira_licao"). Impede ganhar o mesmo troféu 2 vezes.
    private String codigo;

    @NotBlank(message = "O título é obrigatório")
    private String titulo;
    private String descricao;

    private String icone;

    private Integer xpRecompensa = 0;

    @NotNull(message = "O ID do jogador é obrigatório")
    private Long jogadorId;

    private LocalDateTime dataObtida = LocalDateTime.now();
}
