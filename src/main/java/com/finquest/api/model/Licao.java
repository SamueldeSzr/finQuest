package com.finquest.api.model;

import jakarta.persistence.*;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Entity
@Table(name = "licoes")
public class Licao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "O título é obrigatório")
    private String titulo;
    @Column(columnDefinition = "TEXT")
    private String conteudo;

    @NotNull(message = "A ordem no nível é obrigatória")
    private Integer ordemNoNivel;

    // Identificador fixo da lição no arquivo de conteúdo (resources/conteudo/trilhas.json).
    // Deixa a lição mudar de trilha ou de posição sem perder o id nem o progresso dos jogadores.
    private String chave;

    @NotNull(message = "O ID do nível é obrigatório")
    private Long nivelId;

    // Recompensa paga na PRIMEIRA vez que o jogador conclui a lição.
    // Os nomes batem com o que a tela Trilhas já lê (l.xpRecompensa, l.moedaRecompensa).
    private Integer xpRecompensa = 100;
    private Integer moedaRecompensa = 25;
}