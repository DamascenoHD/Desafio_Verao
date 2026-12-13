# Sprint 2 — Mock Webservice (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.2` (anterior `0.1.1` $\rightarrow$ tag `v0.1.2`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/architecture-details.md` (Seções 4.3, 5 e 7)  
> - `especification/business-rules-details.md` (Seções 1, 2, 3, 4 e 5 — para fidelidade dos payloads mockados)  
> - `planning/sprint1_logs.md` (contexto do que foi entregue na Sprint 1)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Entregar o asset do webservice (`./codebase/backend`) contendo **todos os endpoints REST do BFF** definidos em `architecture-details.md` Seção 7, com **DTOs completos**, **validações Bean Validation em PT-BR**, **tratamento global de erros**, **CORS configurado** e **documentação Swagger/OpenAPI 3 completa**, retornando **dados mockados realistas** do domínio Desafio Cuiudo (sem lógica real de banco ou autenticação). O container deve compilar, rodar e estar pronto para conferência humana via Swagger UI.
* **Entregável:** Build e execução do webservice mockado com todos os endpoints documentados e testáveis no Swagger UI (`/swagger-ui.html`).
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** implementar telas ou alterações no frontend (`./codebase/frontend`) — pertencem à **Sprint 3**.
  * **NÃO** criar tabelas SQLite, migrations Flyway, repositórios JDBC ou persistência de domínio — pertencem à **Sprint 4+**.
  * **NÃO** ativar Spring Security, BCrypt ou validação real de JWT — pertencem à **Sprint 4**.
  * **NÃO** implementar lógica real de sessões de estudo, timeout de 2h, fechamento diário ou bloqueios — pertencem às **Sprints 5 a 8**.
  * **NÃO** implementar Cookies `HttpOnly`, Secret Manager real ou upload para GCS Vault — pertencem à **Sprint 10**.

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

> **Estado do executor em 2026-12-13:** T2.1–T2.12 implementadas no código. A suíte da T2.13 foi criada, mas `./mvnw test` não pôde iniciar porque o wrapper não conseguiu resolver `dlcdn.apache.org` (DNS). T2.14 permanece pendente porque Docker/Compose não estão instalados no ambiente executor. Não marcar a sprint como concluída até testes/build e validação humana.

### Bloco A — Configuração Web, OpenAPI 3, CORS e Tratamento Global de Erros

- [x] **T2.1 — Configurar `CorsConfig` lendo `CORS_ALLOWED_ORIGINS`:**
  - Criar `config/CorsConfig.java` implementando `WebMvcConfigurer` (será integrado ao `HttpSecurity` na Sprint 4).
  - Ler a lista de origens permitidas de `${CORS_ALLOWED_ORIGINS:http://localhost:3000}` (separadas por vírgula; **proibido** usar `*`).
  - Métodos permitidos: `GET, POST, PUT, PATCH, DELETE, OPTIONS`.
  - Headers permitidos: `Authorization, Content-Type, X-Requested-With, X-Correlation-Id`.
  - `allowCredentials(true)` e `maxAge(3600)`.

- [x] **T2.2 — Aprimorar `OpenApiConfig` com tags, esquemas de segurança e metadados PT-BR:**
  - Atualizar `config/OpenApiConfig.java` para:
    - Definir título `"API Desafio Cuiudo — BFF"`, versão `"0.1.2"`, descrição clara em PT-BR informando que os endpoints respondem com dados mockados nesta fase.
    - Declarar `SecurityScheme` do tipo `HTTP Bearer (JWT)` (`bearerAuth`) e `API Key` no header `X-Internal-Job-Token` (`internalJobToken`) para documentação visual no Swagger UI.
    - Organizar as tags oficiais: `Autenticação`, `Dashboard e Conteúdos`, `Sessões de Estudo`, `Administração`, `Saúde e Jobs Internos`.

- [x] **T2.3 — Criar DTO de Erro Padronizado e `GlobalExceptionHandler` (`@RestControllerAdvice`):**
  - Criar `dto/common/ApiErrorResponse.java` e `dto/common/FieldErrorDetail.java` espelhando exatamente o contrato da Seção 5 de `architecture-details.md`:
    - `timestamp` (ISO-8601 UTC), `status` (int), `erro` (código semântico em caixa alta PT-BR), `mensagem` (PT-BR), `caminho` (URI da requisição), `correlationId` (lido do MDC), `detalhes` (lista de `{ campo, mensagem }`).
  - Criar `exception/GlobalExceptionHandler.java` tratando:
    - `MethodArgumentNotValidException` $\rightarrow$ HTTP `400` (`ERRO_VALIDACAO`) listando todos os campos inválidos em `detalhes` e logando em `WARN`.
    - `ConstraintViolationException` / `MethodArgumentTypeMismatchException` / `HttpMessageNotReadableException` $\rightarrow$ HTTP `400` (`REQUISICAO_INVALIDA`), log `WARN`.
    - `Exception` genérica $\rightarrow$ HTTP `500` (`ERRO_INTERNO`) com mensagem amigável em PT-BR e stacktrace logado em `ERROR`.

---

### Bloco B — Contratos DTO (Java `record`) com Bean Validation e `@Schema` em PT-BR

> Todos os DTOs devem ser criados como `record` Java sob `br.com.cuiudo.desafio.dto.*`, com mensagens de validação em PT-BR e anotações `@Schema(description = "...", example = "...")`.

- [x] **T2.4 — DTOs de Autenticação (`dto/auth/`):**
  - `LoginRequest`: `username` (`@NotBlank`), `password` (`@NotBlank`).
  - `RegisterRequest`: `username` (`@NotBlank`, `@Size(min=3, max=40)`, `@Pattern(regexp="^[a-zA-Z0-9._]+$")`), `nomeExibicao` (`@NotBlank`, `@Size(min=3, max=80)`), `password` (`@NotBlank`, `@Size(min=6, max=100)`).
  - `UserSummaryResponse`: `id`, `username`, `nomeExibicao`, `perfil` (`MASTER` | `STUDENT`), `status` (`ATIVO` | `ELIMINADO` | `REMOVIDO`), `isentoDesafio`, `saldoMinutos`, `saldoFormatado`, `bloqueios`, `dataEliminacao`.
  - `LoginResponse`: `token` (mock JWT string), `usuario` (`UserSummaryResponse`).
  - `RegisterResponse`: `id`, `username`, `nomeExibicao`, `mensagem`.
  - `MessageResponse` (em `dto/common/`): `mensagem`.

- [x] **T2.5 — DTOs de Dashboard, Calendário e Conteúdos (`dto/dashboard/` e `dto/content/`):**
  - `ActiveSessionResponse`: `id`, `conteudoId`, `conteudoNome`, `iniciadaEm`, `limiteEm`, `minutosDecorridos`, `tempoFormatado`.
  - `TimeoutAlertResponse`: `sessaoId`, `conteudoNome`, `minutosCreditados`, `mensagem`.
  - `CalendarDayResponse`: `data` (`YYYY-MM-DD`), `status` (`VERDE` | `AMARELO` | `VERMELHO` | `CAVEIRA` | `NEUTRO` | `EM_ABERTO`), `minutosEstudados`, `bloqueioGasto`.
  - `CalendarMonthResponse`: `ano`, `mes`, `dias` (`List<CalendarDayResponse>`).
  - `TopContentResponse`: `posicao`, `conteudoId`, `conteudoNome`, `minutosTotais`, `tempoFormatado`.
  - `OnlineStudentResponse`: `sessaoId`, `usuarioId`, `nomeExibicao`, `conteudoNome`, `iniciadaEm`, `minutosDecorridos`, `tempoFormatado`.
  - `DashboardResponse`: `usuario`, `sessaoAtiva`, `alertaTimeoutPendente`, `calendario`, `topConteudos`, `alunosOnline`.
  - `ContentResponse`: `id`, `nome`, `ativo`, `criadoEm`.

- [x] **T2.6 — DTOs de Sessões de Estudo (`dto/study/`):**
  - `StartStudyRequest`: `contentId` (`@NotNull`, `@Min(1)`).
  - `StartStudyResponse`: `sessaoId`, `conteudoId`, `conteudoNome`, `iniciadaEm`, `limiteEm`.
  - `StopStudyResponse`: `sessaoId`, `status`, `minutosCreditados`, `saldoAtualMinutos`, `mensagem`.

- [x] **T2.7 — DTOs de Administração e Jobs Internos (`dto/admin/` e `dto/internal/`):**
  - `AdminCreateUserRequest`: `username`, `nomeExibicao`, `password` (mesmas regras de validação do cadastro).
  - `ReactivateUserRequest`: `bloqueiosExtras` (`@Min(0)`), `motivo` (`@NotBlank`, `@Size(min=3, max=255)`).
  - `GrantBlocksRequest`: `quantidade` (`@NotNull`, `@Min(1)`), `motivo` (`@NotBlank`, `@Size(min=3, max=255)`).
  - `GrantBlocksResponse`: `mensagem`, `bloqueiosAtuais`.
  - `ReactivateUserResponse`: `mensagem`, `usuario` (`UserSummaryResponse`).
  - `CreateContentRequest`: `nome` (`@NotBlank`, `@Size(min=2, max=80)`).
  - `AdminSessionResponse`: `sessaoId`, `usuarioId`, `usuarioNome`, `conteudoNome`, `iniciadaEm`, `finalizadaEm`, `status`, `minutosCreditados`, `minutosRemovidos`, `minutosRemoviveis`.
  - `ForceStopSessionRequest`: `minutosMantidos` (`@NotNull`, `@Min(0)`, `@Max(120)`), `motivo` (`@NotBlank`, `@Size(min=3, max=255)`).
  - `RemoveHoursRequest`: `minutosRemover` (`@NotNull`, `@Min(1)`, `@Max(120)`), `motivo` (`@NotBlank`, `@Size(min=3, max=255)`).
  - `RemoveHoursResponse`: `mensagem`, `saldoAtualUsuarioMinutos`.
  - `AuditLogResponse`: `id`, `adminNome`, `usuarioAlvoNome`, `tipoAcao`, `sessaoId`, `conteudoId`, `deltaMinutos`, `deltaBloqueios`, `motivo`, `criadoEm`.
  - `DailyClosingJobResponse`: `diasFechados` (`List<String>`), `mensagem`.
  - `VaultSnapshotJobResponse`: `arquivo`, `sha256`, `integridade`.

---

### Bloco C — Controllers Mockados com Documentação Swagger Completa

> Todos os controllers devem logar `INFO` ao receber requisições mockadas e conter anotações `@Tag`, `@Operation` e `@ApiResponses` (documentando `200`/`201`, `400`, `401`, `403`, `404`, `409` conforme `architecture-details.md` Seção 7).

- [x] **T2.8 — Criar `AuthController` (`/api/v1/auth`) mockado:**
  - `POST /api/v1/auth/login` $\rightarrow$ `200 OK` com `LoginResponse` mockado (se `username` for `"admin"`, retornar perfil `MASTER`; caso contrário, retornar `STUDENT` ativo `"Guilherme Ottz"`).
  - `POST /api/v1/auth/register` $\rightarrow$ `201 Created` com `RegisterResponse`.
  - `POST /api/v1/auth/logout` $\rightarrow$ `200 OK` com `MessageResponse`.
  - `GET /api/v1/auth/me` $\rightarrow$ `200 OK` com `UserSummaryResponse` mockado.

- [x] **T2.9 — Criar `DashboardController` e `ContentController` mockados:**
  - `GET /api/v1/dashboard` (parâmetros opcionais `ano` e `mes`, validando `mes` entre `1` e `12` e `ano` entre `2020` e `2100`) $\rightarrow$ `200 OK` com `DashboardResponse` fiel ao payload da Seção 7.2 de `architecture-details.md`, contendo:
    - Usuário mockado `"Guilherme Ottz"` (`saldoMinutos: 240`, `saldoFormatado: "4h 00min"`, `bloqueios: 2`).
    - Calendário do mês contendo exemplos reais de dias `VERDE`, `AMARELO`, `VERMELHO`, `NEUTRO` e `EM_ABERTO`.
    - Top 3 conteúdos (`AOC - 22h 00min`, `ASDL - 15h 00min`, `ALC - 9h 00min`).
    - Lista `alunosOnline` com 2 alunos estudando com tempo `<= 02:00` (ex.: `01:58` e `00:42`).
  - `GET /api/v1/contents` $\rightarrow$ `200 OK` retornando lista mockada de conteúdos ativos (`AOC`, `ASDL`, `ALC`, `Cálculo I`, `Engenharia de Software`).

- [x] **T2.10 — Criar `StudyController` (`/api/v1/studies`) mockado:**
  - `POST /api/v1/studies/start` $\rightarrow$ `201 Created` com `StartStudyResponse`.
  - `POST /api/v1/studies/stop` $\rightarrow$ `200 OK` com `StopStudyResponse`.
  - `POST /api/v1/studies/{sessionId}/ack-timeout` $\rightarrow$ `200 OK` com `MessageResponse`.

- [x] **T2.11 — Criar `AdminController` (`/api/v1/admin`) mockado:**
  - `GET /api/v1/admin/users` (query opcionais `status`, `busca`) $\rightarrow$ `200 OK` lista mockada contendo 1 `MASTER`, 2 `STUDENT` `ATIVO` e 1 `STUDENT` `ELIMINADO`.
  - `POST /api/v1/admin/users` $\rightarrow$ `201 Created` com `UserSummaryResponse`.
  - `DELETE /api/v1/admin/users/{userId}` $\rightarrow$ `200 OK` com `MessageResponse`.
  - `POST /api/v1/admin/users/{userId}/reactivate` $\rightarrow$ `200 OK` com `ReactivateUserResponse`.
  - `POST /api/v1/admin/users/{userId}/blocks` $\rightarrow$ `200 OK` com `GrantBlocksResponse`.
  - `GET /api/v1/admin/contents` $\rightarrow$ `200 OK` lista mockada contendo conteúdos ativos e 1 removido.
  - `POST /api/v1/admin/contents` $\rightarrow$ `201 Created` com `ContentResponse`.
  - `DELETE /api/v1/admin/contents/{contentId}` $\rightarrow$ `200 OK` com `MessageResponse`.
  - `GET /api/v1/admin/sessions` (query opcionais `userId`, `page`, `size`) $\rightarrow$ `200 OK` lista mockada contendo 1 sessão `EM_ANDAMENTO` e 2 finalizadas (`FINALIZADA_MANUAL` e `FINALIZADA_TIMEOUT_2H`).
  - `POST /api/v1/admin/sessions/{sessionId}/force-stop` $\rightarrow$ `200 OK` com `MessageResponse` (ou resumo do ajuste).
  - `POST /api/v1/admin/sessions/{sessionId}/remove-hours` $\rightarrow$ `200 OK` com `RemoveHoursResponse`.
  - `GET /api/v1/admin/audit-logs` (query opcionais `page`, `size`) $\rightarrow$ `200 OK` lista mockada de `AuditLogResponse`.

- [x] **T2.12 — Criar `InternalJobController` (`/api/v1/internal/jobs`) mockado e revisar `HealthController`:**
  - `POST /api/v1/internal/jobs/daily-closing` $\rightarrow$ `200 OK` com `DailyClosingJobResponse`.
  - `POST /api/v1/internal/jobs/vault-snapshot` $\rightarrow$ `200 OK` com `VaultSnapshotJobResponse`.
  - Garantir que `HealthController` (`GET /api/v1/health`) esteja anotado com `@Tag(name = "Saúde e Jobs Internos")` e `@Operation` em PT-BR.

---

### Bloco D — Testes Automatizados de Contrato e Build de Container

- [ ] **T2.13 — [PARCIAL: suíte criada; execução bloqueada] Criar suíte de testes `@WebMvcTest` cobrindo todos os controllers mockados:**
  - Testar caminho feliz (`200`/`201`) de todos os endpoints criados em `AuthController`, `DashboardController`, `ContentController`, `StudyController`, `AdminController` e `InternalJobController`.
  - Testar validação de entrada (`400 Bad Request`) em pelo menos 3 endpoints (`POST /api/v1/auth/register` com senha curta, `POST /api/v1/studies/start` sem `contentId`, `POST /api/v1/admin/users/{id}/blocks` com `quantidade = 0`), garantindo o formato padronizado `ApiErrorResponse` em PT-BR.
  - Executar `./mvnw test` e confirmar 100% de aprovação.

- [ ] **T2.14 — [PENDENTE: Docker indisponível neste ambiente executor] Verificar build e execução do container backend:**
  - Executar `docker compose up --build -d backend` e confirmar que o container sobe `healthy` sem erros nos logs (`/app/logs/cuiudo-backend.log`).

---

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 3)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Validação da Documentação Swagger UI:**
   - Subir o ambiente com `docker compose up --build -d`.
   - Acessar `http://localhost:8080/swagger-ui.html` no navegador.
   - Conferir que **todos os 5 grupos de tags** estão listados em PT-BR:
     - `Autenticação` (4 endpoints)
     - `Dashboard e Conteúdos` (2 endpoints)
     - `Sessões de Estudo` (3 endpoints)
     - `Administração` (12 endpoints)
     - `Saúde e Jobs Internos` (3 endpoints)
   - Conferir que **não existe nenhuma menção** a `PokeAPI` ou `PPTNC Poke Deck`.
2. **Teste Interativo (`Try it out`) no Swagger UI:**
   - Executar `GET /api/v1/dashboard` e validar o JSON retornado (usuário, sessão ativa, calendário, Top 3 conteúdos e `alunosOnline` com tempos `<= 02:00`).
   - Executar `POST /api/v1/auth/login` com `{ "username": "admin", "password": "123" }` e verificar retorno `200` com `perfil: "MASTER"`.
   - Executar `POST /api/v1/studies/start` com `{ "contentId": 1 }` e verificar retorno `201`.
   - Executar `GET /api/v1/admin/users` e `GET /api/v1/admin/sessions` e conferir aderência dos campos.
3. **Teste de Validação de Erros em PT-BR (`400 Bad Request`):**
   - Executar `POST /api/v1/auth/register` com `{ "username": "ab", "nomeExibicao": "", "password": "123" }`.
   - Confirmar retorno HTTP `400` no formato padronizado (`timestamp`, `status`, `erro`, `mensagem`, `caminho`, `correlationId`, `detalhes` listando cada campo inválido em PT-BR).
4. **Verificação de OpenAPI Spec e Logs:**
   - Acessar `http://localhost:8080/v3/api-docs` e confirmar que o JSON OpenAPI 3 carrega corretamente.
   - Conferir em `docker compose exec backend cat /app/logs/cuiudo-backend.log` que as requisições testadas geraram logs `INFO` e o erro `400` gerou log `WARN` com `correlationId`.

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.2`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint2_logs.md`.
3. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-2): mock webservice BFF com contratos REST e Swagger completo (v0.1.2)"
   git tag -a v0.1.2 -m "Sprint 2 concluída e validada - Mock Webservice"
   git push origin main --follow-tags
   ```