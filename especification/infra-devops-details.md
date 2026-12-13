# Especificação Detalhada de Infraestrutura e DevOps — Projeto Desafio Cuiudo

> **Documento fonte:** [`infra-devops.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/infra-devops.md)  
> **Documentos relacionados:** [`project.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/project.md), [`architecture-details.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/architecture-details.md), [`business-rules-details.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/business-rules-details.md), [`implementation_plan.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/specs/implementation_plan.md)  
> **Escopo:** Definição detalhada de versionamento, gestão de variáveis de ambiente, Dockerfiles, Docker Compose local, provisionamento GCP (`pptnc-stage`), persistência SQLite com Litestream + GCS, Vault de integridade imutável, Secret Manager, Contas de Serviço (IAM), Cloud Run, Cloud Scheduler e pipeline de CI/CD via Cloud Build (`cloudbuild.yaml`).

---

## 1. Visão Geral da Infraestrutura e Alinhamentos Consolidados

1. **Identidade e Topologia:**
   - Aplicação web **Desafio Cuiudo** (removidas todas as referências legadas a `"PPTNC Poke Deck"`).
   - Composta por **2 containers independentes** mantidos no mesmo monorepo Git:
     - **`cuiudo-frontend` (`./codebase/frontend`):** Next.js 15+ (`output: "standalone"`), porta `3000`.
     - **`cuiudo-backend` (`./codebase/backend`):** Java 21 + Spring Boot 3.4+ + SQLite (modo WAL) + binário **Litestream** (em produção), porta `8080`.
2. **Alinhamento de Região e Projeto GCP:**
   - **Projeto GCP:** `pptnc-stage`
   - **Região oficial:** **`southamerica-east1`** (São Paulo) — sobrescreve a referência inicial `us-east1` de `infra-devops.md` conforme decisão consolidada no `implementation_plan.md`, garantindo menor latência para usuários no Brasil e alinhamento com o fuso `America/Sao_Paulo`.
3. **Execução Local vs. Produção:**
   - **Local (Sprints 1 a 9):** Orquestração via `docker-compose.yml` com volumes Docker persistentes para o arquivo SQLite (`/data`) e logs em append (`/app/logs`), sem dependência de Cloud Run. Chamadas opcionais às APIs do GCP no ambiente de desenvolvimento utilizam exclusivamente **ADC (Application Default Credentials)** previamente configurado na máquina.
   - **Produção (Sprint 10):** Implantação no **Google Cloud Run** sem autenticação IAM na borda (`--allow-unauthenticated`), delegando toda autenticação ao webservice via JWT / Cookies `HttpOnly`. O serviço backend opera obrigatoriamente com **`max-instances=1`** e replicação contínua do SQLite via **Litestream + GCS** (sem GCS FUSE).

```mermaid
flowchart TB
    subgraph DEV["Ambiente Local (Docker Compose)"]
        DEV_FE["cuiudo-frontend (:3000)"] -->|HTTP| DEV_BE["cuiudo-backend (:8080)"]
        DEV_BE --> DEV_VOL_DB[("Volume Docker /data")]
        DEV_BE --> DEV_VOL_LOG[("Volume Docker /app/logs")]
        DEV_BE -.->|ADC Local| GCP_API["APIs GCP (Opcional Dev)"]
    end

    subgraph PROD["Produção — GCP (Projeto: pptnc-stage | Região: southamerica-east1)"]
        AR["Artifact Registry\n(cuiudo-repo)"]
        CB["Cloud Build\n(cloudbuild.yaml)"] -->|Build & Push| AR
        CB -->|Deploy| CR_FE
        CB -->|Deploy| CR_BE

        USER["Usuários (HTTPS)"] --> CR_FE["Cloud Run: cuiudo-frontend\n(min:0, max:3)"]
        CR_FE -->|/api/bff/* Proxy Same-Origin| CR_BE["Cloud Run: cuiudo-backend\n(min:0/1, max:1 — Obrigatório)"]

        CR_BE <-->|Litestream WAL Sync| GCS_REPL[("GCS Bucket: Replicação WAL\npptnc-stage-cuiudo-sqlite-repl")]
        CR_BE -->|VACUUM INTO + SHA-256\nSomente Criação| GCS_VAULT[("GCS Bucket: Vault Imutável\npptnc-stage-cuiudo-vault\nVersioning + Retention Policy")]
        SM["GCP Secret Manager\n(JWT_SECRET, TOKENS, SENHA MASTER)"] -.->|Env / Volume Mount| CR_BE
        CS["Cloud Scheduler"] -->|POST /api/v1/internal/jobs/*| CR_BE
    end
```

---

## 2. Repositório Git e Versionamento Semântico

### 2.1 Estrutura do Repositório
- **URL:** `https://github.com/DamascenoHD/Desafio_Verao.git`
- **Modelo:** Monorepo contendo especificações, planejamento, infraestrutura e os dois assets de código:

```text
./
├── project.md
├── .gitignore
├── docker-compose.yml              # Orquestração local dos 2 containers
├── cloudbuild.yaml                 # Pipeline principal GCP Cloud Build
├── infra/
│   ├── litestream.yml              # Configuração de replicação SQLite -> GCS
│   ├── entrypoint-backend.sh       # Script de boot + restore Litestream + SIGTERM
│   └── scripts/
│       ├── gcp-bootstrap.sh        # Provisionamento inicial de buckets, IAM, AR e secrets
│       └── env-to-cloudrun.sh      # Conversão segura de .env não-sensível para flags do deploy
├── especification/
├── planning/
└── codebase/
    ├── frontend/
    │   ├── Dockerfile
    │   └── .env.example
    └── backend/
        ├── Dockerfile
        └── .env.example
```

### 2.2 Política de Versionamento (`{release}.{version}.{build}`)
1. **Formato:** `{release}.{version}.{build}` (ex.: `0.1.0`).
   - `release`: `0` durante o ciclo inicial de construção até entrega de produção consolidada (`1`).
   - `version`: `1` para o escopo base do Desafio Cuiudo.
   - `build`: inicia em `0` (`0.1.0`) e é **incrementado em `+1` a cada sprint concluída e validada**.
2. **Tabela de Evolução Prevista por Sprint:**
   - Baseline inicial (setup): `0.1.0`
   - Sprint 1 concluída: `0.1.1`
   - Sprint 2 concluída: `0.1.2`
   - ...
   - Sprint 10 concluída (Go-live produção): `0.1.10` (ou promoção manual aprovada para `1.0.0`).
3. **Sincronização da Versão nos Artefatos:**
   - **Tag Git anotada** ao final de cada sprint: `git tag -a v0.1.{n} -m "Sprint {n} concluída"`.
   - **`codebase/backend/pom.xml`:** `<version>0.1.{n}</version>`.
   - **`codebase/frontend/package.json`:** `"version": "0.1.{n}"`.
   - **Imagens Docker no Artifact Registry:** tagueadas simultaneamente com a versão semântica (`0.1.{n}`), o SHA curto do commit (`$SHORT_SHA`) e `latest`.

---

## 3. Gestão de Variáveis de Ambiente, `.env.example` e `.gitignore`

### 3.1 Regras de Segurança para `.env`
1. **Nunca commitar arquivos `.env` reais** no repositório Git. Apenas arquivos `.env.example` com placeholders seguros são versionados.
2. **Separação estrita entre Configuração e Segredo:**
   - **Configurações não-sensíveis** (ex.: `SPRING_PROFILES_ACTIVE`, `TZ`, `CORS_ALLOWED_ORIGINS`, `AUTH_TRANSPORT_MODE`, `VAULT_GCS_BUCKET`): podem ser lidas do arquivo `.env.prod` (ou substituídas no Cloud Build) e aplicadas via `--set-env-vars` no Cloud Run.
   - **Segredos** (`JWT_SECRET`, `ADMIN_DEFAULT_PASSWORD`, `INTERNAL_SCHEDULER_TOKEN`): em produção **nunca** trafegam em texto plano no `cloudbuild.yaml` ou `--set-env-vars`; são injetados diretamente do **GCP Secret Manager** via `--set-secrets`.

### 3.2 Especificação de `./codebase/backend/.env.example`

| Variável | Valor Exemplo (Local) | Produção (Cloud Run) | Origem em Produção |
| :--- | :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | `dev` | `prod` | Env var |
| `SERVER_PORT` | `8080` | `8080` | Env var (padrão Cloud Run) |
| `TZ` | `America/Sao_Paulo` | `America/Sao_Paulo` | Env var |
| `SQLITE_DB_PATH` | `/data/cuiudo.db` | `/data/cuiudo.db` | Env var |
| `APP_LOGS_DIR` | `/app/logs` | `/app/logs` | Env var |
| `APP_TEMP_DIR` | `/app/tmp` | `/app/tmp` | Env var |
| `ADMIN_DEFAULT_USERNAME` | `admin` | `admin` | Env var |
| `ADMIN_DEFAULT_PASSWORD` | `troque-esta-senha-local` | *(Secret)* | Secret Manager (`cuiudo-admin-password`) |
| `JWT_SECRET` | `chave-dev-base64-com-minimo-32-bytes-nao-usar-em-prod` | *(Secret)* | Secret Manager (`cuiudo-jwt-secret`) |
| `JWT_EXPIRATION_MINUTES` | `480` | `480` | Env var |
| `AUTH_TRANSPORT_MODE` | `BEARER` | `COOKIE_HTTPONLY` | Env var |
| `AUTH_COOKIE_NAME` | `cuiudo_access_token` | `cuiudo_access_token` | Env var |
| `AUTH_COOKIE_SECURE` | `false` | `true` | Env var |
| `AUTH_COOKIE_SAMESITE` | `Lax` | `Lax` | Env var |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | `https://cuiudo-frontend-<hash>-rj.a.run.app` | Env var |
| `INTERNAL_SCHEDULER_TOKEN` | `token-local-scheduler-dev` | *(Secret)* | Secret Manager (`cuiudo-scheduler-token`) |
| `LITESTREAM_ENABLED` | `false` | `true` | Env var |
| `LITESTREAM_GCS_BUCKET` | `` | `pptnc-stage-cuiudo-sqlite-repl` | Env var |
| `VAULT_ENABLED` | `false` | `true` | Env var |
| `VAULT_GCS_BUCKET` | `` | `pptnc-stage-cuiudo-vault` | Env var |
| `GCP_PROJECT_ID` | `pptnc-stage` | `pptnc-stage` | Env var |

### 3.3 Especificação de `./codebase/frontend/.env.example`

| Variável | Valor Exemplo (Local) | Produção (Cloud Run) | Observação |
| :--- | :--- | :--- | :--- |
| `NODE_ENV` | `development` | `production` | Definido no build/runtime |
| `PORT` | `3000` | `3000` | Porta do servidor Next.js `standalone` |
| `HOSTNAME` | `0.0.0.0` | `0.0.0.0` | Obrigatório para bind em container |
| `NEXT_PUBLIC_APP_NAME` | `Desafio Cuiudo` | `Desafio Cuiudo` | Identidade visual |
| `NEXT_PUBLIC_API_BASE_URL` | `http://localhost:8080/api/v1` | `/api/bff` | Local (Sprints 4–9) direto no backend; Produção (Sprint 10) usa proxy same-origin `/api/bff` para Cookies `HttpOnly` |
| `BACKEND_INTERNAL_URL` | `http://backend:8080` | `https://cuiudo-backend-<hash>-rj.a.run.app` | Usado pelo servidor Next.js (SSR e Route Handler proxy `/api/bff/*`) |
| `NEXT_PUBLIC_AUTH_MODE` | `BEARER` | `COOKIE_HTTPONLY` | Espelha o modo do backend |

### 3.4 Especificação de `.gitignore` (Raiz)
Deve ignorar obrigatoriamente:
- Variáveis e credenciais: `.env`, `.env.*`, `!.env.example`, `*.pem`, `*.key`, `*-key.json`, `service-account*.json`.
- Dados locais e logs: `*.db`, `*.db-wal`, `*.db-shm`, `data/`, `logs/`, `*.log`, `tmp/`.
- Build Backend: `codebase/backend/target/`, `.mvn/wrapper/maven-wrapper.jar` (se não versionado), `*.jar`, `*.class`.
- Build Frontend: `codebase/frontend/node_modules/`, `codebase/frontend/.next/`, `codebase/frontend/out/`, `codebase/frontend/.swc/`.
- SO e IDEs: `.DS_Store`, `Thumbs.db`, `.idea/`, `.vscode/*`, `!.vscode/extensions.json`.

---

## 4. Especificação de Containerização (Dockerfiles e Litestream)

### 4.1 Backend — `./codebase/backend/Dockerfile`
Deve seguir **multi-stage build** com imagem final enxuta, usuário não-root e suporte nativo ao **Litestream**:

1. **Estágio 1 (`builder`):**
   - Imagem base: `eclipse-temurin:21-jdk-jammy` (ou `maven:3.9.9-eclipse-temurin-21`).
   - Copia `pom.xml`, baixa dependências (`mvn dependency:go-offline`), copia `src/` e executa `mvn clean package -DskipTests`.
2. **Estágio 2 (`litestream-fetcher`):**
   - Imagem base: `litestream/litestream:0.3.13` (copia apenas o binário estático `/usr/local/bin/litestream`).
3. **Estágio 3 (`runtime`):**
   - Imagem base: `eclipse-temurin:21-jre-jammy`.
   - Instala `curl`, `ca-certificates`, `tzdata` e `sqlite3` (útil para diagnósticos e validação manual se necessário), removendo cache `apt`.
   - Configura timezone `America/Sao_Paulo`.
   - Cria usuário não-root `cuiudo` (UID `1001`) e diretórios `/data`, `/app/logs`, `/app/tmp` pertencentes a `cuiudo:cuiudo`.
   - Copia o JAR empacotado para `/app/app.jar`, o binário `/usr/local/bin/litestream`, `/app/litestream.yml` e `/app/entrypoint-backend.sh` (`chmod +x`).
   - Define `USER cuiudo`, `EXPOSE 8080`, `HEALTHCHECK` apontando para `http://localhost:8080/api/v1/health` e `ENTRYPOINT ["/app/entrypoint-backend.sh"]`.

### 4.2 Fluxo de Boot, Litestream e Graceful Shutdown (`infra/entrypoint-backend.sh`)
Este script é crítico para evitar perda de dados ou corrupção do SQLite no Cloud Run:

1. **Modo Local (`LITESTREAM_ENABLED=false`):**
   - Executa `exec java ${JAVA_OPTS} -jar /app/app.jar` diretamente como PID 1, garantindo recebimento direto do sinal `SIGTERM` pelo Spring Boot (que dispara `PRAGMA wal_checkpoint(TRUNCATE)` via `@PreDestroy`).
2. **Modo Produção (`LITESTREAM_ENABLED=true`):**
   - **Passo 1 — Restauração no Startup:** Executa `litestream restore -if-db-not-exists -if-replica-exists -config /app/litestream.yml "${SQLITE_DB_PATH}"`.
     - Se o banco ainda não existir no bucket (primeiro deploy), inicia normalmente e o Flyway cria o schema `V1__init.sql`.
     - Se já existir réplica no GCS, restaura o estado mais recente antes de subir a JVM.
   - **Passo 2 — Supervisão e Replicação Contínua:** Executa `exec litestream replicate -config /app/litestream.yml -exec "java ${JAVA_OPTS} -jar /app/app.jar"`.
   - **Passo 3 — Comportamento no `SIGTERM` (Cloud Run envia `SIGTERM` e aguarda até 10s):**
     - O Litestream propaga o `SIGTERM` para o processo filho (Spring Boot).
     - O Spring Boot (`server.shutdown=graceful`, `spring.lifecycle.timeout-per-shutdown-phase=6s`) recusa novas requisições, conclui transações em voo e executa `PRAGMA wal_checkpoint(TRUNCATE)`.
     - Após a JVM encerrar, o Litestream realiza o sync final dos frames WAL pendentes para o GCS e finaliza limpo.
   - **Parâmetros recomendados de JVM no Cloud Run (512Mi–1Gi RAM):**
     - `JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Duser.timezone=America/Sao_Paulo"`

### 4.3 Configuração do Litestream (`infra/litestream.yml`)
- Deve utilizar expansão de variáveis de ambiente suportada nativamente pelo Litestream:
  - `path`: `${SQLITE_DB_PATH}` (`/data/cuiudo.db`)
  - `replicas`:
    - `type`: `gcs`
    - `bucket`: `${LITESTREAM_GCS_BUCKET}`
    - `path`: `cuiudo-db`
    - `sync-interval`: `1s` (baixa janela de perda em crash abrupto)
    - `snapshot-interval`: `1h`
    - `retention`: `168h` (7 dias de histórico WAL para point-in-time recovery)
    - `validation-interval`: `12h`

### 4.4 Frontend — `./codebase/frontend/Dockerfile`
Deve seguir **multi-stage build** com Next.js `output: "standalone"`:

1. **Estágio 1 (`deps`):**
   - Imagem base: `node:20-alpine`.
   - Copia `package.json` e `package-lock.json` e executa `npm ci`.
2. **Estágio 2 (`builder`):**
   - Copia `node_modules` e o código-fonte.
   - Recebe `ARG NEXT_PUBLIC_API_BASE_URL`, `ARG NEXT_PUBLIC_APP_NAME`, `ARG NEXT_PUBLIC_AUTH_MODE` e exporta como `ENV` para o `npm run build` (variáveis `NEXT_PUBLIC_*` são embutidas no bundle client-side no momento do build).
   - Define `ENV NEXT_TELEMETRY_DISABLED=1`.
3. **Estágio 3 (`runner`):**
   - Imagem base: `node:20-alpine`.
   - Cria usuário não-root `nextjs` (UID `1001`).
   - Copia apenas `.next/standalone`, `.next/static` e `public/`.
   - Define `USER nextjs`, `EXPOSE 3000`, `ENV PORT=3000`, `ENV HOSTNAME=0.0.0.0`, `CMD ["node", "server.js"]`.

---

## 5. Orquestração Local (`docker-compose.yml`)

A raiz do repositório conterá `docker-compose.yml` para subir ambos os containers localmente com um único comando (`docker compose up --build`):

1. **Serviço `backend`:**
   - `build`: `./codebase/backend`
   - `container_name`: `cuiudo-backend`
   - `env_file`: `./codebase/backend/.env`
   - `ports`: `8080:8080`
   - `volumes`:
     - `cuiudo_sqlite_data:/data` (persistência do `cuiudo.db`, `-wal`, `-shm`)
     - `cuiudo_backend_logs:/app/logs` (logs em texto simples com `append=true`)
   - `healthcheck`: `curl -f http://localhost:8080/api/v1/health || exit 1` (`interval: 10s`, `timeout: 5s`, `retries: 5`, `start_period: 25s`).
   - `networks`: `cuiudo-net`
2. **Serviço `frontend`:**
   - `build`: `./codebase/frontend` (passando `args` para `NEXT_PUBLIC_*` a partir do `.env`)
   - `container_name`: `cuiudo-frontend`
   - `env_file`: `./codebase/frontend/.env`
   - `ports`: `3000:3000`
   - `depends_on`: `backend` (`condition: service_healthy`)
   - `networks`: `cuiudo-net`
3. **Volumes e Rede:**
   - Volumes nomeados: `cuiudo_sqlite_data`, `cuiudo_backend_logs`.
   - Rede bridge dedicada: `cuiudo-net`.
4. **Uso de ADC local (se necessário testar integração GCP em dev):**
   - Opcionalmente via `docker-compose.override.yml` (não commitado ou documentado), montar `~/.config/gcloud/application_default_credentials.json:/tmp/keys/adc.json:ro` e exportar `GOOGLE_APPLICATION_CREDENTIALS=/tmp/keys/adc.json`.

---

## 6. Infraestrutura de Produção no GCP (`pptnc-stage`)

### 6.1 APIs GCP Obrigatórias
O script `infra/scripts/gcp-bootstrap.sh` deve habilitar as seguintes APIs no projeto `pptnc-stage`:
- `run.googleapis.com` (Cloud Run)
- `cloudbuild.googleapis.com` (Cloud Build)
- `artifactregistry.googleapis.com` (Artifact Registry)
- `storage.googleapis.com` (Cloud Storage)
- `secretmanager.googleapis.com` (Secret Manager)
- `cloudscheduler.googleapis.com` (Cloud Scheduler)
- `iam.googleapis.com` (IAM)

### 6.2 Artifact Registry
- **Nome do repositório:** `cuiudo-repo`
- **Formato:** `docker`
- **Região:** `southamerica-east1`
- **URI base:** `southamerica-east1-docker.pkg.dev/pptnc-stage/cuiudo-repo`
- **Política de limpeza recomendada:** manter as últimas 10 versões de cada imagem para controle de custos.

### 6.3 Buckets Google Cloud Storage (Isolamento Total)

| Bucket | Finalidade | Região | Versionamento | Retention Policy | Acesso de Escrita/Exclusão |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`pptnc-stage-cuiudo-sqlite-repl`** | Replicação WAL contínua do **Litestream** | `southamerica-east1` | Ativado (opcional, recomendado) | Sem lock rígido (Litestream precisa limpar WALs antigos conforme `retention: 168h`) | SA do Backend (`roles/storage.objectAdmin` **restrito apenas a este bucket**) |
| **`pptnc-stage-cuiudo-vault`** | **Vault de Integridade** (snapshots `VACUUM INTO` + `.sha256`) | `southamerica-east1` | **Obrigatório (`--versioning`)** | **Obrigatório (ex.: `30d` — 2.592.000s)** | SA do Backend possui **somente `roles/storage.objectCreator`** (proibida exclusão e sobrescrita!) |

> [!IMPORTANT]
> **Uniform Bucket-Level Access (`--uniform-bucket-level-access`)** e **Public Access Prevention (`--public-access-prevention`)** são obrigatórios em ambos os buckets.

### 6.4 GCP Secret Manager
Todos os segredos de produção residem exclusivamente no Secret Manager do projeto `pptnc-stage`:

| Nome do Secret | Variável no Container | Requisitos de Geração |
| :--- | :--- | :--- |
| **`cuiudo-jwt-secret`** | `JWT_SECRET` | Chave aleatória criptográfica `openssl rand -base64 48` (>= 256 bits) usada para assinar/verificar os cookies `HttpOnly`. |
| **`cuiudo-admin-password`** | `ADMIN_DEFAULT_PASSWORD` | Senha forte inicial do usuário `MASTER` (`admin`). |
| **`cuiudo-scheduler-token`** | `INTERNAL_SCHEDULER_TOKEN` | Token aleatório `openssl rand -hex 32` usado nos jobs internos do Cloud Scheduler. |

### 6.5 Contas de Serviço (Service Accounts) e Matriz IAM (Menor Privilégio)

Conforme exigido em `infra-devops.md`, cada asset/componente em produção possui sua própria Service Account dedicada com o mínimo de privilégios necessário:

| Service Account | Asset / Uso | Permissões IAM Necessárias (Escopo Mínimo) | Justificativa |
| :--- | :--- | :--- | :--- |
| **`sa-cuiudo-backend@pptnc-stage.iam.gserviceaccount.com`** | Serviço Cloud Run `cuiudo-backend` | 1. `roles/storage.objectAdmin` **somente** no bucket `pptnc-stage-cuiudo-sqlite-repl`<br>2. `roles/storage.objectCreator` **somente** no bucket `pptnc-stage-cuiudo-vault`<br>3. `roles/secretmanager.secretAccessor` **somente** nos 3 secrets `cuiudo-*`<br>4. `roles/logging.logWriter` (projeto) | Permite ao Litestream ler/gravar/rotacionar WALs no bucket de replicação, permite ao backend gravar snapshots no Vault **sem jamais poder deletá-los**, e permite ler seus próprios segredos. |
| **`sa-cuiudo-frontend@pptnc-stage.iam.gserviceaccount.com`** | Serviço Cloud Run `cuiudo-frontend` | 1. `roles/logging.logWriter` (projeto) | O frontend não acessa GCS, banco de dados nem Secret Manager; precisa apenas emitir logs de execução. |
| **`sa-cuiudo-cloudbuild@pptnc-stage.iam.gserviceaccount.com`** | Pipeline CI/CD (`cloudbuild.yaml`) | 1. `roles/artifactregistry.writer` (no repo `cuiudo-repo`)<br>2. `roles/run.admin` (para implantar revisões Cloud Run)<br>3. `roles/iam.serviceAccountUser` **somente** sobre `sa-cuiudo-backend` e `sa-cuiudo-frontend`<br>4. `roles/logging.logWriter` | Permite construir imagens, publicá-las no Artifact Registry e implantar os dois serviços Cloud Run vinculando suas respectivas SAs. |
| **`sa-cuiudo-scheduler@pptnc-stage.iam.gserviceaccount.com`** | Jobs do Cloud Scheduler | Nenhuma permissão de escrita em dados; opcionalmente `roles/run.invoker` (caso algum dia a borda seja fechada). | Isola a identidade de execução dos cron jobs internos. |

### 6.6 Configuração dos Serviços Cloud Run

| Parâmetro | `cuiudo-backend` | `cuiudo-frontend` |
| :--- | :--- | :--- |
| **Região** | `southamerica-east1` | `southamerica-east1` |
| **Autenticação de Borda** | `--allow-unauthenticated` (JWT/Cookie tratado na app) | `--allow-unauthenticated` |
| **Service Account** | `sa-cuiudo-backend@pptnc-stage.iam.gserviceaccount.com` | `sa-cuiudo-frontend@pptnc-stage.iam.gserviceaccount.com` |
| **Porta** | `8080` | `3000` |
| **CPU / Memória** | `1 vCPU` / `1 GiB` | `1 vCPU` / `512 MiB` |
| **Escalabilidade (`min` / `max`)** | `min-instances=0` (ou `1` se quiser evitar cold start) / **`max-instances=1` (OBRIGATÓRIO)** | `min-instances=0` / `max-instances=3` |
| **CPU Allocation** | `--no-cpu-throttling` (CPU sempre alocada enquanto instância ativa, garantindo background sync do Litestream e schedulers) | `--cpu-throttling` (padrão sob demanda) |
| **Concorrência (`concurrency`)** | `40` | `80` |
| **Startup Probe** | HTTP `GET /api/v1/health` (timeout `5s`, period `10s`, failureThreshold `6`) | HTTP `GET /login` (timeout `5s`, period `10s`, failureThreshold `5`) |
| **Liveness Probe** | HTTP `GET /api/v1/health` (period `30s`) | HTTP `GET /login` (period `30s`) |

> [!WARNING]
> **Por que `max-instances=1` no `cuiudo-backend` é inegociável?**  
> O SQLite é um banco embarcado em arquivo único. Se o Cloud Run escalar para 2 instâncias simultâneas replicando via Litestream para o mesmo bucket GCS, ocorrerá **split-brain** e sobrescrita de arquivos WAL com perda de dados.

### 6.7 Cloud Scheduler (Jobs Internos em Produção)
Como o Cloud Run pode escalar a zero (`min-instances=0`) fora de horários de uso, os jobs periódicos não devem depender exclusivamente de `@Scheduled` em memória; o **Cloud Scheduler** aciona os endpoints internos do backend com timezone `America/Sao_Paulo`:

1. **Job `cuiudo-daily-closing`:**
   - **Cron:** `5 0 * * *` (`00:05`, timezone `America/Sao_Paulo`)
   - **Destino:** `POST https://<URL_BACKEND>/api/v1/internal/jobs/daily-closing`
   - **Header:** `X-Internal-Job-Token: <valor do secret cuiudo-scheduler-token>`
   - **Retry:** 3 tentativas com backoff exponencial (operação 100% idempotente).
2. **Job `cuiudo-vault-snapshot`:**
   - **Cron:** `30 */6 * * *` (a cada 6 horas, nos minutos `:30`, timezone `America/Sao_Paulo`)
   - **Destino:** `POST https://<URL_BACKEND>/api/v1/internal/jobs/vault-snapshot`
   - **Header:** `X-Internal-Job-Token: <valor do secret cuiudo-scheduler-token>`
   - **Retry:** 2 tentativas.

---

## 7. Pipeline de Build e Deploy (`cloudbuild.yaml`)

### 7.1 Estratégia de Variáveis de Ambiente a partir dos `.env` Locais
Para atender ao requisito de `infra-devops.md` (*"criação de variáveis de ambiente baseados nos arquivo .env locais"*) sem violar boas práticas de segurança:

1. **Script auxiliar `infra/scripts/env-to-cloudrun.sh`:**
   - Lê um arquivo `.env` de ambiente (ex.: `codebase/backend/.env.prod` gerado localmente a partir do `.env.example` — fora do Git, ou enviado no contexto do `gcloud builds submit`).
   - Filtra automaticamente linhas comentadas (`#`), linhas vazias e **exclui explicitamente chaves sensíveis** (`JWT_SECRET`, `ADMIN_DEFAULT_PASSWORD`, `INTERNAL_SCHEDULER_TOKEN`), garantindo que segredos jamais sejam passados via `--set-env-vars`.
   - Gera um arquivo YAML no formato `--env-vars-file` aceito nativamente pelo `gcloud run deploy` (mais seguro que strings delimitadas por vírgula quando valores contêm vírgulas, como `CORS_ALLOWED_ORIGINS`).
2. **Uso no `cloudbuild.yaml`:**
   - Aceita substituições (`substitutions`):
     - `_REGION`: `southamerica-east1`
     - `_REPO`: `cuiudo-repo`
     - `_APP_VERSION`: `0.1.10` (versão semântica atual)
     - `_BACKEND_SERVICE`: `cuiudo-backend`
     - `_FRONTEND_SERVICE`: `cuiudo-frontend`
     - `_ENV_FILE_BACKEND`: `codebase/backend/.env.prod` (fallback para valores padrão de produção se rodando via trigger Git sem `.env.prod` local)
     - `_ENV_FILE_FRONTEND`: `codebase/frontend/.env.prod`

### 7.2 Etapas Obrigatórias do `cloudbuild.yaml`

O arquivo `cloudbuild.yaml` na raiz do repositório deve executar os passos abaixo na ordem exata:

1. **Step 1 (`build-backend`):**
   - Constrói a imagem Docker `./codebase/backend/Dockerfile` tagueada como:
     - `southamerica-east1-docker.pkg.dev/$PROJECT_ID/${_REPO}/cuiudo-backend:${_APP_VERSION}`
     - `southamerica-east1-docker.pkg.dev/$PROJECT_ID/${_REPO}/cuiudo-backend:latest`
2. **Step 2 (`push-backend`):**
   - Envia as tags da imagem do backend para o Artifact Registry.
3. **Step 3 (`prepare-backend-env`):**
   - Executa `infra/scripts/env-to-cloudrun.sh` sobre o `.env` do backend para gerar `/workspace/backend-env.yaml` (sem segredos).
4. **Step 4 (`deploy-backend`):**
   - Executa `gcloud run deploy ${_BACKEND_SERVICE}` com:
     - `--image=southamerica-east1-docker.pkg.dev/$PROJECT_ID/${_REPO}/cuiudo-backend:${_APP_VERSION}`
     - `--region=${_REGION}`
     - `--service-account=sa-cuiudo-backend@$PROJECT_ID.iam.gserviceaccount.com`
     - `--allow-unauthenticated`
     - `--port=8080 --cpu=1 --memory=1Gi --no-cpu-throttling`
     - `--min-instances=0 --max-instances=1 --concurrency=40`
     - `--env-vars-file=/workspace/backend-env.yaml`
     - `--set-secrets=JWT_SECRET=cuiudo-jwt-secret:latest,ADMIN_DEFAULT_PASSWORD=cuiudo-admin-password:latest,INTERNAL_SCHEDULER_TOKEN=cuiudo-scheduler-token:latest`
   - Captura a URL real publicada do backend via `gcloud run services describe` e grava em `/workspace/backend_url.txt`.
5. **Step 5 (`build-frontend`):**
   - Constrói a imagem Docker `./codebase/frontend/Dockerfile` passando `--build-arg NEXT_PUBLIC_API_BASE_URL=/api/bff`, `--build-arg NEXT_PUBLIC_APP_NAME="Desafio Cuiudo"`, `--build-arg NEXT_PUBLIC_AUTH_MODE=COOKIE_HTTPONLY`.
6. **Step 6 (`push-frontend`):**
   - Envia as tags `${_APP_VERSION}` e `latest` da imagem do frontend para o Artifact Registry.
7. **Step 7 (`prepare-frontend-env`):**
   - Gera `/workspace/frontend-env.yaml` a partir do `.env` do frontend injetando automaticamente `BACKEND_INTERNAL_URL` lido de `/workspace/backend_url.txt`.
8. **Step 8 (`deploy-frontend`):**
   - Executa `gcloud run deploy ${_FRONTEND_SERVICE}` com:
     - `--image=southamerica-east1-docker.pkg.dev/$PROJECT_ID/${_REPO}/cuiudo-frontend:${_APP_VERSION}`
     - `--region=${_REGION}`
     - `--service-account=sa-cuiudo-frontend@$PROJECT_ID.iam.gserviceaccount.com`
     - `--allow-unauthenticated`
     - `--port=3000 --cpu=1 --memory=512Mi`
     - `--min-instances=0 --max-instances=3 --concurrency=80`
     - `--env-vars-file=/workspace/frontend-env.yaml`
   - Captura a URL real do frontend e (se necessário) atualiza `CORS_ALLOWED_ORIGINS` no serviço backend.
9. **Step 9 (`smoke-test`):**
   - Valida `curl -f https://<URL_BACKEND>/api/v1/health` e `curl -f https://<URL_FRONTEND>/login` para confirmar implantação saudável.
10. **Opções do Build:**
    - `serviceAccount: projects/pptnc-stage/serviceAccounts/sa-cuiudo-cloudbuild@pptnc-stage.iam.gserviceaccount.com`
    - `options: { logging: CLOUD_LOGGING_ONLY }`

### 7.3 Estratégia de Rollback
- Caso o `smoke-test` ou uma validação pós-deploy falhe, o rollback é imediato via redirecionamento de tráfego no Cloud Run para a revisão anterior estável:
  `gcloud run services update-traffic <SERVICO> --region=southamerica-east1 --to-revisions=<REVISAO_ANTERIOR>=100`.

---

## 8. Disaster Recovery e Procedimentos de Restauração

1. **Cenário A — Restart normal ou troca de container no Cloud Run:**
   - Automático: o `entrypoint-backend.sh` restaura `/data/cuiudo.db` a partir do bucket `pptnc-stage-cuiudo-sqlite-repl` antes de subir o Spring Boot.
2. **Cenário B — Corrupção lógica ou exclusão acidental na réplica ativa (Recuperação via Vault):**
   - **Passo 1:** Escalar temporariamente ou pausar o serviço `cuiudo-backend` (evitar novas escritas).
   - **Passo 2:** Baixar do bucket imutável `gs://pptnc-stage-cuiudo-vault/snapshots/YYYY/MM/` o snapshot `.db` desejado e seu respectivo arquivo `.db.sha256`.
   - **Passo 3:** Validar integridade local antes de restaurar:
     - `sha256sum -c cuiudo-vault-<timestamp>.db.sha256` (deve retornar `OK`).
     - `sqlite3 cuiudo-vault-<timestamp>.db "PRAGMA integrity_check;"` (deve retornar `ok`).
   - **Passo 4:** Limpar a réplica corrompida no bucket `pptnc-stage-cuiudo-sqlite-repl`, subir o snapshot validado via `litestream replicate` inicial (ou substituir e iniciar o serviço) e validar `GET /api/v1/health`.

---

## 9. Riscos, Conflitos Identificados e Pontos de Atenção

1. **Conflito Resolvido — Região GCP (`us-east1` vs `southamerica-east1`):**
   - `infra-devops.md` mencionava `Zone: us-east1` (além de usar o termo "Zone" para uma região). Conforme alinhamento consolidado em `implementation_plan.md`, toda a infraestrutura foi padronizada na região **`southamerica-east1`**.
2. **Conflito Resolvido — Identidade do Projeto (`PPTNC Poke Deck` vs `Desafio Cuiudo`):**
   - Todas as nomenclaturas de serviços, buckets, imagens e secrets foram padronizadas para `cuiudo-*`.
3. **Risco — Janela de 10 segundos do `SIGTERM` no Cloud Run:**
   - O Cloud Run concede no máximo **10 segundos** após enviar `SIGTERM` antes de emitir `SIGKILL`. Por isso, o Spring Boot deve configurar `spring.lifecycle.timeout-per-shutdown-phase=6s`, deixando margem segura de ~4 segundos para o `PRAGMA wal_checkpoint(TRUNCATE)` e o sync final do Litestream ao GCS.
4. **Risco — Cold Start vs. `min-instances`:**
   - Com `min-instances=0`, o primeiro acesso após inatividade soma o tempo de restore do Litestream (~1–3s para bancos pequenos) + boot da JVM (~4–8s). Se a experiência inicial exigir resposta imediata sem cold start, recomenda-se ajustar o backend para `min-instances=1` (com custo mensal correspondente no GCP).
5. **Risco — Envio de `.env` local no Cloud Build:**
   - Como arquivos `.env` reais não devem estar no Git, o script `env-to-cloudrun.sh` **nunca** deve exportar segredos (`JWT_SECRET`, senhas, tokens) para `--set-env-vars`. Apenas variáveis não-sensíveis são convertidas; segredos vêm exclusivamente do Secret Manager.
6. **Ponto para Confirmação na Revisão Humana:**
   - **Prazo da Retention Policy do bucket Vault:** definido como **`30 dias`** por padrão neste documento (pode ser ajustado para `90 dias` ou outro valor antes do `gcp-bootstrap.sh` ser executado na Sprint 10).
   - **Proxy BFF `/api/bff/*` no Next.js em Produção:** adotado para permitir Cookies `HttpOnly` com `SameSite=Lax` em mesmo domínio (`same-origin`), evitando bloqueios de cookies cross-site entre `cuiudo-frontend-*.run.app` e `cuiudo-backend-*.run.app`.