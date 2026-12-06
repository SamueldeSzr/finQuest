package com.finquest.api.service;

import com.finquest.api.model.Ativo;
import com.finquest.api.model.Jogador;
import com.finquest.api.model.OperacaoInvestimento;
import com.finquest.api.model.Posicao;
import com.finquest.api.repository.AtivoRepository;
import com.finquest.api.repository.OperacaoInvestimentoRepository;
import com.finquest.api.repository.PosicaoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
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
    @Autowired private OperacaoInvestimentoRepository operacaoRepository;
    @Autowired private CotacaoService cotacaoService;

    private void registrarOperacao(Long jogadorId, Ativo a, String tipo, double moedas, double cotas, double custo) {
        OperacaoInvestimento op = new OperacaoInvestimento();
        op.setJogadorId(jogadorId);
        op.setCodigo(a.getCodigo());
        op.setTipo(tipo);
        op.setMoedas(moedas);
        op.setCotas(cotas);
        op.setCusto(custo);
        op.setPreco(a.getPrecoAtual());
        op.setData(LocalDateTime.now(CotacaoService.FUSO));
        operacaoRepository.save(op);
    }

    // ── Evolução da carteira (gráfico do topo do simulador) ─────────────────

    /**
     * Quanto os investimentos do jogador valiam em cada dia do período, e quanto ele tinha colocado.
     * Valor do dia = soma de (cotas que ele tinha naquele dia × preço de fechamento do ativo naquele dia).
     * O último ponto é "agora", com o preço atual (o mesmo da carteira).
     *
     * codigo == null: todos os ativos juntos. Com codigo: só aquele ativo.
     * ganhoPeriodo: quanto o MERCADO fez o dinheiro dele mudar no período, sem contar o que ele colocou ou tirou.
     */
    public Map<String, Object> evolucao(Long jogadorId, String periodo, String codigo) {
        if (!CotacaoService.PERIODOS.contains(periodo)) throw new IllegalArgumentException("Período inválido. Use 5d, 1mo ou 3mo.");
        jogador(jogadorId);
        String filtro = codigo == null || codigo.isBlank() ? null : codigo.toUpperCase();

        List<OperacaoInvestimento> ops = new ArrayList<>(operacaoRepository.findByJogadorIdOrderByDataAsc(jogadorId));
        ops.addAll(operacoesAntigas(jogadorId, ops));
        if (filtro != null) ops.removeIf(o -> !o.getCodigo().equals(filtro));
        ops.sort(Comparator.comparing(OperacaoInvestimento::getData));

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("periodo", periodo);
        r.put("codigo", filtro);
        r.put("aviso", AVISO);
        if (ops.isEmpty()) {
            r.put("pontos", List.of());
            r.put("operacoes", List.of());
            return r;
        }

        LocalDate hoje = LocalDate.now(CotacaoService.FUSO);
        int dias = switch (periodo) { case "5d" -> 5; case "3mo" -> 91; default -> 30; };
        LocalDate primeiraOp = ops.get(0).getData().toLocalDate();
        LocalDate inicio = hoje.minusDays(dias).isAfter(primeiraOp) ? hoje.minusDays(dias) : primeiraOp;

        // Ativos que aparecem no período: tinham cotas no começo dele ou foram mexidos dentro dele
        Set<String> codigos = new LinkedHashSet<>();
        Map<String, Double> cotasAntes = new HashMap<>();
        for (OperacaoInvestimento o : ops) {
            if (o.getData().toLocalDate().isBefore(inicio)) cotasAntes.merge(o.getCodigo(), o.getCotas(), Double::sum);
            else codigos.add(o.getCodigo());
        }
        cotasAntes.forEach((c, q) -> { if (q > 1e-9) codigos.add(c); });

        Map<String, Ativo> ativos = new HashMap<>();
        Map<String, TreeMap<LocalDate, Double>> precos = new HashMap<>();
        for (String c : codigos) {
            Ativo a = ativoRepository.findByCodigo(c).orElse(null);
            if (a == null) continue;
            ativos.put(c, a);
            TreeMap<LocalDate, Double> serie = new TreeMap<>();
            try {
                for (Map<String, Object> pt : cotacaoService.historico(a, periodo)) {
                    serie.put(LocalDate.parse((String) pt.get("data")), ((Number) pt.get("preco")).doubleValue());
                }
            } catch (RuntimeException e) {
                // sem histórico (fonte fora do ar): o ativo entra com o preço de hoje em todos os dias
            }
            precos.put(c, serie);
        }

        List<Map<String, Object>> pontos = new ArrayList<>();
        for (LocalDate d = inicio; d.isBefore(hoje); d = d.plusDays(1)) {
            final LocalDate dia = d;
            double valor = 0, investido = 0;
            Map<String, Double> cotas = new HashMap<>();
            for (OperacaoInvestimento o : ops) {
                if (o.getData().toLocalDate().isAfter(dia)) break;
                cotas.merge(o.getCodigo(), o.getCotas(), Double::sum);
                investido += o.getCusto();
            }
            for (var e : cotas.entrySet()) {
                if (!ativos.containsKey(e.getKey()) || e.getValue() <= 1e-12) continue;
                valor += e.getValue() * precoNoDia(ativos.get(e.getKey()), precos.get(e.getKey()), dia);
            }
            pontos.add(pontoEvolucao(dia.toString(), valor, investido, false));
        }

        // Começou hoje: o primeiro ponto é o momento da primeira compra (valia o que ele colocou)
        if (pontos.isEmpty()) {
            OperacaoInvestimento o = ops.get(0);
            pontos.add(pontoEvolucao(o.getData().toString(), o.getCusto(), o.getCusto(), false));
        }

        double valorAgora = 0, investidoAgora = 0;
        Map<String, Double> cotasAgora = new HashMap<>();
        for (OperacaoInvestimento o : ops) {
            cotasAgora.merge(o.getCodigo(), o.getCotas(), Double::sum);
            investidoAgora += o.getCusto();
        }
        for (var e : cotasAgora.entrySet()) {
            Ativo a = ativos.get(e.getKey());
            if (a != null && a.getPrecoAtual() != null && e.getValue() > 1e-12) valorAgora += e.getValue() * a.getPrecoAtual();
        }
        pontos.add(pontoEvolucao(hoje.toString(), valorAgora, investidoAgora, true));

        // Compras e resgates dentro do período, com o ponto do gráfico em que caem
        List<Map<String, Object>> marcadas = new ArrayList<>();
        for (OperacaoInvestimento o : ops) {
            LocalDate d = o.getData().toLocalDate();
            if (d.isBefore(inicio)) continue;
            // Dia anterior a hoje: cai no ponto daquele dia. Hoje: cai no "agora", menos a compra que abre o gráfico.
            int indice = pontos.size() - 1;
            if (o == ops.get(0) && ((String) pontos.get(0).get("data")).contains("T")) indice = 0;
            else if (d.isBefore(hoje)) {
                for (int i = 0; i < pontos.size() - 1; i++) {
                    if (pontos.get(i).get("data").equals(d.toString())) { indice = i; break; }
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("data", o.getData().toString());
            m.put("codigo", o.getCodigo());
            m.put("tipo", o.getTipo());
            m.put("moedas", arred(o.getMoedas()));
            m.put("indice", indice);
            marcadas.add(m);
        }

        // Gráfico que começa na primeira compra: o ganho conta desde zero (na hora da compra valia o que ele colocou).
        // Senão: lucro no fim menos lucro no começo do período.
        Map<String, Object> ini = pontos.get(0), fim = pontos.get(pontos.size() - 1);
        double lucroInicio = inicio.equals(primeiraOp) ? 0 : (double) ini.get("valor") - (double) ini.get("investido");
        double ganho = ((double) fim.get("valor") - (double) fim.get("investido")) - lucroInicio;
        r.put("pontos", pontos);
        r.put("operacoes", marcadas);
        r.put("ganhoPeriodo", arred(ganho));
        return r;
    }

    private static Map<String, Object> pontoEvolucao(String data, double valor, double investido, boolean agora) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("data", data);
        p.put("valor", arred(valor));
        p.put("investido", arred(Math.max(0, investido)));
        if (agora) p.put("agora", true);
        return p;
    }

    /** Preço de fechamento do dia; fim de semana e feriado usam o último dia com pregão antes dele. */
    private static double precoNoDia(Ativo a, TreeMap<LocalDate, Double> serie, LocalDate dia) {
        if (serie == null || serie.isEmpty()) return a.getPrecoAtual() == null ? 0 : a.getPrecoAtual();
        var antes = serie.floorEntry(dia);
        return antes != null ? antes.getValue() : serie.firstEntry().getValue();
    }

    /**
     * Posições de antes de existir o registro de operações (até 06/12/2026): o que a posição tem e as
     * operações registradas não explicam vira uma compra na data da primeira compra. Não é salvo no banco.
     */
    private List<OperacaoInvestimento> operacoesAntigas(Long jogadorId, List<OperacaoInvestimento> registradas) {
        List<OperacaoInvestimento> extras = new ArrayList<>();
        for (Posicao p : posicaoRepository.findByJogadorId(jogadorId)) {
            double cotas = p.getCotas(), custo = p.getCustoTotal();
            for (OperacaoInvestimento o : registradas) {
                if (o.getCodigo().equals(p.getCodigo())) { cotas -= o.getCotas(); custo -= o.getCusto(); }
            }
            if (cotas <= 1e-9) continue;
            OperacaoInvestimento o = new OperacaoInvestimento();
            o.setJogadorId(jogadorId);
            o.setCodigo(p.getCodigo());
            o.setTipo("INVESTIMENTO");
            o.setCotas(cotas);
            o.setCusto(Math.max(0, custo));
            o.setMoedas(Math.max(0, custo));
            o.setData(p.getPrimeiraCompra() != null ? p.getPrimeiraCompra() : LocalDateTime.now(CotacaoService.FUSO));
            extras.add(o);
        }
        return extras;
    }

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
        registrarOperacao(jogadorId, a, "INVESTIMENTO", moedas, cotas, moedas);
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
        registrarOperacao(jogadorId, a, "RESGATE", valor, -(fracao >= 0.9999 ? p.getCotas() : p.getCotas() * fracao), -custoBaixado);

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
