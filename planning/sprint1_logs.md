# Sprint 1 — Logs de Execução (Setup Inicial)

> **Projeto:** Desafio Cuiudo  
> **Sprint:** 1 — Setup Inicial  
> **Versão de baseline mantida:** `0.1.0`  
> **Versão/tag de fechamento:** `0.1.1` / `v0.1.1` — somente após aprovação humana  
> **Status:** `IMPLEMENTAÇÃO PARCIAL — AGUARDANDO VALIDAÇÃO HUMANA`  
> **Agente Responsável pela Execução:** Programador  
> **Documento de Tasks:** `planning/sprint1_tasks.md`

---

## 1. Resumo da Execução

- **Data/Hora de Início:** `2026-12-13 12:59 -03` (estimado a partir do início desta execução no chat).
- **Data/Hora de Registro Final:** `2026-12-13 13:12 -03`.
- **Branch / Commit Inicial:** `main` / `477e500` (`Primeiro commit`).
- **Branch / Commit ao Final:** `main` / `477e500` (HEAD não alterado).
- **Commit Final / Tag:** `NÃO EXECUTADOS — aguardam Protocolo de Validação Humana e aprovação explícita`.
- **Escopo:** somente estrutura inicial, healthcheck, placeholder técnico, containers, Litestream e automação CI/CD da Sprint 1. Nenhuma funcionalidade de negócio foi implementada.

### Estado das tasks

| Task | Estado | Registro |
| :--- | :---: | :--- |
| `T1.1` | `IMPLEMENTADA` | `.gitignore` criado com regras de segredos, dados, logs, builds e IDE. |
| `T1.2` | `IMPLEMENTADA` | Estrutura `codebase/backend`, `codebase/frontend`, `infra` e `infra/scripts` criada. |
| `T1.3` | `IMPLEMENTADA` | `.env.example` e cópias locais `.env` criadas; os `.env` locais são ignorados pelo Git. |
| `T1.4` | `PARCIAL` | `pom.xml` e scripts Maven criados; wrapper é bootstrap script-only, sem o JAR oficial, e download da distribuição falhou por DNS. |
| `T1.5` | `IMPLEMENTADA` | Pacotes-base, classe principal e timezone `America/Sao_Paulo` configurados. |
| `T1.6` | `IMPLEMENTADA` | `application.yml` e Logback com Console/FileAppender, append e padrão solicitado. |
| `T1.7` | `IMPLEMENTADA` | Health endpoint SQLite, correlation ID/MDC, OpenAPI e logs de startup/erro implementados. |
| `T1.8` | `IMPLEMENTADA — EXECUÇÃO PENDENTE` | Teste MockMvc com arquivo SQLite temporário criado; não executado sem Maven disponível. |
| `T1.9` | `PARCIAL` | `package.json`, Next, Tailwind, TypeScript e dependências declaradas; instalação e `package-lock.json` pendentes por falta de rede. |
| `T1.10` | `IMPLEMENTADA` | Shadcn base, tokens, fontes e logo GECOMP configurados. |
| `T1.11` | `PARCIAL` | Pastas e página placeholder criadas; lint/build não executados porque dependências não estão instaladas. |
| `T1.12` | `IMPLEMENTADA` | Configuração Litestream e entrypoint com caminhos desabilitado/habilitado criados e executáveis. |
| `T1.13` | `IMPLEMENTADA — BUILD PENDENTE` | Dockerfiles multi-stage de backend e frontend criados; build não verificável sem Docker. |
| `T1.14` | `IMPLEMENTADA — RUNTIME PENDENTE` | Compose com os dois serviços, healthcheck, volumes, rede e dependência `service_healthy` criado. |
| `T1.15` | `IMPLEMENTADA` | Conversor env→YAML criado, testado e bloqueando as três chaves sensíveis. |
| `T1.16` | `IMPLEMENTADA — NÃO EXECUTADA` | Bootstrap GCP idempotente/documentado criado; não foi executado, conforme escopo da sprint. |
| `T1.17` | `IMPLEMENTADA — DEPLOY NÃO EXECUTADO` | Cloud Build com nove etapas, projeto/região/SA configurados; nenhum deploy foi disparado. |

---

## 2. Registro Cronológico de Ações

| Data/Hora (-03) | Task ID | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| :--- | :---: | :--- | :--- | :---: |
| `2026-12-13 12:59–13:10` | `Preparação` | Inspecionados `project.md`, especificações obrigatórias, planejamento, estado inicial da branch e commit. Preservados arquivos e histórico existentes. | Nenhum arquivo alterado nesta etapa. | `OK` |
| `2026-12-13 12:59–13:10` | `T1.1–T1.3` | Criado `.gitignore`; criada estrutura do monorepo; gerados exemplos de ambiente e cópias locais para execução. | `.gitignore`, `codebase/backend/.env.example`, `codebase/backend/.env`, `codebase/frontend/.env.example`, `codebase/frontend/.env`. | `OK` |
| `2026-12-13 12:59–13:10` | `T1.4–T1.8` | Criados POM Java 21/Spring Boot, bootstrap Maven script-only, pacotes e classe principal, configuração, Logback, filtro de correlação, OpenAPI, healthcheck e teste SQLite temporário. | `codebase/backend/pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `src/main/**`, `src/test/**`. | `PARCIAL` |
| `2026-12-13 12:59–13:10` | `T1.9–T1.11` | Criados scaffold Next/React/TypeScript/Tailwind, Shadcn button/card/badge, fontes, tokens e página placeholder com logo. | `codebase/frontend/package.json`, configs, `src/**`, `public/images/logo-gecomp.jpg`. | `PARCIAL` |
| `2026-12-13 12:59–13:10` | `T1.12–T1.14` | Criados Litestream, entrypoint, Dockerfiles, `.dockerignore`, cópias de suporte ao contexto Docker e Compose. Scripts marcados executáveis. | `infra/litestream.yml`, `infra/entrypoint-backend.sh`, `codebase/backend/Dockerfile`, `codebase/backend/.docker/**`, `codebase/frontend/Dockerfile`, `.dockerignore`, `docker-compose.yml`. | `IMPLEMENTADO; RUNTIME PENDENTE` |
| `2026-12-13 12:59–13:10` | `T1.15–T1.17` | Criados conversor env-to-Cloud-Run, bootstrap GCP (sem execução) e Cloud Build com nove etapas. | `infra/scripts/env-to-cloudrun.sh`, `infra/scripts/gcp-bootstrap.sh`, `cloudbuild.yaml`. | `OK; CLOUD NÃO EXECUTADO` |
| `2026-12-13 13:12 -03` | `Fechamento` | Executadas verificações estáticas, conferência do escopo e rastreabilidade Git; atualizados checkboxes/notas das tasks e este log. | `planning/sprint1_tasks.md`, `planning/sprint1_logs.md`. | `OK` |

---

## 3. Comandos de Build e Testes Executados

### 3.1 Validações estáticas — aprovadas

- `bash -n infra/scripts/env-to-cloudrun.sh` — `PASS`.
- `bash -n infra/scripts/gcp-bootstrap.sh` — `PASS`.
- `sh -n infra/entrypoint-backend.sh` — `PASS`.
- `sh -n codebase/backend/mvnw` — `PASS`.
- `sh -n codebase/backend/.docker/entrypoint-backend.sh` — `PASS`.
- Parse XML de `pom.xml` e `logback-spring.xml` — `PASS`.
- Parse JSON de `package.json`, `tsconfig.json`, `components.json` e `.eslintrc.json` — `PASS`.
- Parse YAML de `docker-compose.yml`, `cloudbuild.yaml`, `application.yml` e `infra/litestream.yml` — `PASS`.
- Validação da estrutura `cloudbuild.yaml` — exatamente nove etapas (`PASS`).
- `git check-ignore -v codebase/backend/.env codebase/frontend/.env` — ambos ignorados por `.gitignore` (`PASS`).
- `git ls-files '*.env' '*.db' '*.db-wal' '*.db-shm' '*.log'` — resultado vazio; nenhum desses artefatos está rastreado (`PASS`).
- SHA-256 da logo original e da cópia frontend — hashes idênticos (`fdb853dcb8c015c3591862847bcb5d01aa0afc055928be47b5b7672cf1d75d59`, `PASS`).
- Inspeção dos mapeamentos Spring — somente `GET /api/v1/health`; nenhum endpoint de negócio foi criado (`PASS`).

### 3.2 Testes de script — aprovados

- `./infra/scripts/env-to-cloudrun.sh codebase/backend/.env.example /tmp/cuiudo-test-env.yaml` — `PASS`; as chaves `JWT_SECRET`, `ADMIN_DEFAULT_PASSWORD` e `INTERNAL_SCHEDULER_TOKEN` não aparecem no YAML.
- `./infra/scripts/env-to-cloudrun.sh codebase/frontend/.env.example /tmp/cuiudo-test-frontend.yaml BACKEND_INTERNAL_URL=https://api.example.test` — `PASS`; override presente uma única vez e com valor esperado.
- Arquivos temporários de teste removidos de `/tmp`.

### 3.3 Builds/testes bloqueados por limitações do ambiente

- `./codebase/backend/mvnw -v` — **BLOQUEADO**. O script tentou baixar Apache Maven `3.9.16`, mas `curl` falhou com `Could not resolve host: dlcdn.apache.org` (DNS/rede indisponível). Portanto, `./mvnw test` não foi executado.
- `cd codebase/frontend && npm run lint` — **BLOQUEADO** (`eslint: not found`), pois `node_modules` não foi instalado.
- `cd codebase/frontend && npm run build` — **BLOQUEADO** (`next: not found`), pela mesma ausência de dependências.
- `docker compose up --build -d` — **BLOQUEADO** (`docker: command not found`). Não foi possível construir/iniciar containers, testar endpoints reais, verificar volumes nem graceful shutdown.
- O ambiente tinha Java 21, Node `v22.16.0` e npm `10.9.2`; não tinha Maven nem Docker/Podman. A rede/DNS para baixar dependências estava indisponível.
- `package-lock.json` não foi gerado. O Dockerfile do frontend usa `npm ci` quando o lock existir e fallback `npm install` para o scaffold sem lock; para builds reprodutíveis, gerar e versionar o lockfile antes da aprovação.
- Nenhum comando GCP, Cloud Build, Cloud Run ou deploy foi executado.

---

## 4. Incidentes, Dúvidas e Decisões Alinhadas com as Especificações

1. **Versão do Cloud Build divergente:** a especificação geral de infraestrutura sugere `_APP_VERSION: 0.1.10`, enquanto `sprint1_tasks.md` define baseline `0.1.0` e versão final `0.1.1` somente no fechamento pós-aprovação. Foi mantida `0.1.0` em POM, `package.json` e `_APP_VERSION`; a promoção para `0.1.1` permanece pendente.
2. **Smoke test `/login` fora do escopo:** a referência geral de pipeline cita `/login`, mas a Sprint 1 exclui a tela de login até a Sprint 3. O smoke test do Cloud Build foi ajustado para verificar `/`, que nesta sprint é exclusivamente a página placeholder de setup; `/login` não foi criado.
3. **Retenção do bucket Litestream:** existe menção ampla a retenção de 30 dias para os buckets, mas a especificação detalhada determina retenção Litestream de `168h` e exige que os segmentos WAL expirados possam ser removidos. Assim, a retenção rígida de 30 dias foi aplicada somente ao bucket Vault; o bucket de replicação SQLite recebe versionamento, acesso uniforme e prevenção de acesso público, sem retenção rígida.
4. **Contexto Docker do backend:** o Compose usa `./codebase/backend` como build context, então o Dockerfile não consegue copiar diretamente os arquivos que vivem em `infra/`. Para manter os arquivos canônicos nos caminhos especificados e preservar o contexto solicitado, foram criadas cópias sincronizadas em `codebase/backend/.docker/`; o Dockerfile copia essas cópias para a imagem.
5. **Maven Wrapper:** sem acesso de rede não foi possível obter o `maven-wrapper.jar`. Foram criados `mvnw`/`mvnw.cmd` de bootstrap script-only apontando para Apache Maven `3.9.16`; isso não equivale a validar a distribuição oficial completa do Maven Wrapper e permanece como pendência de T1.4.
6. **Dependências frontend:** sem acesso ao registry npm não foi possível instalar dependências nem gerar `package-lock.json`. A configuração está presente, mas T1.9 e T1.11 permanecem parciais até instalação, lockfile, lint e build.
7. **Bootstrap GCP:** script criado, mas deliberadamente não executado nesta sprint, conforme limite explícito da T1.16.

---

## 5. Registro de Validação Humana

| Item de Validação (`sprint1_tasks.md` Seção 3) | Estado observado pelo agente | Observações |
| :--- | :---: | :--- |
| 1. `.gitignore` e ausência de `.env`/`.db`/`.log` no Git | `PASS ESTÁTICO` | `.env` locais ignorados; consulta `git ls-files` vazia. Humano deve repetir a conferência no próprio ambiente. |
| 2. `docker compose up --build -d` (2 containers healthy) | `PENDENTE` | Docker não está instalado neste ambiente. |
| 3. `GET /api/v1/health`, Swagger UI, `/app/logs` e `/data` | `PENDENTE` | Sem containers em execução, endpoints e volumes não foram verificados. |
| 4. Frontend em `http://localhost:3000` com logo GECOMP | `PENDENTE` | Página e asset existem; não foi possível executar build/servidor ou verificar console/browser. |
| 5. Graceful shutdown com `docker compose down` | `PENDENTE` | Requer execução de containers. |
| 6. Teste local do `env-to-cloudrun.sh` (sem segredos) | `PASS PELO AGENTE` | Teste repetido pelo agente; o humano deve repetir o comando solicitado e remover o arquivo temporário. |
| 7. Commit, tag `v0.1.1` e `push` executados | `NÃO EXECUTADOS` | Proibidos até conclusão do protocolo e aprovação humana explícita. |

**Aprovação Humana:** `[ ] Aguardando execução integral do Protocolo e aprovação para avançar à Sprint 2.`

**Próximo passo obrigatório:** executar integralmente a Seção 3 de `planning/sprint1_tasks.md`. Resolver previamente T1.4, T1.9 e T1.11 (Maven Wrapper, `npm install`/`package-lock.json`, lint/build), e só então aprovar o fechamento. Não atualizar versões, commitar, criar tag ou fazer push antes dessa aprovação.
