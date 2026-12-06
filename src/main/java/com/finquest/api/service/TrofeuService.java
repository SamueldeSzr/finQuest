package com.finquest.api.service;

import com.finquest.api.model.Conquista;
import com.finquest.api.repository.ConquistaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Troféus automáticos do FinQuest.
 *
 * O catálogo usa os MESMOS títulos da tela de Conquistas do front (conquistas.ts), porque o front
 * decide o que está desbloqueado comparando o título. Os dois últimos (primeira_meta e primeiro_lucro)
 * foram combinados em 06/12 e ainda precisam entrar no catálogo do front.
 *
 * Cada service chama conceder(...) no momento do marco; aqui só se garante que ninguém ganha o
 * mesmo troféu duas vezes e que o XP do troféu é pago.
 */
@Service
public class TrofeuService {

    public record Trofeu(String codigo, String titulo, String descricao, String icone, int xp) {}

    public static final Map<String, Trofeu> CATALOGO = new LinkedHashMap<>();

    private static void add(String codigo, String titulo, String descricao, String icone, int xp) {
        CATALOGO.put(codigo, new Trofeu(codigo, titulo, descricao, icone, xp));
    }

    static {
        add("primeira_licao",    "Primeiros Passos",     "Concluiu a primeira lição.",                    "estrela", 50);
        add("cinco_licoes",      "Em Ritmo de Aprendiz", "Concluiu 5 lições no total.",                   "livro",   100);
        add("dez_licoes",        "Estudante Dedicado",   "Concluiu 10 lições no total.",                  "livro",   200);
        add("nivel_2",           "Subindo de Nível",     "Chegou ao nível 2.",                            "raio",    150);
        add("nivel_5",           "Meio Caminho",         "Chegou ao nível 5.",                            "raio",    300);
        add("sem_erros",         "Resposta Perfeita",    "Concluiu uma lição sem errar nenhuma questão.", "alvo",    200);
        add("serie_3",           "Chama Acesa",          "Estudou 3 dias seguidos.",                      "fogo",    100);
        add("serie_7",           "Semana de Fogo",       "Manteve uma ofensiva de 7 dias.",               "fogo",    300);
        add("xp_500",            "Acumulador de XP",     "Chegou a 500 XP no total.",                     "moeda",   100);
        add("xp_1000",           "Mestre das Finanças",  "Chegou a 1000 XP no total.",                    "trofeu",  200);
        add("simulado_1",        "Primeiro Teste",       "Completou o primeiro simulado.",                "escudo",  150);
        add("simulado_perfeito", "Nota Máxima",          "Tirou 100% num simulado.",                      "trofeu",  400);
        add("primeira_meta",     "Meta Batida",          "Atingiu a primeira meta financeira.",           "alvo",    150);
        add("primeiro_lucro",    "Primeiro Lucro",       "Teve o primeiro lucro no simulador.",           "moeda",   150);
    }

    @Autowired
    private ConquistaRepository conquistaRepository;

    // @Lazy quebra o ciclo: JogadorService chama TrofeuService (troféu de nível) e TrofeuService paga XP pelo JogadorService
    @Autowired
    @Lazy
    private JogadorService jogadorService;

    /** Dá o troféu se o jogador ainda não tem. Devolve true se acabou de ganhar. */
    public boolean conceder(Long jogadorId, String codigo) {
        Trofeu t = CATALOGO.get(codigo);
        if (t == null) throw new IllegalArgumentException("Troféu desconhecido: " + codigo);
        if (conquistaRepository.existsByJogadorIdAndCodigo(jogadorId, codigo)) return false;

        Conquista c = new Conquista();
        c.setCodigo(t.codigo());
        c.setTitulo(t.titulo());
        c.setDescricao(t.descricao());
        c.setIcone(t.icone());
        c.setXpRecompensa(t.xp());
        c.setJogadorId(jogadorId);
        c.setDataObtida(LocalDateTime.now());
        conquistaRepository.save(c); // salva ANTES de pagar o XP, pra a checagem acima já enxergar

        if (t.xp() > 0) jogadorService.darXp(jogadorId, t.xp());
        return true;
    }

    /** Catálogo inteiro com a marcação de quais o jogador já tem (pra desenhar os bloqueados). */
    public List<Map<String, Object>> catalogoDoJogador(Long jogadorId) {
        Map<String, Conquista> obtidas = new HashMap<>();
        for (Conquista c : conquistaRepository.findByJogadorId(jogadorId)) {
            if (c.getCodigo() != null) obtidas.put(c.getCodigo(), c);
        }
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Trofeu t : CATALOGO.values()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("codigo", t.codigo());
            item.put("titulo", t.titulo());
            item.put("descricao", t.descricao());
            item.put("icone", t.icone());
            item.put("xpRecompensa", t.xp());
            item.put("obtido", obtidas.containsKey(t.codigo()));
            item.put("dataObtida", obtidas.containsKey(t.codigo()) ? obtidas.get(t.codigo()).getDataObtida() : null);
            lista.add(item);
        }
        return lista;
    }
}
