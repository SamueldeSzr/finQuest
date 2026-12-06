package com.finquest.api.mongo;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Contador de ids por coleção.
 * O Mongo gera ids em texto (ObjectId); o FinQuest mantém ids numéricos (1, 2, 3...)
 * para não quebrar o front nem as ligações entre documentos (licaoId, nivelId, jogadorId).
 * Cada documento desta coleção guarda o último id usado de uma coleção: { _id: "licoes", valor: 12 }.
 */
@Data
@Document(collection = "sequencias")
public class Sequencia {
    @Id
    private String id;
    private long valor;
}
