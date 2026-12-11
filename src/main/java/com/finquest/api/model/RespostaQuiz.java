package com.finquest.api.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Resposta do jogador a uma questão na tentativa atual da lição, gravada por POST /questoes/{id}/conferir.
 * Ao concluir a lição, o back conta os acertos daqui (antes o número vinha do navegador e dava pra inventar)
 * e apaga as respostas daquela lição: a próxima tentativa começa do zero.
 * Uma linha por jogador e questão: responder de novo a mesma questão troca a resposta anterior.
 * Exceção: a rodada de revisão do fim da lição (questões erradas voltam). Aí o erro continua contando
 * na pontuação e só marca "corrigida" quando o jogador acerta. A lição só conclui com todas corrigidas.
 */
@Data
@Entity
@Table(name = "respostas_quiz",
       uniqueConstraints = @UniqueConstraint(columnNames = {"jogador_id", "questao_id"}))
public class RespostaQuiz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "jogador_id", nullable = false)
    private Long jogadorId;

    @Column(nullable = false)
    private Long licaoId;

    @Column(name = "questao_id", nullable = false)
    private Long questaoId;

    private boolean correta;

    /** Errou na primeira vez e acertou na revisão do fim da lição. Boolean (não boolean) pra coluna nova aceitar as linhas antigas. */
    private Boolean corrigida;

    public boolean isCorrigida() {
        return Boolean.TRUE.equals(corrigida);
    }

    private LocalDateTime respondidaEm;
}
