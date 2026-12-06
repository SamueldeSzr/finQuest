package com.finquest.api.mongo;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.mapping.event.BeforeConvertCallback;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.lang.reflect.Field;

/**
 * Antes de salvar qualquer documento novo (id == null), pega o próximo número da
 * coleção "sequencias" e coloca no campo id. Faz o papel do IDENTITY do PostgreSQL.
 */
@Component
public class IdSequencialCallback implements BeforeConvertCallback<Object> {

    private final MongoOperations mongo;

    public IdSequencialCallback(@Lazy MongoOperations mongo) {
        this.mongo = mongo;
    }

    @Override
    public Object onBeforeConvert(Object entidade, String colecao) {
        if (entidade instanceof Sequencia) return entidade;
        try {
            Field campoId = entidade.getClass().getDeclaredField("id");
            if (campoId.getType() != Long.class) return entidade;
            campoId.setAccessible(true);
            if (campoId.get(entidade) == null) {
                campoId.set(entidade, proximoId(colecao));
            }
        } catch (NoSuchFieldException | IllegalAccessException e) {
            // classe sem campo "id" numérico: deixa o Mongo decidir
        }
        return entidade;
    }

    public long proximoId(String colecao) {
        Sequencia seq = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(colecao)),
                new Update().inc("valor", 1),
                FindAndModifyOptions.options().returnNew(true).upsert(true),
                Sequencia.class);
        return seq.getValor();
    }
}
