# Sprint 4 — Autenticação e Gestão (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.4` (anterior `0.1.3` $\rightarrow$ tag `v0.1.4`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/business-rules-details.md` (Seções 1, 2, 5.1 e 6 — perfis, cadastro, ciclo de vida, ações de usuários do Master e DDL completo)  
> - `especification/architecture-details.md` (Seções 4.1, 4.2, 4.3, 5 e 7.1/7.4)  
> - `especification/layout-details.md` (Seções 2.2, 3.1, 3.2 e 3.5 — Tela 4 Gestão de Usuários)  
> - `planning/sprint3_logs.md` (estado atual do frontend e ajustes da Sprint 3)

---

## 1. Objetivo e Limites de Escopo da Sprint

> **Status de execução:** `EM_ANDAMENTO`. T4.1–T4.15 implementadas em código; T4.16 e T4.17 permanecem pendentes de execução/validação.

* **Objetivo:** Substituir a autenticação e a gestão de usuários mockadas por **persistência real em SQLite (via Flyway + JDBC)**, **segurança real com Spring Security + BCrypt + JWT**, **proteção de rotas no frontend por perfil (`MASTER` vs `STUDENT`)** e **tela de Gestão de Usuários (`/admin/usuarios`) 100% funcional**, permitindo login com o usuário `admin` (configurado via variáveis de ambiente) e auto-cadastro de novos alunos.
* **Entregável:**
  * Mecanismo de autenticação completo e testável (`login`, `register`, `me`, `logout`).
  * Login funcional com o usuário `MASTER` (`admin`) criado no bootstrap.
  * Tela de Gestão de Usuários (`/admin/usuarios`) funcional (listar/filtrar, criar, distribuir bloqueios, reativar eliminado e remover).
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** implementar lógica real de Home/calendário nem iniciar/finalizar sessões de estudo no banco — pertencem à **Sprint 5** (os endpoints `/api/v1/dashboard`, `/api/v1/contents` e `/api/v1/studies/*` permanecem retornando dados mockados nesta sprint, apenas agora protegidos por autenticação JWT).
  * **NÃO** implementar persistência real de conteúdos (`/api/v1/admin/contents/*`) — pertence à **Sprint 6**.
  * **NÃO** implementar desligamento automático de 2 horas nem aviso sonoro — pertencem à **Sprint 7**.
  * **NÃO** implementar job automático de fechamento diário (`23:59:59`) nem consumo/concessão automática de bloqueios — pertencem à **Sprint 8**.
  * **NÃO** implementar Cookies `HttpOnly`, GCS Vault nem Menu Mobile Drawer — pertencem à **Sprint 10** (manter `AUTH_TRANSPORT_MODE=BEARER` nas Sprints 4 a 9).

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Dependências, Pragmas SQLite e Schema Inicial (`V1__init.sql`)

- [x] **T4.1 — Adicionar dependências de Segurança, Flyway e JWT no `codebase/backend/pom.xml`:**
  - Adicionar:
    - `org.springframework.boot:spring-boot-starter-security`
    - `org.flywaydb:flyway-core` (compatível com SQLite / Spring Boot 3.4+)
    - `io.jsonwebtoken:jjwt-api`, `io.jsonwebtoken:jjwt-impl`, `io.jsonwebtoken:jjwt-jackson` (`0.12.6`)
    - `org.springframework.security:spring-security-test` (escopo `test`)
  - Configurar `spring.flyway.enabled=true` e `spring.flyway.locations=classpath:db/migration` no `application.yml`.

- [x] **T4.2 — Criar `config/SqliteDataSourceConfig.java` com Pragmas e Checkpoint no Shutdown:**
  - Garantir que o diretório pai de `${SQLITE_DB_PATH:/data/cuiudo.db}` exista antes de abrir conexões.
  - Configurar o `DataSource` (SQLite) aplicando na inicialização e em cada conexão os pragmas obrigatórios definidos em `architecture-details.md` Seção 4.1 e `business-rules-details.md` Seção 6:
    - `PRAGMA foreign_keys = ON;`
    - `PRAGMA journal_mode = WAL;`
    - `PRAGMA synchronous = NORMAL;`
    - `PRAGMA busy_timeout = 5000;`
  - Implementar `@PreDestroy` executando `PRAGMA wal_checkpoint(TRUNCATE);` e registrando log `INFO` de encerramento limpo do SQLite.

- [x] **T4.3 — Criar migration `src/main/resources/db/migration/V1__init.sql`:**
  - Copiar integralmente o DDL definido na Seção 6.2 de `business-rules-details.md`, criando todas as 9 tabelas e seus respectivos índices e `CHECK` constraints:
    - `users`, `contents`, `study_sessions`, `study_session_daily_slices`, `admin_adjustments`, `hour_ledger`, `block_card_ledger`, `daily_calendar_status`, `daily_job_runs`.

- [x] **T4.4 — Criar utilitário temporal `service/ChallengeDateUtils.java` (`America/Sao_Paulo`):**
  - Centralizar o `ZoneId OFFICIAL_ZONE = ZoneId.of("America/Sao_Paulo")`.
  - Implementar `todaySP()` (`LocalDate.now(OFFICIAL_ZONE)`), `nowUtcIso()` (`Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()`) e `toDateSP(Instant)`.
  - Implementar `calculateNextBusinessDay(LocalDate baseDate)` conforme `business-rules-details.md` Seção 2.2:
    - Segunda a Quinta $\rightarrow$ `+1 dia`
    - Sexta $\rightarrow$ `+3 dias` (Segunda)
    - Sábado $\rightarrow$ `+2 dias` (Segunda)
    - Domingo $\rightarrow$ `+1 dia` (Segunda)
  - Implementar `calculateNextBlockGrantDate(LocalDate baseDate)` $\rightarrow$ `baseDate.plusDays(30)`.

---

### Bloco B — Segurança Backend (`Spring Security` + `BCrypt` + `JWT`) e Bootstrap `MASTER`

- [x] **T4.5 — Criar `security/JwtTokenProvider.java` e `security/AuthenticatedUser.java`:**
  - Ler `JWT_SECRET` e `JWT_EXPIRATION_MINUTES` (default `480`) do ambiente. Validar no `@PostConstruct` que `JWT_SECRET` possui pelo menos 32 bytes (lançando exceção clara se ausente ou fraco).
  - Gerar tokens assinados com **HS256** contendo `subject` (`username`), `userId` (`Long`), `role` (`MASTER` | `STUDENT`) e `status` (`ATIVO` | `ELIMINADO`).
  - Validar assinatura/expiração e extrair `AuthenticatedUser` (`id`, `username`, `role`, `status`).

- [x] **T4.6 — Criar `security/JwtAuthenticationFilter.java`, `CustomAuthenticationEntryPoint.java` e `CustomAccessDeniedHandler.java`:**
  - `JwtAuthenticationFilter`: extrair token do header `Authorization: Bearer <token>` (estruturando um método auxiliar `resolveToken(HttpServletRequest)` para facilitar suporte a cookie na Sprint 10). Se válido, popular `SecurityContextHolder` com `SimpleGrantedAuthority("ROLE_" + user.role())` e adicionar `userId` no MDC do log.
  - `CustomAuthenticationEntryPoint`: retornar HTTP `401` com `ApiErrorResponse` (`erro = "NAO_AUTENTICADO"`, mensagem em PT-BR `"Autenticação necessária ou sessão expirada."`).
  - `CustomAccessDeniedHandler`: retornar HTTP `403` com `ApiErrorResponse` (`erro = "ACESSO_NEGADO"`, mensagem em PT-BR `"Você não possui permissão para acessar este recurso."`).

- [x] **T4.7 — Configurar `security/SecurityConfig.java`:**
  - Configurar `PasswordEncoder` retornando `new BCryptPasswordEncoder(12)`.
  - Desabilitar CSRF (modo `BEARER` stateless nas Sprints 4–9; será reabilitado/adaptado para Cookie na Sprint 10), ativar `CorsConfigurationSource` lendo `CORS_ALLOWED_ORIGINS` e definir `SessionCreationPolicy.STATELESS`.
  - Regras de autorização:
    - `permitAll()`: `POST /api/v1/auth/login`, `POST /api/v1/auth/register`, `GET /api/v1/health`, `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs/**`, `OPTIONS /**`.
    - `/api/v1/admin/**`: `hasRole("MASTER")`.
    - `/api/v1/internal/**`: validar header `X-Internal-Job-Token` contra `${INTERNAL_SCHEDULER_TOKEN}` (retornando `401` se inválido).
    - Qualquer outra rota `/api/v1/**`: `authenticated()`.

- [x] **T4.8 — Criar `config/MasterUserSeeder.java` (`ApplicationRunner`):**
  - Ao iniciar a aplicação (após o Flyway rodar), verificar se existe algum usuário ativo com `role = 'MASTER'`.
  - Se não existir, ler `ADMIN_DEFAULT_USERNAME` e `ADMIN_DEFAULT_PASSWORD` do ambiente (nunca hardcoded no código), aplicar `passwordEncoder.encode(...)` e inserir na tabela `users`:
    - `username`: valor de `ADMIN_DEFAULT_USERNAME` (ex.: `admin`)
    - `display_name`: `"Administrador Master"`
    - `role`: `'MASTER'`
    - `status`: `'ATIVO'`
    - `is_challenge_exempt`: `1`
    - `balance_minutes`: `0`
    - `block_cards`: `0`
    - `first_deduction_date` e `next_block_grant_date`: datas válidas `YYYY-MM-DD` em `America/Sao_Paulo`.
  - Logar `INFO` confirmando criação do usuário `MASTER` (sem jamais logar a senha!).

---

### Bloco C — Repositórios JDBC e Serviços Reais (`AuthService` e `AdminUserService`)

- [x] **T4.9 — Criar repositórios JDBC (`UserRepository`, `LedgerRepository`, `AuditRepository`):**
  - `UserRepository`: métodos para `findActiveByUsernameIgnoreCase`, `findActiveById`, `existsActiveByUsernameIgnoreCase`, `findAllActiveFiltered(status, busca)`, `insert`, `updateStatusAndBalance`, `softDelete` e `closeActiveSessionByAdmin(userId, endedAt)` (para encerrar eventual sessão aberta ao remover usuário).
  - `LedgerRepository`: métodos para inserir em `hour_ledger` (`insertHourEntry`) e `block_card_ledger` (`insertBlockCardEntry`).
  - `AuditRepository`: método `insertAdminAdjustment(...)` gravando na tabela `admin_adjustments`.

- [x] **T4.10 — Implementar `service/AuthService.java` e atualizar `AuthController.java`:**
  - **`login(LoginRequest)`:**
    - Busca usuário com `deleted_at IS NULL` pelo `username` (trim, case-insensitive).
    - Se não encontrado, `status == 'REMOVIDO'` ou `!passwordEncoder.matches(...)`: lança exceção de credenciais inválidas (`401 Unauthorized`, mensagem `"Usuário ou senha inválidos."`) e loga `WARN`.
    - Permite login tanto de `ATIVO` quanto de `ELIMINADO` (conforme `business-rules-details.md` Seção 2.3).
    - Gera JWT via `JwtTokenProvider` e retorna `LoginResponse` com `UserSummaryResponse` real (incluindo `saldoFormatado` calculado a partir de `balance_minutes`).
  - **`register(RegisterRequest)` (`@Transactional`):**
    - Normaliza `username` (`trim`). Se já existir usuário com `deleted_at IS NULL`, retorna `409 Conflict` (`"Este nome de usuário já está em uso."`).
    - Insere `STUDENT` com `status = 'ATIVO'`, `is_challenge_exempt = 0`, `balance_minutes = 0`, `block_cards = 1`, `first_deduction_date = nextBusinessDay(todaySP)`, `next_block_grant_date = todaySP.plusDays(30)`.
    - Registra `INITIAL_GRANT` (`delta_cards = +1`, `balance_after_cards = 1`) em `block_card_ledger`.
    - Retorna `201 Created` (`RegisterResponse`).
  - **`getCurrentUser(Long userId)`:** busca dados atualizados do usuário autenticado no SQLite para `GET /api/v1/auth/me`.

- [x] **T4.11 — Implementar `service/AdminUserService.java` e conectar endpoints de usuários em `AdminController.java`:**
  - **`listUsers(status, busca)`:** retorna lista real do SQLite (`deleted_at IS NULL`).
  - **`createUser(AdminCreateUserRequest, Long adminId)` (`@Transactional`):** cria `STUDENT` (mesma regra do auto-cadastro + `INITIAL_GRANT`) e grava `CREATE_USER` em `admin_adjustments`.
  - **`deleteUser(Long targetUserId, Long adminId)` (`@Transactional`):**
    - Impede que o `MASTER` remova a si mesmo (`targetUserId.equals(adminId)` $\rightarrow$ `400 Bad Request`: `"Você não pode remover sua própria conta."`).
    - Retorna `404 Not Found` se usuário não existir ou já estiver removido.
    - Encerra eventual sessão `EM_ANDAMENTO` do usuário (`FINALIZADA_ADMIN`), marca `status = 'REMOVIDO'` e `deleted_at = nowUtcIso()`, e grava `DELETE_USER` em `admin_adjustments`.
  - **`reactivateUser(Long targetUserId, ReactivateUserRequest, Long adminId)` (`@Transactional`):**
    - Exige que o usuário exista e tenha `status == 'ELIMINADO'` (senão `400 Bad Request`: `"Apenas usuários eliminados podem ser reativados."`).
    - Se `balance_minutes < 0`, grava `ADMIN_REACTIVATION_RESET` (`delta = -balance_minutes`, `balance_after = 0`) em `hour_ledger` e zera `balance_minutes = 0`.
    - Atualiza `status = 'ATIVO'`, `eliminated_at = null`, `first_deduction_date = nextBusinessDay(todaySP)`, `next_block_grant_date = todaySP.plusDays(30)`.
    - Se `bloqueiosExtras != null && bloqueiosExtras > 0`, incrementa `block_cards` e grava `ADMIN_GRANT` em `block_card_ledger`.
    - Grava `REACTIVATE_USER` em `admin_adjustments` e retorna `ReactivateUserResponse`.
  - **`grantBlockCards(Long targetUserId, GrantBlocksRequest, Long adminId)` (`@Transactional`):**
    - Exige usuário `STUDENT` com `deleted_at IS NULL` (retorna `400 Bad Request` se `is_challenge_exempt == 1`).
    - Soma `quantidade` em `block_cards`, grava `ADMIN_GRANT` em `block_card_ledger` e `GRANT_BLOCK_CARDS` em `admin_adjustments`.
  - *(Nota: manter nos demais métodos do `AdminController` — conteúdos, sessões, audit-logs — as respostas mockadas da Sprint 2 até as Sprints 6 e 9, garantindo que já exijam `ROLE_MASTER`).*

---

### Bloco D — Autenticação, Guarda de Rotas e Gestão Real de Usuários no Frontend

- [x] **T4.12 — Criar `src/contexts/AuthContext.tsx` e hook `useAuth`:**
  - Gerenciar estado `{ user: UserSummary | null, token: string | null, isLoading: boolean }`.
  - Persistir `token` em `localStorage` (`cuiudo_access_token`) neste estágio `BEARER` (Sprints 4–9).
  - Ao carregar a aplicação, se houver token salvo, consultar `GET /api/v1/auth/me` para validar sessão e hidratar `user`; se retornar `401`, limpar token e redirecionar para `/login`.
  - Expor `login(username, password)`, `logout()` (chama `POST /api/v1/auth/logout`, limpa estado/storage e redireciona para `/login`) e `refreshUser()`.
  - Envolver a aplicação com `<AuthProvider>` no `src/app/layout.tsx`.

- [x] **T4.13 — Atualizar `src/lib/api-client.ts` para injetar JWT Bearer e tratar `401`/`403`:**
  - Ler o token armazenado e anexar `Authorization: Bearer <token>` automaticamente em todas as requisições autenticadas.
  - Em caso de resposta HTTP `401` (fora da rota `/auth/login`), limpar o token local e disparar redirecionamento para `/login`.

- [x] **T4.14 — Implementar Proteção de Rotas e Controle de Acesso no `AppHeader`:**
  - **`src/app/(authenticated)/layout.tsx`:** enquanto `isLoading` for `true`, exibir tela/spinner de verificação de sessão; se `!user`, redirecionar imediatamente para `/login`.
  - **`src/app/(authenticated)/admin/layout.tsx`:** verificar `user?.perfil === 'MASTER'`; caso contrário (`STUDENT`), exibir toast `"Acesso restrito ao administrador."` e redirecionar para `/`.
  - **`src/components/layout/AppHeader.tsx`:**
    - Exibir o `user.nomeExibicao` real e badge dinâmico (`Master` se `perfil === 'MASTER'`, `Eliminado` em vermelho se `status === 'ELIMINADO'`, `Ativo` caso contrário).
    - Renderizar os links **`Usuários`**, **`Conteúdos`** e **`Gerenciar Horas`** **somente** quando `user.perfil === 'MASTER'` (ocultos no DOM para `STUDENT`).
    - Conectar o botão `Sair` à função real `logout()`.

- [x] **T4.15 — Conectar `/login`, `/cadastro` e `/admin/usuarios` aos endpoints reais:**
  - **`/login`:** usar `useAuth().login(...)`, exibir erro inline em PT-BR se `401` (`"Usuário ou senha inválidos."`) e redirecionar para `/` em caso de sucesso. Se já estiver logado, redirecionar para `/`.
  - **`/cadastro`:** enviar para `POST /api/v1/auth/register` real, exibir erro inline/toast se `409` (`"Este nome de usuário já está em uso."`) e redirecionar para `/login` após cadastro bem-sucedido.
  - **`/admin/usuarios`:**
    - Listar usuários reais do SQLite com filtros funcionais (`status` e `busca`).
    - Conectar modais **`+ Novo Usuário`**, **`Distribuir Bloqueios`**, **`Reativar`** e **`Remover`** às chamadas reais e revalidar a lista imediatamente após cada mutação com toasts de confirmação em PT-BR.

---

### Bloco E — Testes Automatizados de Segurança/Integração e Validação Humana

- [ ] **T4.16 — Criar testes de integração (`@SpringBootTest` + `MockMvc`) cobrindo autenticação e gestão de usuários:**
  - Utilizar banco SQLite temporário por execução de teste (`@DynamicPropertySource` apontando `SQLITE_DB_PATH` para arquivo temporário) e variáveis `ADMIN_DEFAULT_USERNAME=admin`, `ADMIN_DEFAULT_PASSWORD=admin-test-pass`.
  - Testar:
    1. Bootstrap cria o usuário `MASTER` (`admin`) com hash BCrypt.
    2. `POST /api/v1/auth/login` com `admin` retorna `200` + JWT válido; senha errada retorna `401`.
    3. `POST /api/v1/auth/register` cria `STUDENT` com `1` bloqueio inicial, `balance_minutes = 0` e `first_deduction_date` no próximo dia útil (testar inclusive cenário de sexta-feira/fim de semana em `ChallengeDateUtilsTest`).
    4. Acesso a `/api/v1/dashboard` sem token retorna `401`; com token `STUDENT` retorna `200`.
    5. Acesso a `/api/v1/admin/users` com token `STUDENT` retorna `403 Forbidden`; com token `MASTER` retorna `200`.
    6. Fluxo completo admin: criar aluno $\rightarrow$ conceder `+2` bloqueios $\rightarrow$ simular estado `ELIMINADO` com saldo negativo $\rightarrow$ reativar (verificando saldo zerado para `0` e status `ATIVO`) $\rightarrow$ remover (verificando soft delete e bloqueio de login `401`).
  - Executar `./mvnw test` e confirmar 100% de aprovação.

- [ ] **T4.17 — Validar build completo e execução via `docker compose up --build -d`:**
  - Subir backend e frontend e validar logs sem erros de Flyway ou Spring Security.

---

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 5)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Subir o Ambiente Atualizado:**
   - Executar `docker compose up --build -d` na raiz do repositório.
   - Conferir nos logs do backend (`docker compose logs backend`) que o Flyway aplicou `V1__init.sql` e o `MasterUserSeeder` criou o usuário `admin`.
2. **Testar Proteção de Rotas (Sem Login):**
   - Abrir uma aba anônima e tentar acessar diretamente `http://localhost:3000/` e `http://localhost:3000/admin/usuarios`.
   - Confirmar que ambas redirecionam automaticamente para `http://localhost:3000/login`.
3. **Testar Login como Administrador (`MASTER`):**
   - Na tela `/login`, entrar com o usuário e senha definidos no `codebase/backend/.env` (`admin` / senha configurada).
   - Confirmar redirecionamento para `/` exibindo `"Administrador Master"` no cabeçalho e os links administrativos (`Usuários`, `Conteúdos`, `Gerenciar Horas`).
4. **Testar Gestão Completa de Usuários (`/admin/usuarios`):**
   - Criar um novo aluno pelo modal **`+ Novo Usuário`** (ex.: `aluno1` / `Aluno Teste` / `123456`) e confirmar que ele aparece na tabela como `Ativo`, saldo `0h 00min` e `1` bloqueio.
   - Clicar em **`Distribuir Bloqueios`** para `aluno1`, conceder `+2` bloqueios e confirmar que o contador sobe para `3`.
   - Clicar em **`Sair`** no cabeçalho.
5. **Testar Auto-Cadastro e Controle de Acesso de Aluno (`STUDENT`):**
   - Na tela `/login`, clicar em **`Cadastre-se`** e cadastrar um segundo aluno (`aluno2`).
   - Fazer login com `aluno2`.
   - Confirmar que no cabeçalho **não aparecem** os links `Usuários`, `Conteúdos` nem `Gerenciar Horas`.
   - Tentar acessar `http://localhost:3000/admin/usuarios` diretamente pela barra de endereços e confirmar que o sistema bloqueia e redireciona para `/` com aviso de acesso restrito.
6. **Testar Remoção de Usuário:**
   - Sair de `aluno2`, logar novamente como `admin`, ir em `/admin/usuarios` e clicar em **`Remover`** em `aluno2`.
   - Sair, tentar logar com `aluno2` e confirmar que o login é recusado (`Usuário ou senha inválidos.`).

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.4`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint4_logs.md`.
3. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-4): autenticacao JWT/BCrypt, SQLite Flyway e gestao real de usuarios (v0.1.4)"
   git tag -a v0.1.4 -m "Sprint 4 concluída e validada - Autenticação e Gestão"
   git push origin main --follow-tags
   ```