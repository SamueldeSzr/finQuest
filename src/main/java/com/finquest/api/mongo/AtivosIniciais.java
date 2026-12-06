package com.finquest.api.mongo;

import com.finquest.api.model.Ativo;
import com.finquest.api.repository.AtivoRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Catálogo do simulador (combinado em 06/12): ~20 ações, ~10 FIIs, renda fixa (Selic, CDB, LCI, LCA),
 * fundos de índice (ETFs) e cripto. Cadastra só os códigos que ainda não existem, então dá pra
 * acrescentar ativos aqui depois sem duplicar nada. Os preços vêm do CotacaoService.
 */
@Component
@Order(1)
public class AtivosIniciais implements CommandLineRunner {

    private static final String ACAO_TXT = "Ação: um pedaço de uma empresa listada na bolsa. O preço sobe e desce todo dia conforme o mercado.";
    private static final String FII_TXT = "Fundo imobiliário: reúne imóveis ou títulos do setor imobiliário. A cota varia na bolsa como uma ação.";
    private static final String ETF_TXT = "Fundo de índice (ETF): uma cota que acompanha uma cesta de ativos, como o Ibovespa. Varia todo dia.";
    private static final String CRIPTO_TXT = "Criptomoeda: ativo digital negociado 24 horas por dia. Costuma variar muito mais que ações.";

    private final AtivoRepository ativoRepository;

    public AtivosIniciais(AtivoRepository ativoRepository) {
        this.ativoRepository = ativoRepository;
    }

    private void variavel(String codigo, String nome, String tipo, String fonte, String descricao) {
        if (ativoRepository.findByCodigo(codigo).isPresent()) return;
        Ativo a = new Ativo();
        a.setCodigo(codigo);
        a.setNome(nome);
        a.setTipo(tipo);
        a.setFonte(fonte);
        a.setDescricao(descricao);
        ativoRepository.save(a);
    }

    private void fixa(String codigo, String nome, int serieBcb, double percentual, String descricao) {
        if (ativoRepository.findByCodigo(codigo).isPresent()) return;
        Ativo a = new Ativo();
        a.setCodigo(codigo);
        a.setNome(nome);
        a.setTipo("RENDA_FIXA");
        a.setFonte("BCB");
        a.setSerieBcb(serieBcb);
        a.setPercentualIndice(percentual);
        a.setDescricao(descricao);
        a.setPrecoAtual(1.0);
        a.setDisponivel(true);
        ativoRepository.save(a);
    }

    @Override
    public void run(String... args) {
        String[][] acoes = {
                {"PETR4", "Petrobras PN"}, {"VALE3", "Vale ON"}, {"ITUB4", "Itaú Unibanco PN"},
                {"BBDC4", "Bradesco PN"}, {"BBAS3", "Banco do Brasil ON"}, {"ABEV3", "Ambev ON"},
                {"WEGE3", "WEG ON"}, {"B3SA3", "B3 ON"}, {"RENT3", "Localiza ON"}, {"SUZB3", "Suzano ON"},
                {"ITSA4", "Itaúsa PN"}, {"JBSS3", "JBS ON"}, {"RADL3", "Raia Drogasil ON"},
                {"PRIO3", "PRIO ON"}, {"GGBR4", "Gerdau PN"}, {"EQTL3", "Equatorial ON"},
                {"LREN3", "Lojas Renner ON"}, {"MGLU3", "Magazine Luiza ON"}, {"VIVT3", "Telefônica Brasil ON"},
                {"SBSP3", "Sabesp ON"}
        };
        for (String[] a : acoes) variavel(a[0], a[1], "ACAO", "BRAPI", ACAO_TXT);

        String[][] fiis = {
                {"HGLG11", "CSHG Logística"}, {"KNRI11", "Kinea Renda Imobiliária"}, {"MXRF11", "Maxi Renda"},
                {"XPML11", "XP Malls"}, {"VISC11", "Vinci Shopping Centers"}, {"HGRU11", "CSHG Renda Urbana"},
                {"BTLG11", "BTG Pactual Logística"}, {"KNCR11", "Kinea Rendimentos Imobiliários"},
                {"XPLG11", "XP Log"}, {"CPTS11", "Capitânia Securities"}
        };
        for (String[] f : fiis) variavel(f[0], f[1], "FII", "BRAPI", FII_TXT);

        variavel("BOVA11", "iShares Ibovespa", "ETF", "BRAPI", ETF_TXT);
        variavel("IVVB11", "iShares S&P 500", "ETF", "BRAPI", ETF_TXT);
        variavel("SMAL11", "iShares Small Cap", "ETF", "BRAPI", ETF_TXT);

        variavel("BTC", "Bitcoin", "CRIPTO", "BRAPI_CRIPTO", CRIPTO_TXT);
        variavel("ETH", "Ethereum", "CRIPTO", "BRAPI_CRIPTO", CRIPTO_TXT);

        fixa("TESOURO_SELIC", "Tesouro Selic", 11, 100,
                "Título público que rende a taxa Selic. É considerado o investimento de menor risco do país.");
        fixa("CDB_100_CDI", "CDB 100% do CDI", 12, 100,
                "Empréstimo a um banco que rende uma porcentagem do CDI. Na vida real tem garantia do FGC até um limite.");
        fixa("LCI_90_CDI", "LCI 90% do CDI", 12, 90,
                "Letra de Crédito Imobiliário. Rende menos que o CDB, mas na vida real é isenta de imposto de renda pra pessoa física.");
        fixa("LCA_90_CDI", "LCA 90% do CDI", 12, 90,
                "Letra de Crédito do Agronegócio. Funciona como a LCI, só que o dinheiro financia o agronegócio.");
    }
}
