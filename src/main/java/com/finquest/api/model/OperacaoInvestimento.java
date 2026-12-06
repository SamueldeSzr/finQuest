package com.finquest.api.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Cada compra ou resgate no simulador, com a data. É o que permite desenhar o gráfico
 * "como meus investimentos evoluíram": sabendo quantas cotas o jogador tinha em cada dia
 * e o preço de cada dia, dá pra saber quanto a carteira valia naquele dia.
 *
 * cotas: positivo na compra, negativo no resgate.
 * custo: moedas que entraram (compra, positivo) ou o custo que saiu da posição (resgate, negativo).
 * moedas: valor da operação, sempre positivo (o que ele digitou / recebeu).
 */
@Data
@Entity
@Table(name = "operacoes_investimento")
public class OperacaoInvestimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long jogadorId;
    private String codigo;
    private String tipo;          // INVESTIMENTO ou RESGATE
    private double moedas;
    private double cotas;
    private double custo;
    private double preco;
    private LocalDateTime data;
}
