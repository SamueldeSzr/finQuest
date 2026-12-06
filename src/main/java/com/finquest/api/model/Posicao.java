package com.finquest.api.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Quanto um jogador tem aplicado em um ativo.
 * cotas      = quantas "partes" do ativo ele comprou (moedas ÷ preço no dia da compra)
 * custoTotal = moedas que ele colocou e ainda estão aplicadas (base pra calcular lucro/prejuízo)
 * Valor atual = cotas × preço atual do ativo.
 */
@Data
@Document(collection = "posicoes")
public class Posicao {

    @Id
    private Long id;

    private Long jogadorId;
    private String codigo;
    private double cotas;
    private double custoTotal;
    private LocalDateTime primeiraCompra;
}
