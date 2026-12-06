package com.finquest.api.model;

import jakarta.persistence.*;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Ativo do simulador, atrelado a um ativo real.
 *
 * tipo:  ACAO, FII, ETF (fundo de índice), CRIPTO, RENDA_FIXA
 * fonte: BRAPI (ações/FIIs/ETFs), BRAPI_CRIPTO, BCB (renda fixa, pela taxa diária do Banco Central)
 *
 * Renda variável: precoAtual = preço de fechamento real.
 * Renda fixa: precoAtual é um índice que começa em 1,00 e rende todo dia útil
 *             (taxa do dia × percentualIndice). Assim tudo vira "cotas × preço", igual pra todos os tipos.
 */
@Data
@Entity
@Table(name = "ativos")
public class Ativo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String codigo;      // PETR4, HGLG11, BTC, CDB_100_CDI...

    private String nome;
    private String tipo;
    private String fonte;
    @Column(columnDefinition = "TEXT")
    private String descricao;   // texto educativo sobre o tipo de ativo

    private Integer serieBcb;          // 11 = Selic diária, 12 = CDI diário (só renda fixa)
    private Double percentualIndice;   // 100 = 100% do CDI (só renda fixa)
    private LocalDate dataReferencia;  // último dia de taxa já aplicado no índice (só renda fixa)

    private Double precoAtual;
    private Double variacaoDia;        // % do último pregão (renda variável)
    private LocalDateTime atualizadoEm;
    private boolean disponivel = false; // fica false até conseguir o primeiro preço
    @Column(columnDefinition = "TEXT")
    private String ultimoErro;

    @Column(columnDefinition = "TEXT")
    private String logoUrl;            // cripto: vem da brapi na atualização de preço

    /** Ações, FIIs e ETFs têm logo num endereço fixo da brapi; cripto usa o que veio na última atualização. */
    public String getLogoUrl() {
        if (logoUrl != null && !logoUrl.isBlank()) return logoUrl;
        return "BRAPI".equals(fonte) ? "https://icons.brapi.dev/icons/" + codigo + ".svg" : null;
    }
}
