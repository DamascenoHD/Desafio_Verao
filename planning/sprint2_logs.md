# Sprint 2 — Logs de Execução (Mock Webservice)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo:** `0.1.2`  
> **Status da Sprint:** `EM_ANDAMENTO — CÓDIGO IMPLEMENTADO; TESTES AUTOMATIZADOS E BUILD DE CONTAINER PENDENTES`  
> **Agente Executor:** Programador

---

## 1. Resumo da Execução

- **Data/Hora de Início:** `2026-12-13 ~14:52 -03` (início da execução após o recebimento das tasks/logs da Sprint 2).
- **Data/Hora de Registro:** `2026-12-13 15:29 -03`.
- **Branch / Commit Inicial:** `main` / `477e500` (`Primeiro commit`).
- **Branch / Commit ao Final:** `main` / `477e500` (HEAD não alterado).
- **Commit / Tag / Push:** `NÃO EXECUTADOS — dependem da conclusão dos testes, do Protocolo de Validação Humana e da aprovação explícita`.
- **Escopo:** somente `codebase/backend` e os arquivos de planejamento/log da Sprint 2. Nenhum arquivo do frontend, persistência de domínio, segurança real ou lógica de negócio foi implementado.
- **Baseline da aplicação:** versão Maven, frontend e Cloud Build mantidas em `0.1.0`. A versão informativa do OpenAPI foi definida como `0.1.2`, conforme T2.2. A promoção dos artefatos para `0.1.2` permanece reservada ao fechamento pós-aprovação.

### Estado das tasks

| Task | Estado | Registro |
| :--- | :---: | :--- |
| `T2.1` | `IMPLEMENTADA` | `CorsConfig` lê `CORS_ALLOWED_ORIGINS`, separa origens por vírgula, rejeita curingas, configura métodos/headers, credenciais e max-age. |
| `T2.2` | `IMPLEMENTADA` | OpenAPI com título/versão/descrição PT-BR, cinco tags e esquemas `bearerAuth` e `internalJobToken`. |
| `T2.3` | `IMPLEMENTADA` | `ApiErrorResponse`, `FieldErrorDetail` e `GlobalExceptionHandler` com 400/500, detalhes e logs nos níveis solicitados. |
| `T2.4` | `IMPLEMENTADA` | DTOs de autenticação em records, com Bean Validation e `@Schema`. |
| `T2.5` | `IMPLEMENTADA` | DTOs de dashboard, calendário, alunos online e conteúdos em records. |
| `T2.6` | `IMPLEMENTADA` | DTOs de início/fim de sessão em records, com validação do `contentId`. |
| `T2.7` | `IMPLEMENTADA` | DTOs administrativos e internos em records, com validações PT-BR. |
| `T2.8` | `IMPLEMENTADA` | `AuthController` com login, cadastro, logout e usuário atual mockados. |
| `T2.9` | `IMPLEMENTADA` | `DashboardController` e `ContentController` com payloads de demonstração requeridos. |
| `T2.10` | `IMPLEMENTADA` | `StudyController` com início, parada e confirmação de timeout mockados. |
| `T2.11` | `IMPLEMENTADA` | `AdminController` com os 12 endpoints de administração mockados. |
| `T2.12` | `IMPLEMENTADA` | `InternalJobController` com dois jobs mockados; `HealthController` documentado com tag/operação/respostas. |
| `T2.13` | `PARCIAL` | Suíte `@WebMvcTest` criada para os 24 endpoints (incluindo health) e quatro cenários inválidos; execução bloqueada porque o Maven Wrapper não conseguiu baixar Maven por falha de DNS. |
| `T2.14` | `PENDENTE` | Build e execução do container não foram realizados: Docker/Compose não estão instalados no ambiente executor desta sessão. |

---

## 2. Registro Cronológico de Ações

| Data/Hora (-03) | Task ID | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| :--- | :---: | :--- | :--- | :---: |
| `2026-12-13 14:52–15:00` | `Preparação` | Lidos `project.md`, `planning/planning.md`, `sprint2_tasks.md`, `sprint1_logs.md`, `architecture-details.md` (Seções 4.3, 5 e 7) e `business-rules-details.md` (Seções 1–5). Inspecionados o estado do Git e o backend da Sprint 1. | Nenhum arquivo de código alterado nesta etapa. | `OK` |
| `2026-12-13 15:00–15:08` | `T2.1–T2.3` | Implementados CORS; OpenAPI com metadados PT-BR, cinco tags e dois esquemas de segurança documentais; contrato de erro e advice global. | `config/CorsConfig.java`, `config/OpenApiConfig.java`, `dto/common/ApiErrorResponse.java`, `dto/common/FieldErrorDetail.java`, `exception/GlobalExceptionHandler.java`. | `IMPLEMENTADO` |
| `2026-12-13 15:08–15:15` | `T2.4–T2.7` | Criados os DTOs Java `record` para autenticação, dashboard, calendário, conteúdos, sessões, administração, jobs e erros. Todos os campos de validação definidos pela task receberam mensagens em PT-BR e os DTOs receberam `@Schema`. | `dto/auth/**`, `dto/common/**`, `dto/dashboard/**`, `dto/content/**`, `dto/study/**`, `dto/admin/**`, `dto/internal/**`; `dto/HealthResponse.java` atualizado. | `IMPLEMENTADO` |
| `2026-12-13 15:15–15:22` | `T2.8–T2.12` | Criados controllers mockados de autenticação, dashboard, conteúdos, sessões, administração e jobs internos; healthcheck recebeu documentação OpenAPI. Requisições mockadas registram `INFO`. Nenhum repositório ou persistência de domínio foi criado. | `controller/AuthController.java`, `DashboardController.java`, `ContentController.java`, `StudyController.java`, `AdminController.java`, `InternalJobController.java`, `HealthController.java`. | `IMPLEMENTADO` |
| `2026-12-13 15:22–15:25` | `T2.13` | Criada suíte `BffControllersContractTest`: chamadas de sucesso para os 24 endpoints; testes de erro para cadastro inválido, `contentId` ausente, quantidade de bloqueios igual a zero e mês inválido. Tentativa de `./mvnw test` interrompida durante o download do Maven. | `src/test/java/br/com/cuiudo/desafio/controller/BffControllersContractTest.java`. | `TESTES CRIADOS; EXECUÇÃO BLOQUEADA` |
| `2026-12-13 15:25–15:29` | `Rastreabilidade` | Executada análise sintática Java com o parser do JDK, parse de XML, contagem de rotas/DTOs, conferência das tags e ausência de referências vedadas no `OpenApiConfig`; atualizadas tasks e este log. | `planning/sprint2_tasks.md`, `planning/sprint2_logs.md`. | `PASS ESTÁTICO` |

---

## 3. Evidências de Testes Automatizados e Build

### 3.1 Verificações estáticas — aprovadas

- API possui exatamente **24 rotas mapeadas**: 4 de autenticação, 2 de dashboard/conteúdos, 3 de sessões, 12 de administração e 3 de saúde/jobs internos.
- Todos os controllers possuem `@Tag`; todos os métodos de endpoint possuem `@Operation` e `@ApiResponses`.
- OpenAPI contém título `API Desafio Cuiudo — BFF`, versão informativa `0.1.2`, descrição PT-BR de que os endpoints retornam dados mockados e as cinco tags oficiais.
- Esquemas declarados: `bearerAuth` (HTTP Bearer/JWT) e `internalJobToken` (API Key no header `X-Internal-Job-Token`). A documentação do Vault indica as duas alternativas (token interno ou Bearer/MASTER). São apenas esquemas documentais; autenticação real está fora do escopo.
- Busca por `PokeAPI` e `PPTNC Poke Deck` em `OpenApiConfig.java` — nenhum resultado.
- `CorsConfig` lê `${CORS_ALLOWED_ORIGINS:http://localhost:3000}`, aceita lista separada por vírgulas, rejeita origem contendo `*`, permite `GET, POST, PUT, PATCH, DELETE, OPTIONS`, permite `Authorization, Content-Type, X-Requested-With, X-Correlation-Id`, habilita credenciais e `maxAge(3600)`.
- Contagem de DTOs: **33 records**, incluindo `HealthResponse` atualizado com `@Schema`.
- Parser sintático do JDK executado sobre `src/main` e `src/test`: **52 arquivos Java analisados, 0 erros de sintaxe**. Esta verificação não substitui compilação nem testes Maven.
- Parse XML de `pom.xml` e `logback-spring.xml` — `PASS`.
- Parse YAML de `docker-compose.yml`, `cloudbuild.yaml`, `application.yml` e `infra/litestream.yml` — `PASS`.
- Inspeção estática confirmou que controllers de domínio não acessam `JdbcTemplate` nem adicionam persistência de negócio; o único acesso SQLite permanece no `HealthController` preexistente.
- Versões em `pom.xml`, `package.json` e `cloudbuild.yaml` permanecem em `0.1.0`, aguardando aprovação humana para fechamento.

### 3.2 Testes automatizados — criados, mas não executados

- `BffControllersContractTest` contém um cenário de sucesso que percorre todos os 24 endpoints e verifica respostas representativas.
- Cenários inválidos cobertos: `POST /api/v1/auth/register` com username curto/nome vazio/senha curta; `GET /api/v1/dashboard?mes=13`; `POST /api/v1/studies/start` sem `contentId`; `POST /api/v1/admin/users/{id}/blocks` com `quantidade = 0`.
- **Comando tentado:** `cd codebase/backend && ./mvnw test`.
- **Resultado:** bloqueado antes da execução dos testes. O wrapper tentou baixar Apache Maven `3.9.16` de `https://dlcdn.apache.org/maven/maven-3/3.9.16/binaries/apache-maven-3.9.16-bin.zip`; `curl` retornou `Could not resolve host: dlcdn.apache.org` (exit status `6`).
- `mvn` não está instalado diretamente no ambiente executor. Portanto, **não há contagem de testes executados/aprovados e não se declara aprovação de testes**.

### 3.3 Container backend — pendente

- O comando `docker compose up --build -d backend` não foi executado: o ambiente executor da sessão não possui Docker CLI/daemon.
- Consequentemente, não foi possível confirmar `healthy`, iniciar o backend, abrir Swagger UI, conferir `/app/logs/cuiudo-backend.log` ou observar logs runtime.
- O usuário já informou ter instalado Docker Compose V2 em sua máquina Linux Mint; essa instalação local não é compartilhada com este ambiente executor. O build precisa ser executado no ambiente local do usuário após aplicar o pacote atualizado.

---

## 4. Divergências, Dúvidas ou Decisões Alinhadas com o Humano

1. **Pré-requisito de Sprint 1:** `planning/sprint1_logs.md` continua registrando a Sprint 1 como aguardando validação humana. A conversa não contém evidência de conclusão integral do protocolo da Sprint 1. A execução da Sprint 2 foi iniciada por solicitação explícita do usuário, mas o log da Sprint 1 não foi alterado e sua conclusão não foi presumida.
2. **Header CORS divergente:** a T2.1 solicita incluir `X-Correlation-Id` em `allowedHeaders`, enquanto a Seção 4.3 de `architecture-details.md` lista apenas `Authorization`, `Content-Type` e `X-Requested-With`. A implementação seguiu a lista mais específica da task da Sprint 2 e inclui `X-Correlation-Id`. **Solicita-se revisão humana desta divergência antes da aprovação/fechamento.**
3. **Versão informativa OpenAPI x versão do artefato:** o `OpenApiConfig` anuncia a versão alvo `0.1.2`, conforme T2.2. `pom.xml`, `package.json` e `_APP_VERSION` em `cloudbuild.yaml` permanecem `0.1.0`; só devem ser promovidos a `0.1.2` após o protocolo e a aprovação humana, conforme a Seção 4 desta task.
4. **Jobs internos:** `daily-closing` e `vault-snapshot` retornam exclusivamente dados fictícios. Nenhum fechamento diário, snapshot, checksum real ou upload GCS é executado, em respeito ao escopo mock da sprint e às sprints futuras.
5. **Autenticação e autorização:** os esquemas Bearer e API Key aparecem na documentação; os endpoints não validam JWT, sessão, papel MASTER ou token interno nesta sprint, conforme exclusão explícita de escopo.
6. **Dashboard:** a task da Sprint 2 exige dois alunos na lista `alunosOnline`, enquanto o exemplo da arquitetura mostra um. Foram retornados dois alunos, ambos com tempo decorrido inferior a duas horas, seguindo a task específica.

---

## 5. Validação Humana e Fechamento

- **Validação Humana Aprovada em:** `PENDENTE`.
- **Commit Hash:** `NÃO EXECUTADO`.
- **Tag Criada e Enviada:** `NÃO EXECUTADO — v0.1.2`.

**Pendências obrigatórias antes de concluir a Sprint 2:**

1. Executar `./mvnw test` no ambiente local com Maven e conectividade disponíveis; confirmar que todos os testes passam.
2. Executar `docker compose up --build -d backend` e confirmar o container `healthy`, sem erro no log.
3. Executar integralmente o Protocolo de Validação Humana da Seção 3 de `planning/sprint2_tasks.md` (Swagger UI, `Try it out`, erro 400 em PT-BR, OpenAPI JSON e logs com correlationId).
4. Revisar a divergência de `X-Correlation-Id` na política de CORS e aprovar explicitamente a Sprint 2.
5. Somente depois da aprovação, atualizar as versões dos artefatos para `0.1.2`, finalizar o log, realizar commit, tag anotada `v0.1.2` e push conforme o planejamento.

**Nenhum commit, tag, push ou deploy foi realizado pelo agente.**
