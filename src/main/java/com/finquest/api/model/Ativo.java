package com.finquest.api.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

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
@Document(collection = "ativos")
public class Ativo {

    @Id
    private Long id;

    @Indexed(unique = true)
    private String codigo;      // PETR4, HGLG11, BTC, CDB_100_CDI...

    private String nome;
    private String tipo;
    private String fonte;
    private String descricao;   // texto educativo sobre o tipo de ativo

    private Integer serieBcb;          // 11 = Selic diária, 12 = CDI diário (só renda fixa)
    private Double percentualIndice;   // 100 = 100% do CDI (só renda fixa)
    private LocalDate dataReferencia;  // último dia de taxa já aplicado no índice (só renda fixa)

    private Double precoAtual;
    private Double variacaoDia;        // % do último pregão (renda variável)
    private LocalDateTime atualizadoEm;
    private boolean disponivel = false; // fica false até conseguir o primeiro preço
    private String ultimoErro;
}
