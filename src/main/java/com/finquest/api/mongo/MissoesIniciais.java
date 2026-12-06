package com.finquest.api.mongo;

import com.finquest.api.model.Missao;
import com.finquest.api.repository.MissaoRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Na primeira vez que a API sobe com a coleção "missoes" vazia, cadastra um conjunto inicial.
 * Depois disso não mexe mais: o grupo edita/cadastra pela rota POST /missoes.
 */
@Component
public class MissoesIniciais implements CommandLineRunner {

    private final MissaoRepository missaoRepository;

    public MissoesIniciais(MissaoRepository missaoRepository) {
        this.missaoRepository = missaoRepository;
    }

    private void criar(String titulo, String descricao, String periodo, String evento,
                       int meta, int xp, int moedas, boolean ativa) {
        Missao m = new Missao();
        m.setTitulo(titulo);
        m.setDescricao(descricao);
        m.setPeriodo(periodo);
        m.setEvento(evento);
        m.setMeta(meta);
        m.setXpRecompensa(xp);
        m.setMoedaRecompensa(moedas);
        m.setAtiva(ativa);
        missaoRepository.save(m);
    }

    @Override
    public void run(String... args) {
        if (missaoRepository.count() > 0) return;

        criar("Estudo do dia",        "Conclua 1 lição hoje.",                 "DIARIA",  "CONCLUIR_LICAO",  1,  20, 10, true);
        criar("Maratona",             "Conclua 3 lições hoje.",                "DIARIA",  "CONCLUIR_LICAO",  3,  50, 30, true);
        criar("Mira certeira",        "Acerte 10 questões hoje.",              "DIARIA",  "ACERTAR_QUESTAO", 10, 30, 20, true);
        criar("Semana produtiva",     "Conclua 7 lições nesta semana.",        "SEMANAL", "CONCLUIR_LICAO",  7, 150, 80, true);
        criar("Perfeccionista",       "Conclua 3 lições sem errar nesta semana.", "SEMANAL", "LICAO_SEM_ERROS", 3, 100, 60, true);
        criar("Investidor da semana", "Faça um investimento no simulador nesta semana.", "SEMANAL", "INVESTIR", 1, 50, 30, true);
    }
}
