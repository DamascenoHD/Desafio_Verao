package br.com.cuiudo.desafio.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI desafioCuiudoOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("API Desafio Cuiudo — BFF")
                        .version("0.1.2")
                        .description("API BFF do Desafio Cuiudo. Autenticação JWT, cadastro e gestão de usuários "
                                + "são reais e persistidos em SQLite nesta fase. Dashboard, conteúdos, sessões "
                                + "e demais operações administrativas continuam retornando dados mockados."))
                .tags(List.of(
                        new Tag().name("Autenticação").description("Login, cadastro, logout e consulta do usuário autenticado com JWT e SQLite."),
                        new Tag().name("Dashboard e Conteúdos").description("Dados agregados da Home e catálogo de conteúdos."),
                        new Tag().name("Sessões de Estudo").description("Contratos mockados para iniciar, finalizar e confirmar sessões."),
                        new Tag().name("Administração").description("Operações demonstrativas de gestão do desafio."),
                        new Tag().name("Saúde e Jobs Internos").description("Verificação de saúde e contratos de jobs internos.")))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token JWT Bearer assinado e validado pelo backend; obrigatório nas rotas protegidas."))
                        .addSecuritySchemes("internalJobToken", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-Internal-Job-Token")
                                .description("Token compartilhado obrigatório no header X-Internal-Job-Token para rotas de jobs internos.")));
    }
}
