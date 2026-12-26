package br.com.cobrai.config;

import java.time.Duration;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    /** A API só fala JSON. Ignorar o cabeçalho Accept evita um erro 406 fora do formato do contrato. */
    @Override
    public void configureContentNegotiation(ContentNegotiationConfigurer configurador) {
        configurador.ignoreAcceptHeader(true).defaultContentType(MediaType.APPLICATION_JSON);
    }

    /** Fontes não mudam: o navegador pode usá-las por 30 dias sem perguntar. O resto está no application.yml. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registro) {
        registro.addResourceHandler("/fontes/**")
                .addResourceLocations("classpath:/static/fontes/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic());
    }
}
