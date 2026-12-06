package com.finquest.api.security;

import com.finquest.api.model.Objetivo;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.lang.reflect.Type;
import java.util.Map;

/**
 * Confere o jogadorId que chega no CORPO da requisição (ex.: /progresso/concluir, /simulador/investir,
 * /questoes/{id}/responder, POST /objetivos). Roda logo depois do JSON ser lido, antes da rota.
 */
@ControllerAdvice
public class DonoNoCorpo extends RequestBodyAdviceAdapter {

    private final DonoDoRecurso dono;

    public DonoNoCorpo(DonoDoRecurso dono) {
        this.dono = dono;
    }

    @Override
    public boolean supports(MethodParameter p, Type t, Class<? extends HttpMessageConverter<?>> c) {
        return true;
    }

    @Override
    public Object afterBodyRead(Object corpo, HttpInputMessage msg, MethodParameter p, Type t,
                                Class<? extends HttpMessageConverter<?>> c) {
        if (dono.emailLogado() == null) return corpo; // login/cadastro: ninguém logado ainda
        if (corpo instanceof Map<?, ?> m && m.get("jogadorId") != null) {
            dono.exigir(Long.valueOf(m.get("jogadorId").toString()));
        } else if (corpo instanceof Objetivo o) {
            dono.exigir(o.getJogadorId());
        }
        return corpo;
    }
}
