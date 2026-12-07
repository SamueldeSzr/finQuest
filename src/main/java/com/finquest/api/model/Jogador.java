package com.finquest.api.model;

import jakarta.persistence.*;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;


@Entity
@Table(name = "jogadores")
@Data
public class Jogador {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String nomePlayer;

    @Email
    @NotBlank
    @Column(unique = true)
    private String email;

    // WRITE_ONLY: a senha entra no cadastro, mas nunca sai em resposta nenhuma (nem o hash)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotBlank
    private String senha;

    private int nivelAtual=1;
    private int xpPlayer=0;
    private int vidasJogador=5;

    // Momento a partir do qual conta o tempo da próxima vida (só importa quando vidas < 5)
    private LocalDateTime ultimaRecargaVida;

    // Ofensiva (streak): dias seguidos com pelo menos 1 lição concluída
    private int ofensivaAtual=0;
    private int maiorOfensiva=0;
    private LocalDate ultimoDiaOfensiva;

    // Resultado do questionário do simulador: CONSERVADOR, MODERADO ou ARROJADO (null = não respondeu)
    private String perfilInvestidor;

    // Avatar pixel escolhido pelo jogador: 1 a 8 (null = ainda não escolheu; o front cai num padrão pelo id)
    @Min(1)
    @Max(8)
    private Integer avatar;

    // Endereço
    private String cep;
    private String logradouro;
    private String numero;
    private String complemento;
    private String bairro;
    private String cidade;
    private String estado;
}
