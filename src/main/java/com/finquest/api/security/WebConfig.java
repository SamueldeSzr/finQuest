package com.finquest.api.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Liga o DonoInterceptor em todas as rotas. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final DonoInterceptor donoInterceptor;

    public WebConfig(DonoInterceptor donoInterceptor) {
        this.donoInterceptor = donoInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(donoInterceptor);
    }
}
