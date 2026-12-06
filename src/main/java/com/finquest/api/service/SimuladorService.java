package com.finquest.api.service;

import com.finquest.api.model.Ativo;
import com.finquest.api.model.Jogador;
import com.finquest.api.model.Posicao;
import com.finquest.api.repository.AtivoRepository;
import com.finquest.api.repository.PosicaoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Simulador de investimentos (combinado em 06/12).
 * O jogador investe as MOEDAS que ganhou no app em ativos atrelados a preços reais.
 * 1 moeda vale R$ 1,00 na conta das cotas. Se o ativo real cai, a aplicação do jogador cai junto.
 *
 * Investir: moedas saem da carteira → viram cotas (moedas ÷ preço do dia).
 * Resgatar: cotas voltam a ser moedas pelo preço atual → lucro ou prejuízo de verdade na carteira.
 */
@Service
public class SimuladorService {

    public static final String AVISO = "O FinQuest é um jogo educativo. Nada aqui é recomendação de investimento. "
            + "Os preços acompanham o mercado real, mas as moedas são fictícias e não valem dinheiro.";
    public static final double MINIMO = 1.0;

    @Autowired private AtivoRepository ativoRepository;
    @Autowired private PosicaoRepository posicaoRepository;
    @Autowired private JogadorService jogadorService;
    @Autowired private CarteiraService carteiraService;
    @Autowired private TransacaoService transacaoService;
    @Autowired private TrofeuService trofeuService;
    @Autowired private MissaoService missaoService;

    private Ativo ativoDisponivel(String codigo) {
        Ativo a = ativoRepository.findByCodigo(codigo == null ? "" : codigo.toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Ativo não encontrado: " + codigo));
        if (!a.isDisponivel() || a.getPrecoAtual() == null || a.getPrecoAtual() <= 0) {
            throw new IllegalStateException("Ativo sem cotação no momento: " + a.getCodigo());
        }
        return a;
    }

    private Jogador jogador(Long jogadorId) {
        return jogadorService.buscarPorId(jogadorId)
                .orElseThrow(() -> new IllegalArgumentException("Jogador não encontrado"));
    }

    private static double arred(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    public List<Ativo> catalogo(String tipo) {
        List<Ativo> lista = tipo == null || tipo.isBlank()
                ? ativoRepository.findAll()
                : ativoRepository.findByTipo(tipo.toUpperCase());
        lista.sort(Comparator.comparing(Ativo::getTipo).thenComparing(Ativo::getCodigo));
        return lista;
    }

    public Map<String, Object> investir(Long jogadorId, String codigo, double moedas) {
        if (moedas < MINIMO) throw new IllegalStateException("O mínimo pra investir é " + (int) MINIMO + " moeda.");
        Jogador j = jogador(jogadorId);
        Ativo a = ativoDisponivel(codigo);
        try {
            carteiraService.debitarCredito(j, moedas);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Moedas insuficientes na carteira.");
        }
        Posicao p = posicaoRepository.findByJogadorIdAndCodigo(jogadorId, a.getCodigo()).orElseGet(() -> {
            Posicao nova = new Posicao();
            nova.setJogadorId(jogadorId);
            nova.setCodigo(a.getCodigo());
            nova.setPrimeiraCompra(LocalDateTime.now());
            return nova;
        });
        double cotas = moedas / a.getPrecoAtual();
        p.setCotas(p.getCotas() + cotas);
        p.setCustoTotal(p.getCustoTotal() + moedas);
        posicaoRepository.save(p);
        transacaoService.registrar(j, moedas, "INVESTIMENTO", "Investiu em " + a.getCodigo());
        List<String> missoes = missaoService.registrarEvento(jogadorId, "INVESTIR", 1);

        Map<String, Object> r = carteiraDeInvestimentos(jogadorId);
        r.put("operacao", Map.of("tipo", "INVESTIMENTO", "codigo", a.getCodigo(), "moedas", arred(moedas),
                "cotas", cotas, "preco", a.getPrecoAtual()));
        r.put("missoesCumpridas", missoes);
        return r;
    }

    /** moedas == null resgata tudo daquele ativo. */
    public Map<String, Object> resgatar(Long jogadorId, String codigo, Double moedas) {
        Jogador j = jogador(jogadorId);
        Ativo a = ativoDisponivel(codigo);
        Posicao p = posicaoRepository.findByJogadorIdAndCodigo(jogadorId, a.getCodigo())
                .orElseThrow(() -> new IllegalStateException("Você não tem aplicação em " + a.getCodigo()));

        double valorAtual = p.getCotas() * a.getPrecoAtual();
        double valor = moedas == null ? valorAtual : moedas;
        if (valor <= 0) throw new IllegalStateException("Valor de resgate inválido.");
        if (valor > valorAtual + 0.005) {
            throw new IllegalStateException("Você só tem " + arred(valorAtual) + " moedas em " + a.getCodigo() + ".");
        }
        double fracao = Math.min(1.0, valor / valorAtual);
        double custoBaixado = p.getCustoTotal() * fracao;
        double lucro = valor - custoBaixado;

        if (fracao >= 0.9999) {
            posicaoRepository.delete(p);
        } else {
            p.setCotas(p.getCotas() * (1 - fracao));
            p.setCustoTotal(p.getCustoTotal() - custoBaixado);
            posicaoRepository.save(p);
        }
        carteiraService.adicionarCredito(j, valor);
        transacaoService.registrar(j, valor, "RESGATE", "Resgatou de " + a.getCodigo()
                + (lucro >= 0 ? " (lucro " : " (prejuízo ") + arred(Math.abs(lucro)) + ")");

        List<String> trofeus = new ArrayList<>();
        if (lucro > 0.005 && trofeuService.conceder(jogadorId, "primeiro_lucro")) trofeus.add("primeiro_lucro");

        Map<String, Object> r = carteiraDeInvestimentos(jogadorId);
        r.put("operacao", Map.of("tipo", "RESGATE", "codigo", a.getCodigo(), "moedas", arred(valor),
                "lucro", arred(lucro)));
        r.put("trofeusNovos", trofeus);
        return r;
    }

    /** Valor atual de tudo que o jogador tem aplicado (usado pelo ranking). */
    public double valorInvestido(Long jogadorId) {
        double total = 0;
        for (Posicao p : posicaoRepository.findByJogadorId(jogadorId)) {
            Ativo a = ativoRepository.findByCodigo(p.getCodigo()).orElse(null);
            if (a != null && a.getPrecoAtual() != null) total += p.getCotas() * a.getPrecoAtual();
        }
        return total;
    }

    public Map<String, Object> carteiraDeInvestimentos(Long jogadorId) {
        Jogador j = jogador(jogadorId);
        List<Map<String, Object>> posicoes = new ArrayList<>();
        double totalAtual = 0, totalCusto = 0;
        for (Posicao p : posicaoRepository.findByJogadorId(jogadorId)) {
            Ativo a = ativoRepository.findByCodigo(p.getCodigo()).orElse(null);
            if (a == null) continue;
            double preco = a.getPrecoAtual() == null ? 0 : a.getPrecoAtual();
            double atual = p.getCotas() * preco;
            double lucro = atual - p.getCustoTotal();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("codigo", a.getCodigo());
            item.put("nome", a.getNome());
            item.put("tipo", a.getTipo());
            item.put("cotas", p.getCotas());
            item.put("precoAtual", preco);
            item.put("investido", arred(p.getCustoTotal()));
            item.put("valorAtual", arred(atual));
            item.put("lucro", arred(lucro));
            item.put("lucroPercentual", p.getCustoTotal() > 0 ? arred(lucro / p.getCustoTotal() * 100) : 0.0);
            posicoes.add(item);
            totalAtual += atual;
            totalCusto += p.getCustoTotal();
        }
        double livres = carteiraService.buscarPorJogador(j).getCreditosTotais();
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("moedasLivres", arred(livres));
        r.put("totalInvestido", arred(totalCusto));
        r.put("valorAtualInvestido", arred(totalAtual));
        r.put("lucroTotal", arred(totalAtual - totalCusto));
        r.put("patrimonio", arred(livres + totalAtual));
        r.put("posicoes", posicoes);
        r.put("aviso", AVISO);
        return r;
    }
}
