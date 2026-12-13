package br.com.cuiudo.desafio.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI desafioCuiudoOpenApi() {
        return new OpenAPI().info(new Info()
                .title("API Desafio Cuiudo")
                .version("0.1.0")
                .description("API inicial do Desafio Cuiudo para acompanhamento da saúde do serviço."));
    }
}
