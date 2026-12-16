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
                        .description("API BFF do Desafio Cuiudo. Autenticação, gestão de usuários, catálogo de conteúdos, "
                                + "dashboard e sessões de estudo são persistidos em SQLite nesta fase. "
                                + "Operações administrativas de conteúdos, sessões e auditoria permanecem mockadas."))
                .tags(List.of(
                        new Tag().name("Autenticação").description("Login, cadastro, logout e consulta do usuário autenticado com JWT e SQLite."),
                        new Tag().name("Dashboard e Conteúdos").description("Dashboard persistido e catálogo inicial de conteúdos ativos."),
                        new Tag().name("Sessões de Estudo").description("Início e finalização manual de sessões com crédito persistido no SQLite; confirmação automática reservada à Sprint 7."),
                        new Tag().name("Administração").description("Gestão de usuários persistida; operações administrativas de conteúdos, sessões e auditoria permanecem mockadas até as próximas sprints."),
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
