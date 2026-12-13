# Sprint 1 — Setup Inicial (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.1` (baseline `0.1.0` $\rightarrow$ tag `v0.1.1`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 9 e 10)  
> - `especification/architecture-details.md` (Seções 2, 4.1, 5 e 7.5)  
> - `especification/layout-details.md` (Seção 1 — paleta, tipografia e logo)  
> - `especification/infra-devops-details.md` (Seções 2, 3, 4, 5 e 7)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Estruturar o repositório monorepo, instalar e configurar os frameworks do backend (`Java 21 + Spring Boot 3.4+`) e do frontend (`Next.js 15+ + Tailwind CSS + Shadcn/UI`), configurar Dockerfiles multi-stage, `docker-compose.yml` local e criar os scripts de CI/CD (`cloudbuild.yaml` e auxiliares), garantindo que ambos os containers construam e subam localmente de forma saudável.
* **Entregável:** Codebase inicial, repositório configurado e ambiente local 100% operacional via `docker compose up --build`.
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** criar endpoints mockados de negócio (`auth`, `dashboard`, `studies`, `admin`) — pertencem à **Sprint 2**.
  * **NÃO** criar telas protótipo (`/login`, `/cadastro`, `/`, `/admin/*`) — pertencem à **Sprint 3**.
  * **NÃO** criar migrations Flyway de domínio, tabelas SQLite de negócio ou regras de autenticação JWT/BCrypt — pertencem à **Sprint 4+**.
  * **NÃO** executar `gcp-bootstrap.sh` nem disparar deploy real no Cloud Run — pertence à **Sprint 10**.

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Repositório, Versionamento e Variáveis de Ambiente

- [x] **T1.1 — Criar `.gitignore` na raiz do repositório:**
  - Incluir todas as regras especificadas em `infra-devops-details.md` Seção 3.4:
    - Segredos/env: `.env`, `.env.*`, `!.env.example`, `*.pem`, `*.key`, `*-key.json`, `service-account*.json`.
    - Dados/logs locais: `*.db`, `*.db-wal`, `*.db-shm`, `data/`, `logs/`, `*.log`, `tmp/`.
    - Backend: `codebase/backend/target/`, `*.jar`, `*.class`.
    - Frontend: `codebase/frontend/node_modules/`, `codebase/frontend/.next/`, `codebase/frontend/out/`, `codebase/frontend/.swc/`.
    - SO/IDE: `.DS_Store`, `Thumbs.db`, `.idea/`, `.vscode/*`, `!.vscode/extensions.json`.

- [x] **T1.2 — Criar estrutura de diretórios do monorepo:**
  - Criar `./codebase/backend`, `./codebase/frontend`, `./infra`, `./infra/scripts`.

- [x] **T1.3 — Criar arquivos `.env.example` (versionados) e `.env` locais (ignorados pelo Git):**
  - Criar `codebase/backend/.env.example` contendo exatamente todas as variáveis listadas na tabela da Seção 3.2 de `infra-devops-details.md` com valores de exemplo seguros para desenvolvimento (`SPRING_PROFILES_ACTIVE=dev`, `SERVER_PORT=8080`, `TZ=America/Sao_Paulo`, `SQLITE_DB_PATH=/data/cuiudo.db`, `APP_LOGS_DIR=/app/logs`, `APP_TEMP_DIR=/app/tmp`, `LITESTREAM_ENABLED=false`, `VAULT_ENABLED=false`, etc.).
  - Criar `codebase/frontend/.env.example` contendo exatamente todas as variáveis da Seção 3.3 de `infra-devops-details.md` (`NODE_ENV=development`, `PORT=3000`, `HOSTNAME=0.0.0.0`, `NEXT_PUBLIC_APP_NAME=Desafio Cuiudo`, `NEXT_PUBLIC_API_BASE_URL=http://localhost:8080/api/v1`, `BACKEND_INTERNAL_URL=http://backend:8080`, `NEXT_PUBLIC_AUTH_MODE=BEARER`).
  - Copiar ambos para `.env` locais para execução com Docker Compose e validar via `git status` que nenhum `.env` aparece como untracked.

---

### Bloco B — Scaffold do Backend (`./codebase/backend`)

- [ ] **T1.4 — Inicializar projeto Maven + Spring Boot (`pom.xml` e `mvnw`):**
  - `groupId`: `br.com.cuiudo`, `artifactId`: `desafio-cuiudo-backend`, `version`: `0.1.0` (será atualizada para `0.1.1` no fechamento da Sprint 1).
  - `java.version`: `21`, Spring Boot Parent `>= 3.4.0`.
  - Incluir o Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/`).
  - Declarar dependências mínimas da arquitetura (`architecture-details.md` Seção 2.3):
    - `spring-boot-starter-web`
    - `spring-boot-starter-validation`
    - `spring-boot-starter-jdbc`
    - `org.xerial:sqlite-jdbc` (`>= 3.47.1.0`)
    - `org.springdoc:springdoc-openapi-starter-webmvc-ui` (`>= 2.7.0`)
    - `spring-boot-starter-test` (escopo `test`)
    - *(Obs.: Não ativar `spring-boot-starter-security` nem `flyway-core` com bloqueio de rotas nesta sprint — ou, se já incluídos no `pom.xml`, manter Flyway desabilitado até Sprint 4 e Security liberado apenas para permitir `/api/v1/health` e `/swagger-ui.html`. Recomendação limpa: adicionar Security e Flyway na Sprint 4, mantendo o `pom.xml` enxuto na Sprint 1).*

- [x] **T1.5 — Criar estrutura base de pacotes e classe principal:**
  - Criar os pacotes sob `src/main/java/br/com/cuiudo/desafio/`: `config`, `controller`, `dto`, `exception`, `repository`, `security`, `service`, `scheduler`.
  - Criar `DesafioCuiudoApplication.java` definindo `TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"))` no bootstrap (`@PostConstruct` ou início do `main`).

- [x] **T1.6 — Configurar `application.yml` e `logback-spring.xml`:**
  - `src/main/resources/application.yml`:
    - `spring.application.name: desafio-cuiudo-backend`
    - `server.port: ${SERVER_PORT:8080}`
    - `server.shutdown: graceful`
    - `spring.lifecycle.timeout-per-shutdown-phase: 6s`
    - `spring.jackson.time-zone: America/Sao_Paulo`
    - `spring.datasource.url: jdbc:sqlite:${SQLITE_DB_PATH:/data/cuiudo.db}`
    - `spring.datasource.driver-class-name: org.sqlite.JDBC`
    - `springdoc.swagger-ui.path: /swagger-ui.html`
  - `src/main/resources/logback-spring.xml`:
    - Configurar dois appenders conforme `architecture-details.md` Seção 5:
      1. `CONSOLE` (stdout)
      2. `FILE` (`FileAppender` / `RollingFileAppender` com `<append>true</append>` gravando em `${APP_LOGS_DIR:-/app/logs}/cuiudo-backend.log`).
    - Padrão exato: `%d{yyyy-MM-dd HH:mm:ss.SSS,America/Sao_Paulo} %-5level [%X{correlationId:-sistema}] %logger{36} - %msg%n`.

- [x] **T1.7 — Criar `HealthController`, `CorrelationIdFilter` e `OpenApiConfig` mínimos:**
  - `OpenApiConfig`: configurar título `"API Desafio Cuiudo"`, versão `"0.1.0"` e descrição em PT-BR.
  - `CorrelationIdFilter`: gerar/propagar header `X-Correlation-Id` no MDC do SLF4J.
  - `HealthController`: expor `GET /api/v1/health` executando `SELECT 1` via `JdbcTemplate` (garantindo que o driver SQLite e o diretório `/data` funcionam) e retornando HTTP `200`:
    ```json
    {
      "status": "DISPONIVEL",
      "bancoDados": "OK",
      "timestamp": "2026-12-10T18:00:00Z"
    }
    ```
  - Registrar log `INFO` na inicialização da aplicação e em caso de erro de conexão registrar `ERROR` e retornar `503`.

- [x] **T1.8 — Criar teste automatizado básico de contexto e healthcheck:**
  - Criar `HealthControllerTest` garantindo que `GET /api/v1/health` retorna `200` com `status = "DISPONIVEL"` usando banco SQLite temporário de teste.

---

### Bloco C — Scaffold do Frontend (`./codebase/frontend`)

- [ ] **T1.9 — Inicializar projeto Next.js 15+ com TypeScript e Tailwind CSS:**
  - `package.json` com `"name": "desafio-cuiudo-frontend"`, `"version": "0.1.0"`.
  - Versões mínimas conforme `architecture-details.md` Seção 2.2: `next >= 15.1.0`, `react >= 19.0.0`, `typescript >= 5.6.0`, `tailwindcss >= 3.4.14`.
  - Instalar dependências base: `lucide-react`, `swr`, `react-hook-form`, `zod`, `@hookform/resolvers`, `clsx`, `tailwind-merge`, `class-variance-authority`.
  - Configurar `next.config.ts` com `output: "standalone"` (obrigatório para o Dockerfile multi-stage) e configuração de `images` compatível com `next/image`.

- [x] **T1.10 — Configurar Shadcn/UI, fontes e tokens do Design System GECOMP:**
  - Inicializar `components.json` (Shadcn/UI, estilo default/new-york, CSS variables ativadas).
  - Instalar componentes base iniciais do Shadcn (`button`, `card`, `badge`) para validar o setup.
  - Configurar `src/app/layout.tsx` com `lang="pt-BR"`, título `"Desafio Cuiudo"`, fontes `Inter` (`--font-sans`) e `JetBrains Mono` (`--font-mono`) via `next/font/google`.
  - Configurar `src/app/globals.css` com os tokens de cor Light Mode definidos em `layout-details.md` Seção 1.1 (primária `#B91C1C`, fundo `#F8FAFC`, texto `#0F172A`, etc.).
  - Copiar `especification/files/logo_quadrado.jpg` para `codebase/frontend/public/images/logo-gecomp.jpg`.

- [ ] **T1.11 — Criar estrutura de pastas e página placeholder de verificação de setup:**
  - Criar diretórios vazios/base em `src/`: `components/`, `hooks/`, `lib/`, `types/`.
  - Criar `src/app/page.tsx` minimalista exibindo o logotipo `logo-gecomp.jpg`, título `"Desafio Cuiudo — Ambiente Inicializado"` e um indicador simples de status (sem implementar a Home real da Sprint 3).
  - Garantir que `npm run lint` e `npm run build` executam com zero erros.

---

### Bloco D — Containers, Litestream e Orquestração Local

- [x] **T1.12 — Criar `infra/litestream.yml` e `infra/entrypoint-backend.sh`:**
  - `infra/litestream.yml`: replicação GCS apontando para `${SQLITE_DB_PATH}` e `${LITESTREAM_GCS_BUCKET}` conforme `infra-devops-details.md` Seção 4.3.
  - `infra/entrypoint-backend.sh`: implementar exatamente a lógica da Seção 4.2 de `infra-devops-details.md` (`LITESTREAM_ENABLED=false` executa `exec java ...`; `LITESTREAM_ENABLED=true` executa `litestream restore` + `exec litestream replicate -exec "java ..."`). Garantir permissão de execução (`chmod +x`).

- [x] **T1.13 — Criar Dockerfiles multi-stage dos dois assets:**
  - `codebase/backend/Dockerfile`: 3 estágios (`builder` Temurin 21, `litestream-fetcher` `litestream/litestream:0.3.13`, `runtime` Temurin 21 JRE), usuário não-root `cuiudo` (UID `1001`), timezone `America/Sao_Paulo`, `HEALTHCHECK` em `/api/v1/health`, `ENTRYPOINT ["/app/entrypoint-backend.sh"]`.
  - `codebase/frontend/Dockerfile`: 3 estágios (`deps`, `builder` com `ARG NEXT_PUBLIC_*`, `runner` `node:20-alpine` com `.next/standalone`), usuário não-root `nextjs` (UID `1001`), porta `3000`.

- [x] **T1.14 — Criar `docker-compose.yml` na raiz:**
  - Definir serviços `backend` (`8080:8080`) e `frontend` (`3000:3000`) com `depends_on: backend (condition: service_healthy)`, volumes nomeados `cuiudo_sqlite_data:/data` e `cuiudo_backend_logs:/app/logs`, rede `cuiudo-net` e `env_file` apontando para os respectivos `.env` (conforme `infra-devops-details.md` Seção 5).

---

### Bloco E — Scripts de CI/CD (Cloud Build e Auxiliares GCP)

- [x] **T1.15 — Criar `infra/scripts/env-to-cloudrun.sh`:**
  - Script POSIX/Bash (`chmod +x`) que converte um arquivo `.env` em YAML compatível com `--env-vars-file` do Cloud Run, ignorando comentários/linhas vazias e **bloqueando explicitamente** chaves sensíveis (`JWT_SECRET`, `ADMIN_DEFAULT_PASSWORD`, `INTERNAL_SCHEDULER_TOKEN`).

- [x] **T1.16 — Criar `infra/scripts/gcp-bootstrap.sh`:**
  - Script documentado e idempotente (`chmod +x`) contendo os comandos `gcloud` para habilitar APIs, criar Artifact Registry (`cuiudo-repo` em `southamerica-east1`), criar buckets `pptnc-stage-cuiudo-sqlite-repl` e `pptnc-stage-cuiudo-vault` (com `--versioning`, `--uniform-bucket-level-access`, `--public-access-prevention` e Retention Policy `30d`), criar Service Accounts e bindings IAM de menor privilégio, e instruções de criação dos 3 secrets no Secret Manager (conforme `infra-devops-details.md` Seção 6). **Não executar contra o GCP nesta sprint.**

- [x] **T1.17 — Criar `cloudbuild.yaml` na raiz:**
  - Implementar todas as 9 etapas descritas na Seção 7.2 de `infra-devops-details.md` (build/push backend, env-to-cloudrun, deploy backend com `max-instances=1` e `--set-secrets`, build/push frontend, deploy frontend, smoke-test), configurado para `pptnc-stage`, região `southamerica-east1` e SA `sa-cuiudo-cloudbuild`.


### Situação de execução das tasks com validação bloqueada

- **T1.4 — PENDENTE:** `pom.xml`, `mvnw`, `mvnw.cmd` e `.mvn/wrapper/maven-wrapper.properties` foram criados, mas o `mvnw` é um bootstrap script-only próprio (sem o `maven-wrapper.jar` oficial). A tentativa de baixar Maven 3.9.16 foi bloqueada por indisponibilidade de DNS/rede neste ambiente; completar/validar o wrapper antes da aprovação.
- **T1.9 — PENDENTE:** estrutura, `package.json` e configurações Next/Tailwind/TypeScript foram criadas. A instalação das dependências e a geração de `package-lock.json` não puderam ser concluídas sem acesso ao registry npm.
- **T1.11 — PENDENTE:** diretórios e placeholder `/` foram criados, mas `npm run lint` e `npm run build` não puderam ser validados porque as dependências não foram instaladas.
- **T1.8:** teste automatizado criado; execução real permanece pendente de Maven/rede.
- **Validação de containers:** Dockerfiles e Compose foram criados, mas o build e a inicialização permanecem pendentes da execução do Protocolo de Validação Humana.

**Estado geral:** implementação parcial, sem commit/tag e aguardando as validações bloqueadas e a aprovação humana. Os itens marcados `[x]` representam os artefatos/configurações implementados; não significam que a validação de runtime tenha sido aprovada.

---

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 2)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Verificação de Segurança e Repositório:**
   - Executar `git status` e confirmar que **nenhum arquivo `.env` real**, `.db` ou `.log` está rastreado pelo Git.
   - Conferir a presença de `codebase/backend/.env.example`, `codebase/frontend/.env.example`, `docker-compose.yml`, `cloudbuild.yaml`, `infra/litestream.yml`, `infra/entrypoint-backend.sh`, `infra/scripts/env-to-cloudrun.sh` e `infra/scripts/gcp-bootstrap.sh`.
2. **Validação de Testes e Build Local:**
   - Executar `docker compose up --build -d` na raiz do repositório e aguardar ambos os serviços ficarem `Up` / `healthy` (`docker compose ps`).
3. **Validação do Backend (`:8080`):**
   - Acessar `http://localhost:8080/api/v1/health` (navegador ou `curl`) e validar resposta HTTP `200` com `"status": "DISPONIVEL"` e `"bancoDados": "OK"`.
   - Acessar `http://localhost:8080/swagger-ui.html` e confirmar que a interface Swagger UI carrega com o título `"API Desafio Cuiudo"`.
   - Verificar gravação de logs em arquivo executando:  
     `docker compose exec backend cat /app/logs/cuiudo-backend.log`  
     e confirmar que existem linhas `INFO` com timestamp no fuso `America/Sao_Paulo`.
   - Verificar que o banco SQLite foi criado no volume persistente:  
     `docker compose exec backend ls -la /data`.
4. **Validação do Frontend (`:3000`):**
   - Acessar `http://localhost:3000` no navegador e confirmar que a página inicial de setup carrega sem erros no console do navegador, exibindo o logotipo `logo-gecomp.jpg` nítido e o título `"Desafio Cuiudo"`.
5. **Validação de Graceful Shutdown:**
   - Executar `docker compose down` e confirmar nos logs do backend que o Spring Boot encerrou de forma limpa (sem erro abrupto).
6. **Validação dos Scripts CI/CD:**
   - Testar localmente o filtro de segredos do `env-to-cloudrun.sh`:  
     `./infra/scripts/env-to-cloudrun.sh codebase/backend/.env.example /tmp/test-env.yaml && cat /tmp/test-env.yaml`  
     e confirmar que `JWT_SECRET`, `ADMIN_DEFAULT_PASSWORD` e `INTERNAL_SCHEDULER_TOKEN` **não** aparecem no arquivo gerado (remover `/tmp/test-env.yaml` após o teste).

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.1`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint1_logs.md`.
3. Executar commit, criação da tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-1): setup inicial backend, frontend, docker e CI/CD (v0.1.1)"
   git tag -a v0.1.1 -m "Sprint 1 concluída e validada - Setup Inicial"
   git push origin main --follow-tags
   ```