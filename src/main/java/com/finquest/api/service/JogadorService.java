package com.finquest.api.service;

import com.finquest.api.model.Jogador;
import com.finquest.api.repository.JogadorRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class JogadorService {

    @Autowired
    private JdbcTemplate jdbc;


    @Autowired
    private JogadorRepository jogadorRepository;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private VidaService vidaService;

    @Autowired
    private TrofeuService trofeuService;

    public Jogador cadastrar(Jogador jogador) {
        jogador.setSenha(passwordEncoder.encode(jogador.getSenha()));
        return jogadorRepository.save(jogador);
    }

    public List<Jogador> listarTodos() {
        return jogadorRepository.findAll();
    }

    public Optional<Jogador> buscarPorId(Long id) {
        return jogadorRepository.findById(id).map(vidaService::recarregar);
    }

    public Optional<Jogador> buscarPorEmail(String email) {
        return jogadorRepository.findByEmail(email).map(vidaService::recarregar);
    }

    /**
     * Exclui a conta e TUDO o que é do jogador (pedido de exclusão da Política de Privacidade).
     * Apaga primeiro as tabelas que apontam pro jogador (coluna jogador_id) e por último o jogador.
     * @Transactional: ou apaga tudo, ou não apaga nada.
     */
    @Transactional
    public void deletar(Long id) {
        for (String tabela : List.of("transacoes", "carteiras", "progressos", "objetivos",
                "conquistas", "posicoes", "progresso_missoes", "operacoes_investimento", "respostas_quiz")) {
            jdbc.update("DELETE FROM " + tabela + " WHERE jogador_id = ?", id);
        }
        jogadorRepository.deleteById(id);
    }

    /** Troca o avatar pixel do jogador (1 a 8). Fora disso: IllegalArgumentException (vira 400). */
    public Optional<Jogador> trocarAvatar(Long id, Integer avatar) {
        if (avatar == null || avatar < 1 || avatar > 8) {
            throw new IllegalArgumentException("Avatar tem que ser de 1 a 8");
        }
        return jogadorRepository.findById(id).map(j -> {
            j.setAvatar(avatar);
            return jogadorRepository.save(j);
        });
    }

    public Jogador darXp(Long jogadorId, int xp) {
        Jogador jogador = jogadorRepository.findById(jogadorId)
                .orElseThrow(() -> new RuntimeException("Jogador não encontrado"));

        jogador.setXpPlayer(jogador.getXpPlayer() + xp);
        verificarNivel(jogador);
        jogadorRepository.save(jogador);

        verificarTrofeusDeProgresso(jogador);
        // Relê do banco: o XP dos troféus pode ter mudado o jogador
        return jogadorRepository.findById(jogadorId).orElse(jogador);
    }

    private void verificarTrofeusDeProgresso(Jogador jogador) {
        Long id = jogador.getId();
        if (jogador.getNivelAtual() >= 2) trofeuService.conceder(id, "nivel_2");
        if (jogador.getNivelAtual() >= 5) trofeuService.conceder(id, "nivel_5");
        if (jogador.getXpPlayer() >= 500) trofeuService.conceder(id, "xp_500");
        if (jogador.getXpPlayer() >= 1000) trofeuService.conceder(id, "xp_1000");
    }

    // O nível sai direto do XP total pela curva crescente (ver CurvaNivel)
    private void verificarNivel(Jogador jogador) {
        jogador.setNivelAtual(CurvaNivel.nivelPorXp(jogador.getXpPlayer()));
    }
}