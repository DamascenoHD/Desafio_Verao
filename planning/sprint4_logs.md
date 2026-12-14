# Sprint 4 — Logs de Execução (Autenticação e Gestão)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo:** `0.1.4`  
> **Status da Sprint:** `EM_ANDAMENTO`  
> **Agente Executor:** Programador

## 1. Registro Cronológico de Ações

| Data/Hora (`America/Sao_Paulo`) | Task | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| :--- | :--- | :--- | :--- | :--- |
| 2026-12-13 19:53–20:10 | T4.1–T4.4 | Adicionadas dependências Spring Security, Flyway e JJWT; Flyway habilitado; criada configuração SQLite com diretório automático, pragmas e checkpoint WAL no shutdown; migration V1; utilitário `ChallengeDateUtils`. | `codebase/backend/pom.xml`, `application.yml`, `.env.example`, `config/SqliteDataSourceConfig.java`, `config/SqliteShutdownCheckpoint.java`, `service/ChallengeDateUtils.java`, `src/main/resources/db/migration/V1__init.sql`, `src/test/java/.../ChallengeDateUtilsTest.java` | Implementado. Migration executada em SQLite local: 9 tabelas, 11 índices; constraints de FK verificadas. DDL comparado com a Seção 6.2 de `business-rules-details.md` após normalização: idêntico. |
| 2026-12-13 19:53–20:10 | T4.5–T4.8 | Implementados JWT HS256 (chave Base64 com mínimo de 32 bytes e expiração configurável), principal autenticado, filtros Bearer e token interno, handlers 401/403, SecurityConfig stateless/BCrypt(12)/CORS e bootstrap MASTER. | `security/JwtTokenProvider.java`, `AuthenticatedUser.java`, `JwtAuthenticationFilter.java`, `InternalJobTokenFilter.java`, `CustomAuthenticationEntryPoint.java`, `CustomAccessDeniedHandler.java`, `SecurityConfig.java`, `config/CorsConfig.java`, `config/MasterUserSeeder.java` | Implementado em código. Filtros são registrados somente na cadeia Spring Security. Filtro de job ignora `OPTIONS` para permitir preflight. Não foi possível validar por inicialização Maven/Docker neste ambiente. |
| 2026-12-13 19:53–20:10 | T4.9–T4.11 | Criados repositórios JDBC de usuários, ledger e auditoria; serviços reais de autenticação e gestão de usuários; endpoints de login/cadastro/me/logout e endpoints administrativos de usuários persistidos. Demais endpoints administrativos continuam mockados. | `domain/UserAccount.java`, `repository/UserRepository.java`, `LedgerRepository.java`, `AuditRepository.java`, `service/AuthService.java`, `AdminUserService.java`, `UserSummaryMapper.java`, `exception/ApiException.java`, `controller/AuthController.java`, `controller/AdminController.java`, `GlobalExceptionHandler.java` | Implementado conforme escopo. Soft delete, impedimento de auto-remover MASTER, reativação com zeragem de saldo negativo, bloqueios extras, BCrypt e registros de ledger/auditoria. |
| 2026-12-13 19:53–20:10 | T4.12–T4.15 | Criado `AuthContext` com localStorage Bearer, consulta `/auth/me`, login/logout/refresh; API client injeta JWT e trata 401; layouts guardam rotas autenticadas e MASTER; AppHeader mostra perfil real; login/cadastro e gestão de usuários conectados aos endpoints reais. | `frontend/src/contexts/AuthContext.tsx`, `src/lib/api-client.ts`, `src/app/layout.tsx`, `src/app/(authenticated)/layout.tsx`, `src/app/(authenticated)/admin/layout.tsx`, `src/components/layout/AppHeader.tsx`, `src/app/login/page.tsx`, `src/app/cadastro/page.tsx`, `src/app/(authenticated)/admin/usuarios/page.tsx` | Implementado em código. Frontend não recebeu mecanismos fora do escopo BEARER; páginas de conteúdo, sessões e dashboard continuam mockadas. |
| 2026-12-13 20:10 | T4.6/T4.16 | Corrigido bypass de preflight `OPTIONS` no filtro de token interno; acrescentados cenários de `/auth/me`, logout e preflight na suíte de integração. | `InternalJobTokenFilter.java`, `AuthenticationAndUserManagementIntegrationTest.java` | Testes escritos; execução integral ainda pendente. |
| 2026-12-13 20:10 | T4.16 | Realizadas verificações estáticas: XML (`pom.xml`, Logback), JSON (`package.json`, `tsconfig`), YAML (`application.yml`, Compose, Cloud Build), migration SQLite/FK, sintaxe TS/TSX (32 arquivos, zero erros) e resolução de imports locais `@/` (zero faltantes). `ChallengeDateUtils` compilado isoladamente com `javac` e testado para sexta-feira/fim de semana e concessão em 30 dias. | Artefatos citados acima | Verificações estáticas passaram. Não substituem Maven, Next build ou execução real dos containers. |

## 2. Evidências de Testes Automatizados e Execução

* **Migration SQLite:** executada com SQLite local. Resultado: 9 tabelas e 11 índices criados; constraint de chave estrangeira rejeitou referência inválida. O SQL foi comparado com a Seção 6.2 de `business-rules-details.md` e permaneceu idêntico após normalizar comentários/espaços.
* **`ChallengeDateUtils`:** compilação isolada via `javac` aprovada; sexta-feira (2026-12-11), sábado (2026-12-12) e domingo (2026-12-13) apontaram para segunda-feira (2026-12-14); concessão de bloqueio +30 dias resultou em 2027-01-12.
* **`./mvnw test`:** NÃO EXECUTADO. O Maven Wrapper tentou baixar Apache Maven 3.9.16 e falhou antes da compilação/testes por DNS: `curl: (6) Could not resolve host: dlcdn.apache.org`.
* **`npm run lint` / `npm run build`:** NÃO EXECUTADOS com sucesso neste ambiente. `node_modules` não está instalado; os executáveis `eslint` e `next` não estão disponíveis. A análise sintática de 32 arquivos TypeScript/TSX via TypeScript 5.8.3 passou sem erros; imports locais `@/` resolvidos.
* **`docker compose up --build -d`:** NÃO EXECUTADO neste ambiente; o binário `docker` não está instalado no executor desta sessão. Deve ser validado no computador do usuário, onde Docker Compose foi instalado previamente.
* **Parse estático:** `pom.xml` e `logback-spring.xml` XML válidos; `package.json` e `tsconfig.json` JSON válidos; `application.yml`, `docker-compose.yml` e `cloudbuild.yaml` YAML válidos.

## 3. Divergências, Dúvidas ou Decisões Alinhadas com o Humano

1. **Claim `sub` do JWT:** T4.5 desta sprint exige `subject=username`, enquanto `architecture-details.md` Seção 4.2 define `sub=user.id` e claim separado `username`. A implementação segue a instrução explícita da task (`sub=username`) e mantém `userId` numérico como claim. Divergência registrada para revisão humana/planejador.
2. **Autorização do snapshot Vault:** T4.7 exige token interno para todo `/api/v1/internal/**`; a tabela da arquitetura, Seção 7.1, indica `X-Internal-Job-Token` ou `MASTER` apenas para `/vault-snapshot`. A implementação segue T4.7: token interno obrigatório também para `vault-snapshot`. Divergência registrada para revisão humana/planejador.
3. **Logging local:** o padrão de `APP_LOGS_DIR` no `logback-spring.xml` foi ajustado para `target/test-logs`, permitindo execução local sem tentar gravar em `/app/logs`. O `codebase/backend/.env.example` continua indicando `/app/logs` para o container, cujo Dockerfile cria e dá propriedade do diretório ao usuário da aplicação.
4. **Versões:** `pom.xml`, `frontend/package.json` e `cloudbuild.yaml` permanecem em `0.1.0`; a promoção para `0.1.4` será feita somente no fechamento após aprovação humana, conforme a Seção 4 das tasks. O OpenAPI ainda informa a versão herdada `0.1.2` nesta etapa.

## 4. Validação Humana e Fechamento

* **Status:** `AGUARDANDO_TESTES_LOCAIS_E_VALIDACAO_HUMANA`.
* **Validação Humana Aprovada em:** `____-__-__ __:__` (pendente).
* **Commit Hash:** `não realizado`.
* **Tag Criada e Enviada:** `não realizada` (`v0.1.4` pendente).
* **Push:** não realizado.
* Nenhum arquivo `.env` real, banco SQLite, log local, `node_modules`, `target`, credencial ou chave privada foi incluído no pacote.
