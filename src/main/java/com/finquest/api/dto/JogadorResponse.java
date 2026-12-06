package com.finquest.api.dto;

import com.finquest.api.model.Jogador;
import com.finquest.api.service.CurvaNivel;

public record JogadorResponse(
        Long id,
        String nomePlayer,
        String email,
        int nivelAtual,
        int xpPlayer,
        int vidasJogador,
        int xpNivelAtual,    // XP total em que o nível atual começou
        int xpProximoNivel   // XP total pra chegar ao próximo nível (barra de progresso)
) {
    public static JogadorResponse de(Jogador j) {
        return new JogadorResponse(j.getId(), j.getNomePlayer(), j.getEmail(),
                j.getNivelAtual(), j.getXpPlayer(), j.getVidasJogador(),
                CurvaNivel.xpParaNivel(j.getNivelAtual()), CurvaNivel.xpParaNivel(j.getNivelAtual() + 1));
    }
}
