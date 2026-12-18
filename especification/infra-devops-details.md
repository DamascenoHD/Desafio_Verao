# Especificação Detalhada de Infraestrutura e DevOps — Projeto Desafio Cuiudo

> **Documento fonte:** `infra-devops.md`
>
> **Documentos relacionados:** `project.md`, `architecture-details.md`, `business-rules-details.md`, `implementation_plan.md`
>
> **Escopo:** Definição detalhada de versionamento, gestão de variáveis de ambiente, Dockerfiles enxutos, Docker Compose local, provisionamento GCP (`pptnc-stage`) otimizado para o **Always Free Tier (custo zero)**, persistência SQLite com Litestream + GCS, Vault de integridade imutável, Secret Manager, Contas de Serviço (IAM), Cloud Run, Cloud Scheduler e pipeline de CI/CD via Cloud Build (`cloudbuild.yaml`).

## 1. Visão Geral da Infraestrutura e Alinhamento Always Free Tier (Custo Zero)

1. **Identidade e Topologia:**
   * Aplicação web **Desafio Cuiudo** (removidas todas as referências legadas a `"PPTNC Poke Deck"`).
   * Composta por **2 containers independentes** mantidos no mesmo monorepo Git:
     * **`cuiudo-frontend` (`./codebase/frontend`):** Next.js 15+ (`output: "standalone"`), porta `3000`.
     * **`cuiudo-backend` (`./codebase/backend`):** Java 21 + Spring Boot 3.4+ + SQLite (modo WAL) + binário **Litestream** (em produção), porta `8080`.

2. **Alinhamento de Região e Otimização Always Free Tier:**
   * **Projeto GCP:** `pptnc-stage`
   * **Região oficial:** **`us-east1`** (Carolina do Sul — Tier 1).
     * **Motivo da decisão:** O **Always Free Tier do Google Cloud Storage** (`5 GB` Standard, `5.000` operações Classe A e `50.000` operações Classe B/mês) só é válido em `us-east1`, `us-central1` e `us-west1`. Além disso, `us-east1` é região **Tier 1** no Cloud Run (`180.000` vCPU-segundos, `360.000` GiB-segundos e `2 milhões` de requisições grátis/mês). A latência a partir do Brasil (\~110–130ms) é imperceptível para o sistema de estudos e viabiliza custo **R$ 0** em produção.
   * **Controles obrigatórios de custo zero aplicados:**
     * **Cloud Run (`--cpu-throttling` + `min-instances=0` + `512 MiB`):** Faturamento baseado em requisição (*request-based*), escalando a zero quando ocioso.
     * **Polling otimizado no Frontend (`60s` + `refreshWhenHidden: false`):** Evita acordar o backend desnecessariamente quando a aba está em segundo plano.
     * **Litestream calibrado (`sync-interval: 5s`, `snapshot-interval: 24h`, `retention: 72h`, `validation-interval: 24h`):** Minimiza operações Classe A no GCS mantendo replicação confiável do WAL.
     * **Vault 1x/dia (`03:30 America/Sao_Paulo`, retenção `14d`):** Ocupa poucos MB no GCS e cerca de ~60 operações Classe A/mês.
     * **Artifact Registry enxuto (imagem Alpine + Cleanup Policy mantendo apenas `1` versão ativa por pacote):** Mantém o armazenamento total abaixo do limite grátis de **`0,5 GB/mês`**.
     * **Secret Manager (`3` secrets de `6` grátis) e Cloud Scheduler (`2` jobs de `3` grátis):** 100% dentro das cotas gratuitas.
     * **Budget Alert obrigatório:** Alerta de orçamento configurado em `US$ 1,00` na conta de faturamento GCP.

3. **Execução Local vs. Produção:**
   * **Local (Sprints 1 a 9.5 e pré-validação da Sprint 10):** Orquestração via `docker-compose.yml` com volumes Docker persistentes (`/data` e `/app/logs`), 100% gratuito e sem dependência do GCP.
   * **Produção (Sprint 10):** Implantação no **Google Cloud Run** (`us-east1`) com `--allow-unauthenticated`, delegando autenticação ao BFF via **Cookies `HttpOnly` + Proxy Same-Origin (`/api/bff/*`)**. O serviço backend opera obrigatoriamente com **`max-instances=1`** e replicação SQLite via **Litestream + GCS** (sem GCS FUSE).

```
flowchart TB
    subgraph DEV["Ambiente Local (Docker Compose — 100% Gratuito)"]
        DEV_FE["cuiudo-frontend (:3000)"] -->|HTTP / Proxy BFF| DEV_BE["cuiudo-backend (:8080)"]
        DEV_BE --> DEV_VOL_DB[("Volume Docker /data")]
        DEV_BE --> DEV_VOL_LOG[("Volume Docker /app/logs")]
    end

    subgraph PROD["Produção — GCP Always Free Tier (Projeto: pptnc-stage | Região: us-east1)"]
        AR["Artifact Registry (us-east1)\ncuiudo-repo (Cleanup: keep 1)"]
        CB["Cloud Build\n(cloudbuild.yaml)"] -->|Build & Push| AR
        CB -->|Deploy| CR_FE
        CB -->|Deploy| CR_BE

        USER["Usuários (HTTPS)"] --> CR_FE["Cloud Run: cuiudo-frontend\n(min:0, max:2, 512Mi, cpu-throttling)"]
        CR_FE -->|/api/bff/* Proxy Same-Origin| CR_BE["Cloud Run: cuiudo-backend\n(min:0, max:1 — Obrigatório, 512Mi, cpu-throttling)"]

        CR_BE <-->|Litestream WAL Sync (5s)| GCS_REPL[("GCS Bucket: Replicação WAL\npptnc-stage-cuiudo-sqlite-repl (us-east1)")]
        CR_BE -->|VACUUM INTO + SHA-256\nSomente Criação (1x/dia)| GCS_VAULT[("GCS Bucket: Vault Imutável\npptnc-stage-cuiudo-vault (us-east1)\nVersioning + Retention 14d")]
        SM["GCP Secret Manager\n(3 secrets grátis)"] -.->|Env / Secret Mount| CR_BE
        CS["Cloud Scheduler\n(2 jobs grátis)"] -->|POST /api/v1/internal/jobs/*| CR_BE
    end
```

## 2. Repositório Git e Versionamento Semântico

### 2.1 Estrutura do Repositório

* **URL:** `https://github.com/DamascenoHD/Desafio_Verao.git`
* **Modelo:** Monorepo contendo especificações, planejamento, infraestrutura e os dois assets de código:

```
./
├── project.md
├── .gitignore
├── docker-compose.yml              # Orquestração local dos 2 containers
├── cloudbuild.yaml                 # Pipeline principal GCP Cloud Build (us-east1)
├── infra/
│   ├── litestream.yml              # Configuração de replicação SQLite -> GCS (otimizada Free Tier)
│   ├── entrypoint-backend.sh       # Script de boot + restore Litestream + SIGTERM
│   └── scripts/
│       ├── gcp-bootstrap.sh        # Provisionamento inicial de buckets, IAM, AR (cleanup), secrets e scheduler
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

1. **Formato:** `{release}.{version}.{build}` (ex.: `0.1.0` $\rightarrow$ `0.1.10` $\rightarrow$ `1.0.0`).
2. **Tabela de Evolução Consolidada:**
   * Baseline inicial: `0.1.0`
   * Sprints 1 a 9: `0.1.1` a `0.1.9`
   * Sprint 9.5 (Rankings e Tabelas da Home): `0.1.10`
   * Sprint 10 (Hardening Produção, Cookies `HttpOnly`, Vault GCS, Mobile Drawer e Deploy Always Free): **`1.0.0`** (tag `v1.0.0`).
3. **Sincronização da Versão nos Artefatos:**
   * **Tag Git anotada:** `git tag -a v1.0.0 -m "Sprint 10 concluída - Go-live Produção"`.
   * **`codebase/backend/pom.xml`:** `<version>1.0.0</version>`.
   * **`codebase/frontend/package.json`:** `"version": "1.0.0"`.
   * **Imagens Docker no Artifact Registry:** tagueadas com a versão semântica (`1.0.0`) para evitar excesso de digests acumulados acima dos `0,5 GB` grátis.

## 3. Gestão de Variáveis de Ambiente, `.env.example` e `.gitignore`

### 3.1 Regras de Segurança para `.env`

1. **Nunca commitar arquivos `.env` reais** no repositório Git. Apenas `.env.example` são versionados.
2. **Separação estrita entre Configuração e Segredo:**
   * **Configurações não-sensíveis:** enviadas via `--env-vars-file` gerado por `env-to-cloudrun.sh`.
   * **Segredos (`JWT_SECRET`, `ADMIN_DEFAULT_PASSWORD`, `INTERNAL_SCHEDULER_TOKEN`):** injetados exclusivamente do **GCP Secret Manager** via `--set-secrets`.

### 3.2 Especificação de `./codebase/backend/.env.example`

| Variável | Valor Exemplo (Local) | Produção (Cloud Run — `us-east1`) | Origem em Produção |
| ----- | ----- | ----- | ----- |
| `SPRING_PROFILES_ACTIVE` | `dev` | `prod` | Env var |
| `SERVER_PORT` | `8080` | `8080` | Env var |
| `TZ` | `America/Sao_Paulo` | `America/Sao_Paulo` | Env var |
| `SQLITE_DB_PATH` | `/data/cuiudo.db` | `/data/cuiudo.db` | Env var |
| `APP_LOGS_DIR` | `/app/logs` | `/app/logs` | Env var |
| `APP_TEMP_DIR` | `/app/tmp` | `/app/tmp` | Env var |
| `APP_STUDY_MAX_SESSION_MINUTES` | `120` | `120` | Env var |
| `APP_STUDY_TIMEOUT_CHECK_MS` | `30000` | `30000` | Env var |
| `ADMIN_DEFAULT_USERNAME` | `admin` | `admin` | Env var |
| `ADMIN_DEFAULT_PASSWORD` | `troque-esta-senha-local` | *(Secret)* | Secret Manager (`cuiudo-admin-password`) |
| `JWT_SECRET` | `chave-dev-base64-com-minimo-32-bytes-nao-usar-em-prod` | *(Secret)* | Secret Manager (`cuiudo-jwt-secret`) |
| `JWT_EXPIRATION_MINUTES` | `480` | `480` | Env var |
| `AUTH_TRANSPORT_MODE` | `BEARER` *(ou `COOKIE_HTTPONLY`)* | `COOKIE_HTTPONLY` | Env var |
| `AUTH_COOKIE_NAME` | `cuiudo_access_token` | `cuiudo_access_token` | Env var |
| `AUTH_COOKIE_SECURE` | `false` | `true` | Env var |
| `AUTH_COOKIE_SAMESITE` | `Lax` | `Lax` | Env var |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | `https://cuiudo-frontend-<hash>-ue.a.run.app` | Env var |
| `INTERNAL_SCHEDULER_TOKEN` | `token-local-scheduler-dev` | *(Secret)* | Secret Manager (`cuiudo-scheduler-token`) |
| `LITESTREAM_ENABLED` | `false` | `true` | Env var |
| `LITESTREAM_GCS_BUCKET` | `` | `pptnc-stage-cuiudo-sqlite-repl` | Env var |
| `VAULT_ENABLED` | `false` | `true` | Env var |
| `VAULT_GCS_BUCKET` | `` | `pptnc-stage-cuiudo-vault` | Env var |
| `GCP_PROJECT_ID` | `pptnc-stage` | `pptnc-stage` | Env var |

### 3.3 Especificação de `./codebase/frontend/.env.example`

| Variável | Valor Exemplo (Local) | Produção (Cloud Run — `us-east1`) | Observação |
| ----- | ----- | ----- | ----- |
| `NODE_ENV` | `development` | `production` | Definido no build/runtime |
| `PORT` | `3000` | `3000` | Porta do servidor Next.js `standalone` |
| `HOSTNAME` | `0.0.0.0` | `0.0.0.0` | Obrigatório para bind em container |
| `NEXT_PUBLIC_APP_NAME` | `Desafio Cuiudo` | `Desafio Cuiudo` | Identidade visual |
| `NEXT_PUBLIC_API_BASE_URL` | `http://localhost:8080/api/v1` *(ou `/api/bff`)* | `/api/bff` | Produção usa proxy same-origin `/api/bff` para Cookies `HttpOnly` |
| `BACKEND_INTERNAL_URL` | `http://backend:8080` | `https://cuiudo-backend-<hash>-ue.a.run.app` | Usado pelo Route Handler proxy `/api/bff/*` |
| `NEXT_PUBLIC_AUTH_MODE` | `BEARER` *(ou `COOKIE_HTTPONLY`)* | `COOKIE_HTTPONLY` | Espelha o modo do backend |

### 3.4 Especificação de `.gitignore` (Raiz)

Ignora obrigatoriamente `.env`, `.env.*`, `!.env.example`, `*.pem`, `*.key`, `*-key.json`, `service-account*.json`, `*.db`, `*.db-wal`, `*.db-shm`, `data/`, `logs/`, `*.log`, `tmp/`, `codebase/backend/target/`, `*.jar`, `*.class`, `codebase/frontend/node_modules/`, `codebase/frontend/.next/`, `codebase/frontend/out/`, `codebase/frontend/.swc/`, `.DS_Store`, `Thumbs.db`, `.idea/`, `.vscode/*`, `!.vscode/extensions.json`.

## 4. Especificação de Containerização (Dockerfiles Enxutos e Litestream)

### 4.1 Backend — `./codebase/backend/Dockerfile` (Otimizado para `< 0,5 GB` no Artifact Registry e `512 MiB` RAM)

1. **Estágio 1 (`builder`):** `eclipse-temurin:21-jdk-alpine` (ou `maven:3.9.9-eclipse-temurin-21-alpine`) compilando `mvn clean package -DskipTests`.
2. **Estágio 2 (`litestream-fetcher`):** `litestream/litestream:0.3.13` copiando `/usr/local/bin/litestream`.
3. **Estágio 3 (`runtime`):**
   * Imagem base: **`eclipse-temurin:21-jre-alpine`** *(reduz ~100 MB em comparação à imagem Ubuntu/Jammy, crucial para caber no limite grátis de `0,5 GB` do Artifact Registry junto com o frontend; `sqlite-jdbc >= 3.47` inclui suporte nativo musl Linux)*.
   * Instala `curl`, `ca-certificates`, `tzdata`, `sqlite` e `bash` (ou usa `sh` POSIX), removendo cache `apk`.
   * Configura timezone `America/Sao_Paulo`, usuário não-root `cuiudo` (UID `1001`), diretórios `/data`, `/app/logs`, `/app/tmp`.
   * Copia `/app/app.jar`, `/usr/local/bin/litestream`, `/app/litestream.yml` e `/app/entrypoint-backend.sh`.
   * `USER cuiudo`, `EXPOSE 8080`, `HEALTHCHECK` em `/api/v1/health`, `ENTRYPOINT ["/app/entrypoint-backend.sh"]`.

### 4.2 Fluxo de Boot, Litestream e Graceful Shutdown (`infra/entrypoint-backend.sh`)

1. **Parâmetros de JVM otimizados para `512 MiB` RAM no Cloud Run:**
   * `JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -Duser.timezone=America/Sao_Paulo"`
2. **Modo Local (`LITESTREAM_ENABLED=false`):** `exec java ${JAVA_OPTS} -jar /app/app.jar`.
3. **Modo Produção (`LITESTREAM_ENABLED=true`):**
   * `litestream restore -if-db-not-exists -if-replica-exists -config /app/litestream.yml "${SQLITE_DB_PATH}"`
   * `exec litestream replicate -config /app/litestream.yml -exec "java ${JAVA_OPTS} -jar /app/app.jar"`
   * No `SIGTERM` do Cloud Run (janela de 10s com CPU plena): Spring Boot encerra em até `6s` (`PRAGMA wal_checkpoint(TRUNCATE)`) e o Litestream finaliza o flush dos frames WAL restantes ao GCS antes de sair.

### 4.3 Configuração do Litestream (`infra/litestream.yml` — Calibrada para Always Free GCS)

* `path`: `${SQLITE_DB_PATH}` (`/data/cuiudo.db`)
* `replicas`:
  * `type`: `gcs`
  * `bucket`: `${LITESTREAM_GCS_BUCKET}`
  * `path`: `cuiudo-db`
  * `sync-interval`: **`5s`** *(equilíbrio entre proteção de dados e limite grátis de `5.000` ops Classe A/mês no GCS)*
  * `snapshot-interval`: **`24h`**
  * `retention`: **`72h`** *(3 dias de WAL no bucket de replicação; backups de longo prazo ficam no Vault)*
  * `validation-interval`: **`24h`**

### 4.4 Frontend — `./codebase/frontend/Dockerfile`

Multi-stage `node:20-alpine` com `output: "standalone"`, usuário não-root `nextjs` (UID `1001`), recebendo `ARG NEXT_PUBLIC_API_BASE_URL`, `ARG NEXT_PUBLIC_APP_NAME` e `ARG NEXT_PUBLIC_AUTH_MODE`.

## 5. Orquestração Local (`docker-compose.yml`)

Mantém os serviços `backend` (`8080:8080`, volumes `cuiudo_sqlite_data:/data` e `cuiudo_backend_logs:/app/logs`, healthcheck `/api/v1/health`) e `frontend` (`3000:3000`, `depends_on: backend (service_healthy)`) na rede `cuiudo-net`. Suporta testes locais tanto em modo `BEARER` quanto em modo `COOKIE_HTTPONLY` + Proxy BFF `/api/bff`.

## 6. Infraestrutura de Produção no GCP (`pptnc-stage` — Região `us-east1` Always Free)

### 6.1 APIs GCP Obrigatórias

`run.googleapis.com`, `cloudbuild.googleapis.com`, `artifactregistry.googleapis.com`, `storage.googleapis.com`, `secretmanager.googleapis.com`, `cloudscheduler.googleapis.com`, `iam.googleapis.com`.

### 6.2 Artifact Registry (Otimizado para `< 0,5 GB` Grátis)

* **Nome do repositório:** `cuiudo-repo`
* **Formato:** `docker`
* **Região:** **`us-east1`**
* **URI base:** `us-east1-docker.pkg.dev/pptnc-stage/cuiudo-repo`
* **Política de limpeza obrigatória (`set-cleanup-policies`):**
  * Manter apenas a **última 1 versão (`keepCount: 1`)** de cada pacote (`cuiudo-backend` e `cuiudo-frontend`) e excluir automaticamente imagens antigas/sem tag, mantendo o consumo total de armazenamento abaixo de **`0,5 GB` (Always Free)**.

### 6.3 Buckets Google Cloud Storage (`us-east1` — Elegíveis ao Always Free de 5 GB)

| Bucket | Finalidade | Região / Classe | Versionamento | Retention Policy | Acesso de Escrita/Exclusão |
| ----- | ----- | ----- | ----- | ----- | ----- |
| **`pptnc-stage-cuiudo-sqlite-repl`** | Replicação WAL contínua do **Litestream** | **`us-east1`** / `STANDARD` | Desativado *(evita acúmulo de versões antigas de WAL no Free Tier)* | Sem lock rígido (Litestream rotaciona WALs antigos após `72h`) | SA do Backend (`roles/storage.objectAdmin` **restrito apenas a este bucket**) |
| **`pptnc-stage-cuiudo-vault`** | **Vault de Integridade** (snapshots `VACUUM INTO` + `.sha256`, 1x/dia) | **`us-east1`** / `STANDARD` | **Obrigatório (`--versioning`)** | **Obrigatório (`14d` — 1.209.600s)** | SA do Backend possui **somente `roles/storage.objectCreator`** (proibida exclusão e sobrescrita!) |

> [!IMPORTANT]
> **Uniform Bucket-Level Access (`--uniform-bucket-level-access`)** e **Public Access Prevention (`--public-access-prevention`)** são obrigatórios em ambos os buckets. Adicionar também regra de Lifecycle no bucket Vault excluindo versões não-correntes após `30` dias (após vencer a retention policy de `14d`) para garantir que o bucket permaneça sempre com poucos MB.

### 6.4 GCP Secret Manager (`3` de `6` Versões Grátis)

| Nome do Secret | Variável no Container | Requisitos de Geração |
| ----- | ----- | ----- |
| **`cuiudo-jwt-secret`** | `JWT_SECRET` | `openssl rand -base64 48` (>= 256 bits) |
| **`cuiudo-admin-password`** | `ADMIN_DEFAULT_PASSWORD` | Senha forte do `MASTER` (`admin`) |
| **`cuiudo-scheduler-token`** | `INTERNAL_SCHEDULER_TOKEN` | `openssl rand -hex 32` |

### 6.5 Contas de Serviço (Service Accounts) e Matriz IAM (Menor Privilégio)

| Service Account | Asset / Uso | Permissões IAM Necessárias (Escopo Mínimo) |
| ----- | ----- | ----- |
| **`sa-cuiudo-backend@pptnc-stage.iam.gserviceaccount.com`** | Cloud Run `cuiudo-backend` | 1. `roles/storage.objectAdmin` somente em `pptnc-stage-cuiudo-sqlite-repl`<br>2. `roles/storage.objectCreator` somente em `pptnc-stage-cuiudo-vault`<br>3. `roles/secretmanager.secretAccessor` somente nos 3 secrets `cuiudo-*`<br>4. `roles/logging.logWriter` |
| **`sa-cuiudo-frontend@pptnc-stage.iam.gserviceaccount.com`** | Cloud Run `cuiudo-frontend` | 1. `roles/logging.logWriter` |
| **`sa-cuiudo-cloudbuild@pptnc-stage.iam.gserviceaccount.com`** | Pipeline CI/CD (`cloudbuild.yaml`) | 1. `roles/artifactregistry.writer` em `cuiudo-repo`<br>2. `roles/run.admin`<br>3. `roles/iam.serviceAccountUser` somente sobre `sa-cuiudo-backend` e `sa-cuiudo-frontend`<br>4. `roles/logging.logWriter` |
| **`sa-cuiudo-scheduler@pptnc-stage.iam.gserviceaccount.com`** | Jobs Cloud Scheduler | Identidade isolada para os 2 cron jobs |

### 6.6 Configuração dos Serviços Cloud Run (`us-east1` — Request-Based Always Free)

| Parâmetro | `cuiudo-backend` | `cuiudo-frontend` |
| ----- | ----- | ----- |
| **Região** | **`us-east1`** (Tier 1 Always Free) | **`us-east1`** (Tier 1 Always Free) |
| **Autenticação de Borda** | `--allow-unauthenticated` | `--allow-unauthenticated` |
| **Service Account** | `sa-cuiudo-backend@pptnc-stage.iam.gserviceaccount.com` | `sa-cuiudo-frontend@pptnc-stage.iam.gserviceaccount.com` |
| **Porta** | `8080` | `3000` |
| **CPU / Memória** | `1 vCPU` / **`512 MiB`** | `1 vCPU` / **`512 MiB`** |
| **Escalabilidade (`min` / `max`)** | `min-instances=0` / **`max-instances=1` (OBRIGATÓRIO)** | `min-instances=0` / `max-instances=2` |
| **CPU Allocation** | **`--cpu-throttling`** *(request-based Always Free; CPU liberada durante requisições, startup e SIGTERM)* | **`--cpu-throttling`** *(request-based Always Free)* |
| **Concorrência (`concurrency`)** | `40` | `80` |
| **Startup Probe** | HTTP `GET /api/v1/health` (`timeout: 5s`, `period: 10s`, `failureThreshold: 8`) | HTTP `GET /login` (`timeout: 5s`, `period: 10s`, `failureThreshold: 5`) |

> [!WARNING]
> **Por que `max-instances=1` no `cuiudo-backend` é inegociável?**
> O SQLite é um banco em arquivo único. Múltiplas instâncias gravando simultaneamente via Litestream no mesmo bucket causariam *split-brain* e perda de dados.

### 6.7 Cloud Scheduler (`2` de `3` Jobs Grátis — Região `us-east1`, Fuso `America/Sao_Paulo`)

1. **Job `cuiudo-daily-closing`:**
   * **Cron:** `5 0 * * *` (`00:05`, timezone `America/Sao_Paulo`)
   * **Destino:** `POST https://<URL_BACKEND>/api/v1/internal/jobs/daily-closing`
   * **Header:** `X-Internal-Job-Token: <valor do secret cuiudo-scheduler-token>`
   * **Retry:** 3 tentativas com backoff exponencial.
2. **Job `cuiudo-vault-snapshot`:**
   * **Cron:** **`30 3 * * *`** (`03:30` diariamente, timezone `America/Sao_Paulo` — 1 snapshot/dia para manter operações Classe A e espaço no GCS dentro do Always Free)
   * **Destino:** `POST https://<URL_BACKEND>/api/v1/internal/jobs/vault-snapshot`
   * **Header:** `X-Internal-Job-Token: <valor do secret cuiudo-scheduler-token>`
   * **Retry:** 2 tentativas.

## 7. Pipeline de Build e Deploy (`cloudbuild.yaml`)

* Substituições padrão:
  * `_REGION`: **`us-east1`**
  * `_REPO`: `cuiudo-repo`
  * `_APP_VERSION`: **`1.0.0`**
  * `_BACKEND_SERVICE`: `cuiudo-backend`
  * `_FRONTEND_SERVICE`: `cuiudo-frontend`
* Segue as 9 etapas (build/push backend, `env-to-cloudrun.sh`, deploy backend com `max-instances=1` + `512Mi` + `--cpu-throttling` + `--set-secrets`, build/push frontend com `NEXT_PUBLIC_API_BASE_URL=/api/bff` e `NEXT_PUBLIC_AUTH_MODE=COOKIE_HTTPONLY`, deploy frontend com `BACKEND_INTERNAL_URL`, atualização de `CORS_ALLOWED_ORIGINS` no backend e `smoke-test` HTTPS).
* Estratégia de rollback: `gcloud run services update-traffic <SERVICO> --region=us-east1 --to-revisions=<REVISAO_ANTERIOR>=100`.

## 8. Disaster Recovery e Controle Preventivo de Custos

1. **Restart / Cold Start normal:** Automático via `litestream restore` no `entrypoint-backend.sh`.
2. **Recuperação via Vault:** Pausar tráfego no backend $\rightarrow$ baixar snapshot `.db` + `.db.sha256` de `gs://pptnc-stage-cuiudo-vault/snapshots/YYYY/MM/` $\rightarrow$ validar `sha256sum -c` e `PRAGMA integrity_check` $\rightarrow$ restaurar no bucket de replicação e religar o serviço.
3. **Budget Alert Preventivo:** Criar orçamento no Console GCP (`Billing > Budgets & alerts`) com teto de **`US$ 1,00`** e notificações em `50%`, `90%` e `100%` para acompanhar o consumo do Always Free Tier com tranquilidade.