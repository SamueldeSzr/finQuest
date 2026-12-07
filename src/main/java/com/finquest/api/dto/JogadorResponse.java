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
        String cep,
        String logradouro,
        String numero,
        String complemento,
        String bairro,
        String cidade,
        String estado,
        int xpNivelAtual,    // XP total em que o nível atual começou
        int xpProximoNivel,  // XP total pra chegar ao próximo nível (barra de progresso)
        Integer avatar       // 1 a 8, ou null se ainda não escolheu
) {
    public static JogadorResponse de(Jogador j) {
        return new JogadorResponse(j.getId(), j.getNomePlayer(), j.getEmail(),
                j.getNivelAtual(), j.getXpPlayer(), j.getVidasJogador(),
                j.getCep(), j.getLogradouro(), j.getNumero(),
                j.getComplemento(), j.getBairro(), j.getCidade(), j.getEstado(),
                CurvaNivel.xpParaNivel(j.getNivelAtual()), CurvaNivel.xpParaNivel(j.getNivelAtual() + 1),
                j.getAvatar());
    }
}
