package com.finquest.api.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Document(collection = "progressos")
public class Progresso {

    @Id
    private Long id;

    @NotNull(message = "O ID do jogador é obrigatório")
    private Long jogadorId;

    @NotNull(message = "O ID da lição é obrigatório")
    private Long licaoId;

    private boolean concluida = false;

    private Integer pontuacao; // opcional: nota/score do jogador na lição

    private LocalDateTime dataConclusao;

    // Método auxiliar para marcar como concluída agora
    public void marcarConcluida() {
        this.concluida = true;
        this.dataConclusao = LocalDateTime.now();
    }
}
