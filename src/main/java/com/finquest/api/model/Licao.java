package com.finquest.api.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Document(collection = "licoes")
public class Licao {

    @Id
    private Long id;

    @NotBlank(message = "O título é obrigatório")
    private String titulo;
    private String conteudo;

    @NotNull(message = "A ordem no nível é obrigatória")
    private Integer ordemNoNivel;

    @NotNull(message = "O ID do nível é obrigatório")
    private Long nivelId;

    // Recompensa paga na PRIMEIRA vez que o jogador conclui a lição.
    // Os nomes batem com o que a tela Trilhas já lê (l.xpRecompensa, l.moedaRecompensa).
    private Integer xpRecompensa = 100;
    private Integer moedaRecompensa = 25;
}