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
                        .description("API BFF do Desafio Cuiudo. Nesta fase, todos os endpoints de domínio "
                                + "retornam dados mockados para validação dos contratos; não há autenticação real "
                                + "nem persistência das operações de negócio."))
                .tags(List.of(
                        new Tag().name("Autenticação").description("Endpoints mockados de login, cadastro e usuário atual."),
                        new Tag().name("Dashboard e Conteúdos").description("Dados agregados da Home e catálogo de conteúdos."),
                        new Tag().name("Sessões de Estudo").description("Contratos mockados para iniciar, finalizar e confirmar sessões."),
                        new Tag().name("Administração").description("Operações demonstrativas de gestão do desafio."),
                        new Tag().name("Saúde e Jobs Internos").description("Verificação de saúde e contratos de jobs internos.")))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Esquema visual Bearer JWT. A validação real será implementada em sprint futura."))
                        .addSecuritySchemes("internalJobToken", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-Internal-Job-Token")
                                .description("Token de job interno. A validação real será implementada em sprint futura.")));
    }
}
