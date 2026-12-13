# Especificação Detalhada de Arquitetura — Projeto Desafio Cuiudo

> **Documento fonte:** [`archicterure.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/archicterure.md) (nomenclatura atualizada para `architecture-details.md` conforme decisão de alinhamento)  
> **Documentos relacionados:** [`project.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/project.md), [`business-rules-details.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/business-rules-details.md), [`layout.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/layout.md), [`infra-devops.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/infra-devops.md), [`planning.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/planning/planning.md)  
> **Escopo:** Definição detalhada de arquitetura, stack e versões mínimas, organização de módulos, estratégias de renderização do frontend, segurança, logging, persistência SQLite/WAL/Litestream, mecanismo de Vault e contratos completos da API REST (BFF).

---

## 1. Visão Geral da Arquitetura e Alinhamento de Escopo

1. **Topologia de Dois Assets Independentes:**
   - **`./codebase/frontend`:** Aplicação web responsiva em Next.js + React + Tailwind CSS + Shadcn/UI. Não possui acesso direto a banco de dados, arquivos no servidor ou serviços GCP; comunica-se exclusivamente com o backend via HTTP/REST.
   - **`./codebase/backend`:** Webservice Java + Spring Boot atuando como **BFF (Backend-for-Frontend)** exclusivo do **Desafio Cuiudo**, expondo API REST autenticada, documentação pública Swagger/OpenAPI, persistência em SQLite (modo WAL) e integração de infraestrutura na Sprint 10 (Secret Manager e GCS Vault).
2. **Remoção da PokeAPI:**
   - Conforme alinhamento com o proprietário do projeto, todas as referências à `PokeAPI` e ao título `"PPTNC Poke Deck"` constantes nos documentos iniciais foram **removidas do escopo**.
   - O padrão **Facade** solicitado em `archicterure.md` é aplicado diretamente ao domínio do **Desafio Cuiudo** (ex.: endpoint agregado `GET /api/v1/dashboard` que compõe resumo do aluno, sessão ativa, calendário mensal, Top 3 conteúdos e alunos online em uma única chamada consistente).

```mermaid
flowchart LR
    User["Navegador (Desktop / Mobile)"] -->|HTTP/REST + JWT / Cookie HttpOnly| FE["Frontend Container\nNext.js + Tailwind + Shadcn/UI"]
    FE -->|HTTP/REST Autenticado (BFF)| BE["Backend Container\nJava 21 + Spring Boot 3.4"]
    BE -->|JDBC + WAL + Busy Timeout| DB[("SQLite\n(/data/cuiudo.db)")]
    BE -->|Append I/O| LOGS["Arquivos de Log\n(/app/logs/*.log)"]
    BE -->|VACUUM INTO + Integrity Check| TMP["Temp Efêmero\n(/app/tmp)"]
    BE -.->|Sprint 10: Snapshot + SHA-256| VAULT[("GCS Bucket Vault\n(Retention Policy / Sem Delete)")]
    LS["Sidecar/Processo Litestream\n(Cloud Run max-instances=1)"] -.->|Replicação WAL Contínua| GCS_REPL[("GCS Bucket Replicação WAL")]
    DB -.-> LS
    SM["GCP Secret Manager"] -.->|Chaves Cookies HttpOnly / Segredos| BE
    CS["Cloud Scheduler"] -->|POST /api/v1/internal/jobs/*| BE
```

---

## 2. Stack Tecnológica, Versões Mínimas e Estrutura de Pastas

### 2.1 Estrutura do Repositório de Código

```text
./codebase/
├── frontend/
│   ├── Dockerfile
│   ├── .env.example
│   ├── package.json
│   ├── next.config.ts
│   ├── tailwind.config.ts
│   ├── components.json
│   └── src/
│       ├── app/                    # Rotas App Router (/login, /cadastro, /, /admin/*)
│       ├── components/             # Componentes UI (Shadcn/UI) e componentes de domínio
│       ├── hooks/                  # Hooks SWR, cronômetro de sessão e alerta sonoro
│       ├── lib/                    # Cliente HTTP BFF, formatadores PT-BR, validadores Zod
│       └── types/                  # Contratos TypeScript espelhando DTOs da API
└── backend/
    ├── Dockerfile
    ├── .env.example
    ├── pom.xml
    └── src/
        ├── main/
        │   ├── java/br/com/cuiudo/desafio/
        │   │   ├── config/         # Security, CORS, SQLite PRAGMAs, OpenAPI, Timezone, Shutdown
        │   │   ├── controller/     # Controllers REST (Auth, Dashboard, Study, Admin, Internal, Health)
        │   │   ├── dto/            # Records Java (request/response com Bean Validation PT-BR)
        │   │   ├── exception/      # Exceções de domínio e @RestControllerAdvice global
        │   │   ├── repository/     # Repositórios Spring JDBC (NamedParameterJdbcTemplate)
        │   │   ├── security/       # JWT Provider, Cookie/Bearer Filter, Principal, BCrypt
        │   │   ├── service/        # Regras de negócio, DashboardFacade, DailyClosing, Vault
        │   │   └── scheduler/      # Timeout 2h, Fechamento Diário + Catch-Up, Vault periódico
        │   └── resources/
        │       ├── application.yml
        │       ├── logback-spring.xml
        │       └── db/migration/   # Scripts Flyway compatíveis com SQLite (V1__, V2__...)
        └── test/
            └── java/br/com/cuiudo/desafio/
```

### 2.2 Versões Mínimas Requeridas — Frontend (`./codebase/frontend`)

| Tecnologia / Pacote | Versão Mínima | Finalidade |
| :--- | :--- | :--- |
| **Node.js** | `>= 20.18.0` (LTS) | Runtime JavaScript e build Next.js `standalone` |
| **npm** | `>= 10.8.0` | Gerenciamento de dependências (`package-lock.json`) |
| **TypeScript** | `>= 5.6.0` | Tipagem estrita alinhada aos contratos REST |
| **Next.js** | `>= 15.1.0` | Framework React com App Router, SSR e build otimizado |
| **React / React-DOM** | `>= 19.0.0` | Renderização de componentes |
| **Tailwind CSS** | `>= 3.4.14` | Estilização utilitária responsiva (desktop e mobile) |
| **Shadcn/UI** (Radix UI + CVA + `clsx` + `tailwind-merge`) | CLI atual / Radix `>= 1.1.0` | Biblioteca de componentes acessíveis (Dialog, Table, Button, Input, Badge, Card, Sheet/Menu Mobile) |
| **`lucide-react`** | `>= 0.460.0` | Iconografia (calendário, escudo/bloqueio, caveira, sininho, relógio, menu) |
| **`swr`** | `>= 2.2.5` | Revalidação automática periódica (`polling`) da Home e listas online/admin |
| **`react-hook-form`** | `>= 7.53.0` | Controle performático de formulários |
| **`zod` + `@hookform/resolvers`** | `>= 3.23.8` / `>= 3.9.0` | Validação client-side com mensagens em PT-BR |
| **ESLint + Testing (`vitest` / `@testing-library/react` opcional)** | `>= 8.57.0` / `>= 2.1.0` | Lint e verificação estática/unitária de componentes |

### 2.3 Versões Mínimas Requeridas — Backend (`./codebase/backend`)

| Tecnologia / Dependência | Versão Mínima | Finalidade |
| :--- | :--- | :--- |
| **Java (JDK)** | `>= 21` (LTS — Temurin) | Linguagem base com Virtual Threads e Records |
| **Maven (via `mvnw`)** | `>= 3.9.6` | Build reproduzível e gerenciamento de dependências |
| **Spring Boot** | `>= 3.4.0` | Container web, DI, configuração por ambiente e Actuator/Lifecycle |
| **`spring-boot-starter-web`** | `3.4.x` | Endpoints REST, Jackson JSON e tratamento global de exceções |
| **`spring-boot-starter-security`** | `3.4.x` | Filtros HTTP, controle de acesso por `role` (`MASTER`/`STUDENT`) e **`BCryptPasswordEncoder`** |
| **`spring-boot-starter-validation`** | `3.4.x` | Validação declarativa de DTOs (`@NotBlank`, `@Min`, `@Size`) em PT-BR |
| **`spring-boot-starter-jdbc`** | `3.4.x` | Acesso direto determinístico ao SQLite sem conflitos de dialeto ORM/Hibernate |
| **`org.flywaydb:flyway-core`** | `>= 10.20.0` | Versionamento controlado de schema SQLite (`V1__init.sql`, etc.) |
| **`org.xerial:sqlite-jdbc`** | `>= 3.47.1.0` | Driver nativo SQLite com suporte a WAL e `PRAGMA` |
| **`io.jsonwebtoken:jjwt-*` (`api`, `impl`, `jackson`)** | `>= 0.12.6` | Emissão e verificação HMAC-SHA256 (`HS256`) de tokens JWT |
| **`org.springdoc:springdoc-openapi-starter-webmvc-ui`** | `>= 2.7.0` | Documentação pública interativa Swagger UI (`/swagger-ui.html`) e OpenAPI 3 (`/v3/api-docs`) |
| **`com.google.cloud:google-cloud-storage`** | `>= 2.45.0` | Envio de snapshots validados do SQLite e checksum SHA-256 ao bucket Vault (Sprint 10) |
| **SLF4J + Logback** (`spring-boot-starter-logging`) | `3.4.x` | Escrita com `append` em arquivo texto simples (`INFO`, `WARN`, `ERROR`) |
| **Litestream** (binário no container de produção) | `>= 0.3.13` | Replicação contínua de WAL do SQLite para GCS no Cloud Run (detalhes de empacotamento em `infra-devops-details.md`) |

> [!NOTE]
> **Por que Spring JDBC + Flyway em vez de Hibernate/JPA?**  
> O SQLite possui particularidades (índices únicos parciais `WHERE status = 'EM_ANDAMENTO'`, `PRAGMA journal_mode = WAL`, `VACUUM INTO`, `PRAGMA integrity_check` e controle preciso de `busy_timeout`). Com `NamedParameterJdbcTemplate`/`JdbcClient` + `Flyway`, todas as queries e constraints de [`business-rules-details.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/business-rules-details.md) executam exatamente como especificadas, sem tradução opaca de dialeto.

---

## 3. Especificação do Frontend e Estratégia de Renderização

### 3.1 Regras Arquiteturais do Frontend
1. **Zero acesso direto a dados externos ou banco:** Todo dado de negócio provém exclusivamente dos endpoints do Backend BFF.
2. **Zero persistência de domínio local:** O frontend não armazena banco de horas, calendário ou histórico offline; apenas estado de UI e (nas Sprints 4–9) o token JWT até a migração para Cookies `HttpOnly` na Sprint 10.
3. **Resolução de URL da API:**
   - Chamadas client-side usam `NEXT_PUBLIC_API_BASE_URL` (injetada no build/runtime via `.env` / Cloud Build — ou proxy Next.js `/api/proxy/*` caso necessário para Cookies `HttpOnly` same-origin em domínios distintos!).
   - **Atenção para Cookies `HttpOnly` entre origens na Sprint 10:** Se Frontend e Backend rodarem em subdomínios distintos no Cloud Run (ex.: `frontend-xxx.run.app` e `backend-xxx.run.app`), navegadores modernos bloqueiam ou restringem cookies `SameSite=Lax` cross-site. **Solução arquitetural recomendada:** Na Sprint 10, o Frontend (Next.js Route Handler / `rewrites` ou BFF proxy interno) ou `SameSite=None; Secure` com CORS restrito (e preferencialmente **proxy server-side do Next.js `/bff/*` -> `${BACKEND_INTERNAL_URL}/api/v1/*`** repassando o cookie `Set-Cookie` e `Cookie` em same-origin!) elimina bloqueios de terceiros em Safari/Chrome! Detalharemos ambos os caminhos de forma compatível com `BACKEND_URL` via `.env`.

### 3.2 Mapa de Páginas e Estratégia de Renderização (`SSG` / `SSR` / `ISR` / `SWR`)

| Rota | Página | Público / Protegido | Estratégia Escolhida | Justificativa Técnica |
| :--- | :--- | :--- | :--- | :--- |
| **`/login`** | Login | Pública | **SSG + CSR** (formulário interativo) | Página sem dados variáveis por usuário; o shell estático carrega instantaneamente e o cliente submete credenciais ao backend. |
| **`/cadastro`** | Cadastro de Aluno | Pública | **SSG + CSR** (formulário interativo) | Página pública acessível a partir do Login; formulário validado com Zod envia `POST /api/v1/auth/register`. |
| **`/`** (ou `/home`) | Home do Desafio Cuiudo | Logada (`STUDENT` e `MASTER`) | **SSR (verificação/shell) + SWR** | Dados altamente dinâmicos e individuais (banco de horas, calendário, Top 3) + dados em tempo quase real (tabela `"Cuiudos estudando"`). **SWR** revalida automaticamente a cada `15s` e ao focar a janela (`revalidateOnFocus: true`). |
| **`/admin/usuarios`** | Gestão de Usuários | Logada (`MASTER`) | **CSR protegido + SWR** | Exclusiva do Master; lista mutável de usuários (`ATIVO`, `ELIMINADO`, `REMOVIDO`) com ações de criar, remover, reativar e distribuir bloqueios. |
| **`/admin/conteudos`** | Gestão de Conteúdos | Logada (`MASTER`) | **CSR protegido + SWR** | Exclusiva do Master; CRUD (criação e remoção lógica) do catálogo de matérias/conteúdos. |
| **`/admin/horas`** | Remoção de Horas / Sessões Esquecidas | Logada (`MASTER`) | **CSR protegido + SWR** | Exclusiva do Master; exibe sessões ativas/finalizadas para encerrar sessões esquecidas ou estornar minutos indevidos com justificativa. |
| **`/admin`** | Redirecionamento / Visão Geral Admin | Logada (`MASTER`) | **SSR/Redirect** | Redireciona para `/admin/usuarios`. |

> [!NOTE]
> **Por que não usar `ISR` nas telas logadas?**  
> O `ISR` (Incremental Static Regeneration) gera cache compartilhado no servidor por tempo determinado, o que é inadequado para dados autenticados individuais e para contagem ao vivo de alunos estudando no momento. Logo, `SSG` aplica-se somente às rotas públicas estáticas (`/login`, `/cadastro`) e **`SSR + SWR`** aplica-se à área autenticada.

---

## 4. Segurança, Autenticação e Evolução de Sessão

### 4.1 Política de Variáveis de Ambiente (`.env`)
Nenhuma senha, segredo, URL ou chave de assinatura pode estar hardcoded no código. Variáveis obrigatórias do backend:
- `SPRING_PROFILES_ACTIVE`: `dev` ou `prod`
- `SERVER_PORT`: `8080`
- `SQLITE_DB_PATH`: caminho absoluto do arquivo `.db` (ex.: `/data/cuiudo.db`)
- `APP_LOGS_DIR`: diretório de logs em I/O (ex.: `/app/logs`)
- `APP_TEMP_DIR`: diretório efêmero temporário (ex.: `/app/tmp`)
- `ADMIN_DEFAULT_USERNAME` / `ADMIN_DEFAULT_PASSWORD`: credenciais iniciais do usuário `MASTER` (apenas utilizadas se não existir nenhum `MASTER` no banco)
- `JWT_SECRET`: chave HMAC-SHA256 com no mínimo **256 bits (32+ bytes em Base64)** — em produção na Sprint 10, injetada diretamente do **GCP Secret Manager**
- `JWT_EXPIRATION_MINUTES`: tempo de vida do token (padrão: `480` minutos = 8 horas)
- `AUTH_TRANSPORT_MODE`: `BEARER` (Sprints 4–9) ou `COOKIE_HTTPONLY` (Sprint 10), permitindo transição limpa e controlada!
- `AUTH_COOKIE_NAME`: `cuiudo_access_token`
- `AUTH_COOKIE_SECURE`: `false` (local HTTP) / `true` (produção HTTPS)
- `AUTH_COOKIE_SAMESITE`: `Lax` (ou `None` se cross-site HTTPS sem proxy)
- `CORS_ALLOWED_ORIGINS`: lista separada por vírgulas (ex.: `http://localhost:3000`)
- `INTERNAL_SCHEDULER_TOKEN`: token secreto exigido em `POST /api/v1/internal/jobs/*`
- `VAULT_GCS_BUCKET` / `VAULT_ENABLED`: configuração do bucket GCS de snapshots na Sprint 10

### 4.2 Armazenamento de Senhas e Regras de Autenticação
1. **Hash de Senha:** **`BCryptPasswordEncoder(12)`** (Spring Security). Nunca `MD5`, `SHA-256` puro ou texto plano.
2. **Modelo de Claims do JWT (`HS256`):**
   - `sub`: `user.id` (ID numérico em string)
   - `username`: `user.username`
   - `displayName`: `user.display_name`
   - `role`: `MASTER` ou `STUDENT`
   - `jti`: UUID v4 único do token
   - `iat`: timestamp de emissão
   - `exp`: timestamp de expiração (`iat + JWT_EXPIRATION_MINUTES`)
3. **Verificação em toda requisição autenticada (`JwtAuthenticationFilter`):**
   - Extrai o JWT do cookie `AUTH_COOKIE_NAME` (quando `COOKIE_HTTPONLY`) ou do header `Authorization: Bearer <token>` (quando `BEARER` / ou aceitando ambos no período de transição, priorizando cookie na Sprint 10).
   - Valida assinatura HMAC com `JWT_SECRET` e expiração `exp`.
   - Consulta o usuário no SQLite (ou cache leve invalidável) para confirmar que `deleted_at IS NULL` (se um usuário for `REMOVIDO` pelo Master, o token já emitido é imediatamente rejeitado com `401 Unauthorized`!).
   - Atualiza `SecurityContextHolder` com a autoridade `ROLE_MASTER` ou `ROLE_STUDENT`.
4. **Proteção de Rotas no Spring Security:**
   - **Públicas:** `POST /api/v1/auth/login`, `POST /api/v1/auth/register`, `GET /api/v1/health`, `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs/**`.
   - **Internas (Scheduler):** `/api/v1/internal/**` (validação dedicada de `X-Internal-Job-Token` em tempo constante `MessageDigest.isEqual`).
   - **Exclusivas Master:** `/api/v1/admin/**` (`hasRole("MASTER")`).
   - **Área Logada Geral:** demais rotas `/api/v1/**` (`authenticated()`).
5. **Segurança do Cookie `HttpOnly` na Sprint 10:**
   - `Set-Cookie: cuiudo_access_token=<jwt>; HttpOnly; Path=/; Max-Age=28800; SameSite=Lax; Secure` (com `Secure` ligado em produção).
   - A chave `JWT_SECRET` usada para assinar e verificar o token contido no cookie `HttpOnly` reside isolada no **GCP Secret Manager** (`projects/pptnc-stage/secrets/cuiudo-jwt-secret`).
   - Como proteção adicional contra **CSRF** quando em modo Cookie, o backend valida o header `Origin`/`Referer` contra `CORS_ALLOWED_ORIGINS` em requisições mutáveis (`POST`, `PUT`, `PATCH`, `DELETE`) e/ou exige header customizado `X-Requested-With: CuiudoWeb` enviado pelo cliente BFF.

### 4.3 Política de CORS
- Registrada via `CorsConfigurationSource` integrada ao `HttpSecurity.cors(...)`:
  - `allowedOrigins`: explicitamente lidas de `CORS_ALLOWED_ORIGINS` (proibido `*`).
  - `allowedMethods`: `GET, POST, PUT, PATCH, DELETE, OPTIONS`.
  - `allowedHeaders`: `Authorization, Content-Type, X-Requested-With`.
  - `allowCredentials`: `true` (obrigatório para envio/recebimento de Cookies `HttpOnly`).
  - `maxAge`: `3600`.

---

## 5. Observabilidade, Tratamento de Erros e Logging em I/O

1. **Níveis e Destinos (`logback-spring.xml`):**
   - Saída dupla em `dev`/`prod`: `CONSOLE` (para captura nativa do Cloud Logging no Cloud Run) + **`FILE` (`FileAppender` / `RollingFileAppender` com `append=true`)** gravando em `${APP_LOGS_DIR}/cuiudo-backend.log` em texto simples legível:
     - Padrão: `%d{yyyy-MM-dd HH:mm:ss.SSS,America/Sao_Paulo} %-5level [%X{correlationId:-sistema}] %logger{36} - %msg%n`
   - **Regra de severidade (`archicterure.md` L31):**
     - **`INFO`:** apenas logado (inicialização, criação do Master, início/fim de sessão, fechamento diário, snapshot do Vault).
     - **`WARN`:** capturado, tratado e logado (tentativa de login inválido, acesso `403`, tentativa de iniciar segunda sessão `409`, regra de negócio recusada, tentativa de remover horas além do limite).
     - **`ERROR`:** capturado, tratado e logado com stacktrace no arquivo (exceção não tratada `500`, falha de I/O no SQLite, falha de `PRAGMA integrity_check`, falha de upload para o GCS Vault).
2. **Filtro de `Correlation-Id`:**
   - Cada requisição HTTP recebe ou propaga um `X-Correlation-Id` (UUID) no MDC do SLF4J e devolve no header de resposta para rastreio completo nos logs.
3. **Formato Padronizado de Erro JSON (`PT-BR`):**
   ```json
   {
     "timestamp": "2026-12-10T18:30:00Z",
     "status": 409,
     "erro": "CONFLITO_DE_NEGOCIO",
     "mensagem": "Você já possui uma sessão de estudo em andamento.",
     "caminho": "/api/v1/studies/start",
     "correlationId": "9f2a1c4b-8d3e-4a12-9b10-001122334455",
     "detalhes": []
   }
   ```
   *(Para erros de validação `400 Bad Request`, `detalhes` contém lista de `{ "campo": "username", "mensagem": "..." }` em PT-BR).*

---

## 6. Persistência SQLite, Diretórios Efêmeros e Mecanismo de Vault

### 6.1 Configuração SQLite + WAL + Shutdown (`SIGTERM`)
1. Ao iniciar o bean `DataSource` / `SqlitePragmaInitializer`, executa obrigatoriamente:
   ```sql
   PRAGMA foreign_keys = ON;
   PRAGMA journal_mode = WAL;
   PRAGMA synchronous = NORMAL;
   PRAGMA busy_timeout = 5000;
   ```
2. **Localização do arquivo `.db`:**
   - Localmente (Docker Compose): volume persistente montado em `/data`, arquivo em `/data/cuiudo.db` (acompanhado de `cuiudo.db-wal` e `cuiudo.db-shm` no mesmo diretório).
   - Em produção (Cloud Run `max-instances=1`): arquivo local em `/data/cuiudo.db` replicado continuamente para o GCS pelo **Litestream** (sem GCS FUSE, conforme alinhado).
3. **Checkpoint no `SIGTERM`:**
   - Bean `@PreDestroy` (`SqliteShutdownHook`) executa `PRAGMA wal_checkpoint(TRUNCATE);` de forma síncrona durante o graceful shutdown do Spring Boot (`server.shutdown=graceful`, `spring.lifecycle.timeout-per-shutdown-phase=20s`), antes de o processo Litestream finalizar sua última sincronização.

### 6.2 Diretório Temporário Efêmero
- Toda operação que manipule arquivos transitórios (como geração de snapshot antes de enviar ao Vault) grava exclusivamente em `${APP_TEMP_DIR}` (`/app/tmp` dentro do próprio container efêmero) e remove os arquivos no bloco `finally`.

### 6.3 Mecanismo de Vault para Integridade de Dados (`Sprint 10`)
Implementado na classe `VaultSnapshotService`:
1. **Geração Consistente a Quente:** Executa no SQLite principal o comando nativo atômico:
   ```sql
   VACUUM INTO '/app/tmp/cuiudo-vault-20261210T030000Z.db';
   ```
   *(O `VACUUM INTO` cria uma cópia autocontida e consolidada sem bloquear leituras e sem depender de copiar `-wal`/`-shm` separadamente).*
2. **Validação de Integridade Local:** Abre uma conexão SQLite isolada (`read-only`) sobre o arquivo temporário gerado e executa:
   ```sql
   PRAGMA integrity_check;
   ```
   - Exige retorno único igual a `"ok"`. Caso contrário, registra `ERROR` crítico, aborta o envio e mantém a integridade do Vault livre de arquivo corrompido.
3. **Cálculo de Checksum SHA-256:** Calcula o digest `SHA-256` em hexadecimal minúsculo (64 caracteres) dos bytes do arquivo `.db` validado.
4. **Envio Imutável ao GCS Vault:**
   - Faz upload para `gs://${VAULT_GCS_BUCKET}/snapshots/YYYY/MM/cuiudo-vault-<timestamp>.db` (com metadata customizada `sha256=<hash>`) e envia o manifesto complementar `cuiudo-vault-<timestamp>.db.sha256`.
   - A conta de serviço associada ao serviço Cloud Run possui no bucket de Vault exclusivamente permissão de **criação (`roles/storage.objectCreator`)**, **sem permissão de exclusão ou sobrescrita** (reforçada por **versionamento** e **Retention Policy** no bucket).
5. **Limpeza:** Remove os arquivos de `${APP_TEMP_DIR}` imediatamente em bloco `finally`.
6. **Gatilhos:** Agendado periodicamente após o fechamento diário (e/ou a cada 6h via Cloud Scheduler `POST /api/v1/internal/jobs/vault-snapshot`) e acionável manualmente se necessário.

---

## 7. API Design Completo (Contratos REST / BFF)

> **Base Path:** `/api/v1`  
> **Documentação Swagger/OpenAPI:** `/swagger-ui.html` e `/v3/api-docs` (100% documentada com `@Operation`, `@ApiResponse` e `@Schema` em PT-BR).  
> **Padrão de Idempotência & Atomicidade:**
> - Operações mutáveis críticas (`start`, `stop`, `daily-closing`, `reactivate`, `remove-hours`) executam dentro de `@Transactional` com lock de banco (`BEGIN IMMEDIATE` / `busy_timeout`) ou lock explícito de domínio.
> - Endpoints como `stop`, `ack-timeout` e `daily-closing` tratam chamadas repetidas de forma segura/idempotente sem duplicar créditos de horas ou descontos.

### 7.1 Autenticação (`/api/v1/auth`)

| Método e Rota | Acesso | Objetivo | Request Body | Response (`200` / `201`) | Erros Previstos |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`POST /api/v1/auth/login`** | Público | Autentica usuário e emite JWT (Bearer ou Cookie `HttpOnly`). | `{ "username": "string", "password": "string" }` | `200`: `{ "token": "string\|null", "usuario": { "id", "username", "nomeExibicao", "perfil", "status", "saldoMinutos", "bloqueios", "isentoDesafio" } }` *(campo `token` omitido/null em modo `COOKIE_HTTPONLY`)* | `400`, `401` (credenciais inválidas ou usuário removido) |
| **`POST /api/v1/auth/register`** | Público | Cadastra novo `STUDENT` ativo com `1` bloqueio inicial. | `{ "username": "string", "nomeExibicao": "string", "password": "string" }` | `201`: `{ "id": 12, "username": "...", "nomeExibicao": "...", "mensagem": "Cadastro realizado com sucesso." }` | `400` (validação), `409` (`username` já em uso) |
| **`POST /api/v1/auth/logout`** | Autenticado | Encerra sessão no cliente e limpa cookie `HttpOnly` (`Max-Age=0`). | — | `200`: `{ "mensagem": "Sessão encerrada com sucesso." }` | `401` |
| **`GET /api/v1/auth/me`** | Autenticado | Retorna dados atualizados do usuário autenticado. | — | `200`: `{ "id", "username", "nomeExibicao", "perfil", "status", "saldoMinutos", "bloqueios", "isentoDesafio", "dataEliminacao" }` | `401` |

### 7.2 Dashboard Facade e Conteúdos (`/api/v1/dashboard`, `/api/v1/contents`)

| Método e Rota | Acesso | Objetivo | Parâmetros / Body | Response (`200`) | Erros Previstos |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`GET /api/v1/dashboard`** | Autenticado | **Facade BFF:** Retorna em uma chamada atômica todo o estado necessário para a Home (executa catch-up de timeout 2h e fechamentos pendentes antes da leitura). | Query opcionais: `ano` (int, padrão atual SP) e `mes` (int `1..12`, padrão atual SP) | Veja contrato detalhado abaixo | `400` (ano/mês inválido), `401` |
| **`GET /api/v1/contents`** | Autenticado | Lista conteúdos ativos (`is_active = 1`) para escolha no modal `"Iniciar estudo"`. | — | `200`: `[ { "id": 1, "nome": "AOC" }, { "id": 2, "nome": "ASDL" } ]` | `401` |

#### Payload detalhado de `GET /api/v1/dashboard`:
```json
{
  "usuario": {
    "id": 2,
    "username": "guilherme",
    "nomeExibicao": "Guilherme Ottz",
    "perfil": "STUDENT",
    "status": "ATIVO",
    "isentoDesafio": false,
    "saldoMinutos": 240,
    "saldoFormatado": "4h 00min",
    "bloqueios": 2,
    "dataEliminacao": null
  },
  "sessaoAtiva": {
    "id": 45,
    "conteudoId": 3,
    "conteudoNome": "ALC",
    "iniciadaEm": "2026-12-10T18:00:00Z",
    "limiteEm": "2026-12-10T20:00:00Z",
    "minutosDecorridos": 118,
    "tempoFormatado": "01:58"
  },
  "alertaTimeoutPendente": null,
  "calendario": {
    "ano": 2026,
    "mes": 12,
    "dias": [
      {
        "data": "2026-12-09",
        "status": "VERDE",
        "minutosEstudados": 135,
        "bloqueioGasto": false
      },
      {
        "data": "2026-12-10",
        "status": "EM_ABERTO",
        "minutosEstudados": 118,
        "bloqueioGasto": false
      }
    ]
  },
  "topConteudos": [
    { "posicao": 1, "conteudoId": 1, "conteudoNome": "AOC", "minutosTotais": 1320, "tempoFormatado": "22h 00min" },
    { "posicao": 2, "conteudoId": 2, "conteudoNome": "ASDL", "minutosTotais": 900, "tempoFormatado": "15h 00min" },
    { "posicao": 3, "conteudoId": 3, "conteudoNome": "ALC", "minutosTotais": 540, "tempoFormatado": "9h 00min" }
  ],
  "alunosOnline": [
    {
      "sessaoId": 45,
      "usuarioId": 2,
      "nomeExibicao": "Guilherme Ottz",
      "conteudoNome": "ALC",
      "iniciadaEm": "2026-12-10T18:00:00Z",
      "minutosDecorridos": 118,
      "tempoFormatado": "01:58"
    }
  ]
}
```
*(Quando uma sessão acabou de expirar automaticamente pelo limite de 2 horas e `timeout_notified = 0`, `sessaoAtiva` vem `null` e `alertaTimeoutPendente` retorna `{ "sessaoId": 45, "conteudoNome": "ALC", "minutosCreditados": 120, "mensagem": "Sua sessão atingiu o limite de 2 horas e foi finalizada automaticamente. Inicie uma nova sessão para continuar estudando." }`).*

### 7.3 Sessões de Estudo (`/api/v1/studies`)

| Método e Rota | Acesso | Objetivo | Request Body | Response (`200` / `201`) | Erros Previstos |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`POST /api/v1/studies/start`** | `ATIVO` | Inicia sessão única de estudo para o conteúdo escolhido. | `{ "contentId": 1 }` | `201`: `{ "sessaoId": 46, "conteudoId": 1, "conteudoNome": "AOC", "iniciadaEm": "...", "limiteEm": "..." }` | `400`, `403` (`ELIMINADO`), `404` (conteúdo inexistente/inativo), `409` (já existe sessão ativa) |
| **`POST /api/v1/studies/stop`** | Autenticado | Finaliza manualmente a sessão ativa, divide na virada do dia e credita horas/minutos. | `{}` (ou vazio) | `200`: `{ "sessaoId": 46, "status": "FINALIZADA_MANUAL", "minutosCreditados": 45, "saldoAtualMinutos": 285, "mensagem": "Estudo finalizado! 0h 45min adicionados ao seu banco." }` | `404` / `409` (nenhuma sessão ativa para finalizar — se acabou de sofrer timeout 2h, retorna resumo informativo indicando `FINALIZADA_TIMEOUT_2H`) |
| **`POST /api/v1/studies/{sessionId}/ack-timeout`** | Autenticado | Confirma que o usuário foi notificado do desligamento de 2h (`timeout_notified = 1`). | — | `200`: `{ "mensagem": "Notificação confirmada." }` | `403`, `404` |

### 7.4 Administração — Exclusivo `MASTER` (`/api/v1/admin`)

| Método e Rota | Acesso | Objetivo | Request Body / Query | Response (`200` / `201`) | Erros Previstos |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`GET /api/v1/admin/users`** | `MASTER` | Lista usuários com status, saldo e bloqueios. | Query: `status`, `busca` | `200`: lista paginada/ordenada de usuários | `401`, `403` |
| **`POST /api/v1/admin/users`** | `MASTER` | Cria novo `STUDENT` pelo painel administrativo. | `{ "username", "nomeExibicao", "password" }` | `201`: usuário criado | `400`, `403`, `409` |
| **`DELETE /api/v1/admin/users/{userId}`** | `MASTER` | Remove usuário (soft delete) e encerra eventual sessão ativa. | — | `200`: `{ "mensagem": "Usuário removido com sucesso." }` | `400` (tentar remover a si mesmo), `403`, `404` |
| **`POST /api/v1/admin/users/{userId}/reactivate`** | `MASTER` | Reativa usuário `ELIMINADO`, zera saldo negativo e opcionalmente concede bloqueios. | `{ "bloqueiosExtras": 0, "motivo": "string" }` | `200`: `{ "mensagem": "Usuário reativado com sucesso.", "usuario": { ... } }` | `400`, `403`, `404`, `409` (não está eliminado) |
| **`POST /api/v1/admin/users/{userId}/blocks`** | `MASTER` | Distribui cartas de bloqueio para um usuário. | `{ "quantidade": 1, "motivo": "string" }` | `200`: `{ "mensagem": "Bloqueios concedidos com sucesso.", "bloqueiosAtuais": 3 }` | `400` (`quantidade < 1`), `403`, `404` |
| **`GET /api/v1/admin/contents`** | `MASTER` | Lista todos os conteúdos (ativos e removidos). | — | `200`: lista completa de conteúdos | `403` |
| **`POST /api/v1/admin/contents`** | `MASTER` | Adiciona novo conteúdo de estudo. | `{ "nome": "Engenharia de Software" }` | `201`: `{ "id": 10, "nome": "...", "ativo": true }` | `400`, `403`, `409` (nome duplicado) |
| **`DELETE /api/v1/admin/contents/{contentId}`** | `MASTER` | Desativa (soft delete) conteúdo de estudo. | — | `200`: `{ "mensagem": "Conteúdo removido com sucesso." }` | `403`, `404` |
| **`GET /api/v1/admin/sessions`** | `MASTER` | Lista sessões ativas e passadas para ajuste/remoção de horas esquecidas. | Query: `userId`, `page`, `size` | `200`: lista com `sessaoId`, `usuarioNome`, `conteudoNome`, `iniciadaEm`, `status`, `minutosCreditados`, `minutosRemovidos`, `minutosRemoviveis` | `403` |
| **`POST /api/v1/admin/sessions/{sessionId}/force-stop`** | `MASTER` | Encerra sessão `EM_ANDAMENTO` esquecida mantendo `minutosMantidos`. | `{ "minutosMantidos": 30, "motivo": "Esqueceu sessão aberta" }` | `200`: resumo da sessão encerrada e ajuste aplicado | `400`, `403`, `404`, `409` (não está ativa) |
| **`POST /api/v1/admin/sessions/{sessionId}/remove-hours`** | `MASTER` | Remove minutos creditados de uma sessão já finalizada. | `{ "minutosRemover": 60, "motivo": "Esqueceu de finalizar" }` | `200`: `{ "mensagem": "Horas removidas com sucesso.", "saldoAtualUsuarioMinutos": 120 }` | `400` (`minutosRemover > minutosRemoviveis`), `403`, `404` |
| **`GET /api/v1/admin/audit-logs`** | `MASTER` | Consulta trilha de auditoria administrativa. | Query: `page`, `size` | `200`: lista paginada de `admin_adjustments` | `403` |

### 7.5 Saúde e Jobs Internos (`/api/v1/health`, `/api/v1/internal`)

| Método e Rota | Acesso | Objetivo | Response (`200`) | Erros Previstos |
| :--- | :--- | :--- | :--- | :--- |
| **`GET /api/v1/health`** | Público | Verifica saúde do serviço e conexão com SQLite (`SELECT 1`). | `200`: `{ "status": "DISPONIVEL", "bancoDados": "OK", "timestamp": "..." }` | `503` |
| **`POST /api/v1/internal/jobs/daily-closing`** | Token Interno (`X-Internal-Job-Token`) | Executa catch-up de fechamento diário e concessão de bloqueios (chamado pelo Cloud Scheduler). | `200`: `{ "diasFechados": ["2026-12-09"], "mensagem": "Fechamento concluído." }` | `401` / `403` |
| **`POST /api/v1/internal/jobs/vault-snapshot`** | Token Interno ou `MASTER` | Executa `VACUUM INTO`, `PRAGMA integrity_check`, `SHA-256` e envia ao GCS Vault. | `200`: `{ "arquivo": "snapshots/...db", "sha256": "...", "integridade": "ok" }` | `401`, `403`, `500` |

---

## 8. Riscos, Conflitos e Pontos de Atenção Documentados

1. **Transição Sprints 4–9 (`Bearer`) $\rightarrow$ Sprint 10 (`Cookie HttpOnly`):**
   - Para evitar retrabalho massivo entre a Sprint 4 e a Sprint 10, o backend implementará o `JwtAuthenticationFilter` suportando a propriedade `AUTH_TRANSPORT_MODE` (`BEARER` inicialmente, `COOKIE_HTTPONLY` na Sprint 10), e o cliente HTTP do frontend encapsulará o envio de credenciais em um único módulo (`src/lib/api-client.ts`).
2. **Cookies `HttpOnly` em origens distintas no Cloud Run:**
   - Como Frontend e Backend são dois serviços Cloud Run separados (origens diferentes `*.run.app`), na Sprint 10 recomenda-se rotear as requisições client-side do Next.js através de um proxy BFF interno no próprio Next.js (`/api/bff/[...path]`) ou utilizar `SameSite=None; Secure` com CORS estrito. O proxy `/api/bff/*` no Next.js garante comportamento **same-origin** confiável em qualquer navegador (inclusive Safari/iOS).
3. **Evolução de Schema SQLite com Flyway:**
   - O SQLite tem limitações no `ALTER TABLE` (ex.: não remove/altera facilmente `CHECK` constraints em colunas existentes). As migrações Flyway devem ser planejadas cuidadosamente desde a `V1__init.sql` (e, quando necessário alterar constraints no futuro, usar o padrão oficial do SQLite: criar tabela temporária, copiar dados, dropar antiga e renomear).
4. **Incompatibilidade de nomenclatura do documento original:**
   - O documento original em `./especification/archicterure.md` permanece intocado como referência histórica, enquanto esta especificação detalhada foi padronizada como `architecture-details.md` conforme solicitação explícita.
5. **Escopo de Entregáveis por Sprint (`planning.md`):**
   - Conforme `project.md` regra 6, na **Sprint 2 (Mock Webservice)** os endpoints listados na Seção 7 são entregues primeiramente com **respostas mockadas e documentação Swagger completa**, sem a lógica real de SQLite/segurança que entra gradualmente a partir da Sprint 4.
