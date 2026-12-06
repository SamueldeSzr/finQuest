package com.finquest.api.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Document(collection = "termos")
public class Termo {

    @Id
    private Long id;

    @NotBlank(message = "O nome do termo é obrigatório")
    private String nome;

    @NotBlank(message = "A definição é obrigatória")
    private String definicao;
    private String exemplo;

    @NotNull(message = "O ID da lição é obrigatório")
    private Long licaoId;

    private Integer ordem = 0;
}
