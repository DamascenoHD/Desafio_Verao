# Sprint 10 — Produção, Segurança, Mobile Drawer e Deploy Always Free GCP (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** **`1.0.0`** (anterior `0.1.10` $\rightarrow$ tag **`v1.0.0`**)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/infra-devops-details.md` *(versão atualizada para Always Free Tier em `us-east1`)*  
> - `especification/architecture-details.md` (Seções 3, 4.1, 4.2, 4.3, 5 e 7.5 — Cookies `HttpOnly`, CSRF, Vault `VACUUM INTO` + `SHA-256`)  
> - `especification/layout-details.md` (Seção 2.2 — Menu Mobile Drawer `Sheet`)  
> - `planning/sprint9_5_logs.md` (estado consolidado após a Sprint 9.5)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Realizar o **hardening completo de produção** do Desafio Cuiudo e publicar a versão **`1.0.0`** no Google Cloud Platform (`pptnc-stage`) configurada integralmente para operar dentro do **GCP Always Free Tier (custo zero)** na região **`us-east1`**, entregando:
  1. **Autenticação via Cookies `HttpOnly` + Proxy BFF Same-Origin (`/api/bff/*`) + Proteção CSRF** (`X-Requested-With` + validação de `Origin`), eliminando uso de `localStorage` em produção.
  2. **Vault de Integridade Imutável no GCS (`POST /api/v1/internal/jobs/vault-snapshot`)** com `VACUUM INTO`, `PRAGMA integrity_check`, `SHA-256` e upload somente-criação (`roles/storage.objectCreator`).
  3. **Menu Mobile Drawer (`Sheet`)** no `AppHeader` para navegação confortável em smartphones (`< 768px`).
  4. **Otimizações Always Free Tier (`us-east1`):** Cloud Run request-based (`--cpu-throttling`, `min-instances=0`, `512 MiB`), imagem backend Alpine enxuta + Artifact Registry Cleanup Policy (`keepCount: 1` para ficar abaixo de `0,5 GB`), Litestream calibrado (`sync-interval: 5s`), Vault 1x/dia (`14d` retention), polling SWR de `60s` pausado em abas ocultas e Budget Alert de `US$ 1,00`.
  5. **Provisionamento GCP + Deploy via Cloud Build (`cloudbuild.yaml`) + Validação em Produção HTTPS.**
* **Entregável:** Aplicação **Desafio Cuiudo v1.0.0** no ar em HTTPS no Cloud Run (`us-east1`), segura, responsiva (desktop + mobile), com persistência SQLite via Litestream, Vault imutável e fechamento diário automatizado via Cloud Scheduler — tudo calibrado dentro das cotas gratuitas do GCP.

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Autenticação via Cookies `HttpOnly` e Proteção CSRF no Backend (`./codebase/backend`)

- [ ] **T10.1 — Implementar emissão, leitura e remoção de Cookie `HttpOnly` no backend:**
  - Ler propriedades configuráveis em `application.yml`:
    - `app.auth.transport-mode: ${AUTH_TRANSPORT_MODE:BEARER}` (`BEARER` ou `COOKIE_HTTPONLY`)
    - `app.auth.cookie-name: ${AUTH_COOKIE_NAME:cuiudo_access_token}`
    - `app.auth.cookie-secure: ${AUTH_COOKIE_SECURE:false}`
    - `app.auth.cookie-same-site: ${AUTH_COOKIE_SAMESITE:Lax}`
  - Criar utilitário `security/AuthCookieManager.java` usando `ResponseCookie`:
    - `createAuthCookie(String jwt, long maxAgeSeconds)`: `httpOnly(true)`, `secure(cookieSecure)`, `sameSite(cookieSameSite)`, `path("/")`, `maxAge(maxAgeSeconds)`.
    - `createLogoutCookie()`: mesmo nome/path/flags com `maxAge(0)` e valor vazio `""`.
  - Atualizar `AuthController`:
    - **`POST /api/v1/auth/login`:** quando `transportMode == COOKIE_HTTPONLY`, adicionar header `Set-Cookie` via `HttpServletResponse` e retornar `LoginResponse(null, usuario)` (sem expor o JWT no JSON para impedir armazenamento indevido em `localStorage`); manter o comportamento atual (`token` no body) quando `transportMode == BEARER`.
    - **`POST /api/v1/auth/logout`:** quando `transportMode == COOKIE_HTTPONLY`, emitir `Set-Cookie` com `Max-Age=0` para encerrar a sessão no navegador.
  - Atualizar `JwtAuthenticationFilter.resolveToken(HttpServletRequest)`:
    - Quando `transportMode == COOKIE_HTTPONLY`: ler o JWT do cookie `AUTH_COOKIE_NAME` (com fallback opcional para `Authorization: Bearer` apenas se não houver cookie, facilitando Swagger/testes quando desejado, ou estritamente cookie em `prod` — preferir ler cookie primeiro e só aceitar `Bearer` se `transportMode == BEARER` para máximo rigor de segurança!).

- [ ] **T10.2 — Implementar proteção CSRF (`security/CsrfHeaderAndOriginFilter.java`) para modo `COOKIE_HTTPONLY`:**
  - Ativo automaticamente quando `AUTH_TRANSPORT_MODE=COOKIE_HTTPONLY`.
  - Para requisições mutáveis (`POST`, `PUT`, `PATCH`, `DELETE`) em `/api/v1/**` (exceto `/api/v1/internal/**`, que exige `X-Internal-Job-Token`):
    1. Exigir header `X-Requested-With` com valor exato `"CuiudoWeb"` (se ausente ou diferente $\rightarrow$ HTTP `403 Forbidden` com `ApiErrorResponse`, `erro = "CSRF_BLOQUEADO"`, mensagem `"Requisição bloqueada pela proteção de segurança (CSRF)."`).
    2. Se o header `Origin` estiver presente na requisição, validar se pertence à lista configurada em `CORS_ALLOWED_ORIGINS` (se não pertencer $\rightarrow$ HTTP `403 Forbidden`).
  - Registrar o filtro na cadeia `SecurityConfig` antes de `UsernamePasswordAuthenticationFilter`.

---

### Bloco B — Proxy BFF Same-Origin (`/api/bff/*`), Cliente `COOKIE_HTTPONLY` e Otimização de Polling no Frontend

- [ ] **T10.3 — Criar Route Handler Proxy BFF (`src/app/api/bff/[...path]/route.ts`):**
  - Implementar handlers `GET`, `POST`, `PUT`, `PATCH` e `DELETE` no Next.js App Router:
    - Ler `const backendBaseUrl = process.env.BACKEND_INTERNAL_URL || 'http://localhost:8080'`.
    - Montar URL de destino preservando path e query string: `${backendBaseUrl}/api/v1/${path.join('/')}${request.nextUrl.search}`.
    - **Segurança:** rejeitar segmentos `..` ou caminhos fora do esperado (`400`).
    - Encaminhar headers essenciais do cliente para o backend: `cookie`, `content-type`, `x-requested-with`, `x-correlation-id`, `authorization` (se existir) e `origin` (quando aplicável).
    - Executar `fetch(targetUrl, { method, headers, body, cache: 'no-store' })`.
    - Construir `NextResponse` com o mesmo `status`, `content-type`, `x-correlation-id` e **propagar integralmente todos os headers `Set-Cookie`** retornados pelo backend usando `backendResponse.headers.getSetCookie()` (evitando bug clássico de concatenação de múltiplos cookies).
    - Em caso de falha de conexão com o backend, retornar HTTP `502` no formato `ApiErrorResponse` em PT-BR (`"Serviço temporariamente indisponível. Tente novamente em instantes."`).

- [ ] **T10.4 — Atualizar `src/lib/api-client.ts`, `src/contexts/AuthContext.tsx` e otimizar polling SWR na Home:**
  - **`api-client.ts`:**
    - Ler `const AUTH_MODE = process.env.NEXT_PUBLIC_AUTH_MODE ?? 'BEARER'`.
    - Enviar `credentials: 'include'` em todas as chamadas `fetch` (essencial para Cookies `HttpOnly`).
    - Enviar sempre `X-Requested-With: CuiudoWeb`.
    - Quando `AUTH_MODE === 'COOKIE_HTTPONLY'`: **não** ler nem gravar `localStorage` e **não** enviar header `Authorization: Bearer`.
  - **`AuthContext.tsx`:**
    - Quando `AUTH_MODE === 'COOKIE_HTTPONLY'`:
      - No bootstrap (`useEffect`), consultar diretamente `GET /api/bff/auth/me` para verificar se existe cookie de sessão válido; se `200`, hidratar `user`; se `401`, definir `user = null`.
      - No `login(username, password)`: chamar `apiClient.auth.login(...)` (o navegador grava o cookie `HttpOnly` automaticamente) e hidratar `user` com `response.usuario`, sem tocar em `localStorage`.
      - No `logout()`: chamar `POST /api/bff/auth/logout` (limpando o cookie no servidor), zerar `user` e redirecionar para `/login`.
  - **Otimização Always Free na Home (`src/app/(authenticated)/page.tsx`):**
    - Ajustar opções do `useSWR` do dashboard para:
      - `refreshInterval: 60000` *(reduz em 4x as chamadas ao Cloud Run em comparação a 15s)*
      - `refreshWhenHidden: false` *(pausa o polling quando o aluno muda de aba ou bloqueia o celular)*
      - `refreshWhenOffline: false`
      - Manter `revalidateOnFocus: true` (atualiza imediatamente quando o aluno volta para a aba) e `mutate()` imediato ao iniciar/finalizar estudo.

---

### Bloco C — Vault de Integridade Imutável no GCS (`POST /api/v1/internal/jobs/vault-snapshot`)

- [ ] **T10.5 — Adicionar SDK GCS no `pom.xml` e implementar `service/VaultSnapshotService.java`:**
  - Adicionar `com.google.cloud:google-cloud-storage` (gerenciado via BOM `com.google.cloud:libraries-bom` estável compatível com Java 21) em `codebase/backend/pom.xml`.
  - Criar `service/VaultSnapshotService.java`:
    - Ler `${VAULT_ENABLED:false}`, `${VAULT_GCS_BUCKET:}`, `${APP_TEMP_DIR:/app/tmp}`, `${GCP_PROJECT_ID:pptnc-stage}`.
    - Proteger execução com lock (`ReentrantLock`) para não gerar dois snapshots simultâneos.
    - Fluxo determinístico:
      1. Garantir que `${APP_TEMP_DIR}` exista.
      2. Gerar nome único UTC: `cuiudo-vault-YYYYMMDD-HHMMSSZ.db` (e caminho lógico GCS `snapshots/YYYY/MM/cuiudo-vault-YYYYMMDD-HHMMSSZ.db`).
      3. Executar **`VACUUM INTO '<tempFilePath>'`** via `JdbcTemplate` (cria cópia 100% consistente mesmo sob escrita WAL concorrente).
      4. Abrir conexão JDBC somente-leitura isolada sobre `<tempFilePath>` e executar **`PRAGMA integrity_check;`**; se o resultado não for `"ok"`, apagar o temporário, logar `ERROR` e lançar exceção (abortando upload de arquivo corrompido!).
      5. Calcular hash **`SHA-256`** em hexadecimal do arquivo `.db` (usando `MessageDigest.getInstance("SHA-256")` em streaming com buffer `8192` bytes para manter baixo uso de RAM nos `512 MiB`).
      6. Se `VAULT_ENABLED == true`:
         - Validar que `VAULT_GCS_BUCKET` não está vazio.
         - Criar cliente GCS (`StorageOptions.newBuilder().setProjectId(gcpProjectId).build().getService()` — usa automaticamente a Service Account `sa-cuiudo-backend` no Cloud Run ou ADC local).
         - Fazer upload do `.db` (`application/vnd.sqlite3`) e do `.db.sha256` (`text/plain`, conteúdo `"<sha256>  <filename>\n"`) usando `Storage.BlobWriteOption.doesNotExist()` (garantia adicional de imutabilidade compatível com `roles/storage.objectCreator`).
      7. Se `VAULT_ENABLED == false` (ambiente local): registrar log `INFO` confirmando integridade `ok` e `SHA-256` calculado (sem chamar GCS).
      8. Em bloco `finally`: apagar obrigatoriamente o arquivo temporário `<tempFilePath>` do disco do container (`/app/tmp`).
    - Retornar `VaultSnapshotJobResponse(objectPath, sha256, "ok")`.
  - Conectar `POST /api/v1/internal/jobs/vault-snapshot` em `InternalJobController.java` (mantendo proteção obrigatória por `X-Internal-Job-Token`).

---

### Bloco D — Menu Mobile Drawer (`Sheet`) no Frontend

- [ ] **T10.6 — Instalar Shadcn `Sheet` e implementar Menu Hambúrguer Mobile em `src/components/layout/AppHeader.tsx`:**
  - Instalar/criar `src/components/ui/sheet.tsx` (Radix Dialog + Tailwind).
  - Atualizar `AppHeader.tsx` conforme `layout-details.md` Seção 2.2:
    - Manter barra desktop intacta em `md:flex` (`>= 768px`).
    - Em `< 768px` (`md:hidden`):
      - Ocultar os links de navegação horizontais e o bloco de nome completo.
      - Exibir botão ícone hambúrguer (`Menu`, `aria-label="Abrir menu de navegação"`, área clicável `44x44px`) à direita.
      - Ao clicar, abrir `Sheet` lateral esquerdo (`side="left"`, `w-72 bg-white`) contendo:
        - Topo: `logo-gecomp.jpg` (`32x32px`) + `"Desafio Cuiudo"`.
        - Bloco do usuário: `user.nomeExibicao` + badge (`Master` / `Ativo` / `Eliminado`).
        - Lista vertical de links (com destaque visual na rota ativa e fechamento automático do drawer ao clicar):
          - **`Início`** (`/`) — sempre visível.
          - **`Usuários`** (`/admin/usuarios`), **`Conteúdos`** (`/admin/conteudos`), **`Gerenciar Horas`** (`/admin/horas`) — **somente se `user.perfil === 'MASTER'`**.
        - Rodapé do drawer: divisor + botão largura total **`Sair`** (`variant="outline"`, ícone `LogOut`) chamando `logout()`.
  - Garantir que todas as telas (`/login`, `/cadastro`, `/`, `/admin/*`) e os 3 cards da Sprint 9.5 funcionem sem overflow horizontal em largura mobile (`375px` — iPhone SE / Android padrão).

---

### Bloco E — Otimização Always Free Tier (`us-east1`), Dockerfiles, Litestream e Scripts GCP

- [ ] **T10.7 — Otimizar `codebase/backend/Dockerfile`, `infra/entrypoint-backend.sh` e `infra/litestream.yml` para Always Free Tier:**
  - **`codebase/backend/Dockerfile`:**
    - Usar runtime **`eclipse-temurin:21-jre-alpine`** (instalando `curl`, `ca-certificates`, `tzdata`, `sqlite`, `bash` via `apk --no-cache`) para manter a imagem backend compacta (~180 MB) e caber com folga junto com o frontend no limite grátis de **`0,5 GB`** do Artifact Registry.
    - *(Atenção: validar nos testes com `docker compose up --build` que o driver `org.xerial:sqlite-jdbc` abre e grava corretamente no Alpine/musl; caso falhe em alguma arquitetura específica, documentar no log e ajustar o pacote compatível `gcompat`/`libstdc++` antes de recorrer à imagem Debian).*
  - **`infra/entrypoint-backend.sh`:**
    - Configurar `JAVA_OPTS="${JAVA_OPTS:--XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -Duser.timezone=America/Sao_Paulo}"` (otimizado para rodar com estabilidade em `512 MiB` RAM).
  - **`infra/litestream.yml`:**
    - Atualizar para os parâmetros calibrados do Always Free:
      - `sync-interval: 5s`
      - `snapshot-interval: 24h`
      - `retention: 72h`
      - `validation-interval: 24h`

- [ ] **T10.8 — Atualizar `infra/scripts/gcp-bootstrap.sh` e `cloudbuild.yaml` para `us-east1` Always Free Tier:**
  - **`infra/scripts/gcp-bootstrap.sh`:**
    - Atualizar `REGION="us-east1"` em todo o script.
    - Criar Artifact Registry `cuiudo-repo` em `us-east1` e aplicar **Cleanup Policy** (`gcloud artifacts repositories set-cleanup-policies cuiudo-repo --location=us-east1 --policy=...`) mantendo **`keepCount: 1`** (ou `2`) para manter o consumo abaixo de **`0,5 GB`**.
    - Criar buckets `pptnc-stage-cuiudo-sqlite-repl` (sem versionamento) e `pptnc-stage-cuiudo-vault` (`--versioning`, `--retention-period=14d` + lifecycle para limpar versões não-correntes após 30 dias), ambos em **`us-east1`**, `STANDARD`, com `--uniform-bucket-level-access` e `--public-access-prevention`.
    - Criar as 4 Service Accounts dedicadas com IAM de menor privilégio conforme `infra-devops-details.md` Seção 6.5.
    - Criar/validar os 3 secrets no Secret Manager (`cuiudo-jwt-secret`, `cuiudo-admin-password`, `cuiudo-scheduler-token`).
    - Incluir comandos prontos e idempotentes para criar/atualizar os **2 jobs do Cloud Scheduler** em `us-east1` (após obter a URL do backend):
      1. `cuiudo-daily-closing`: cron `5 0 * * *`, timezone `America/Sao_Paulo`.
      2. `cuiudo-vault-snapshot`: cron `30 3 * * *`, timezone `America/Sao_Paulo`.
  - **`cloudbuild.yaml`:**
    - Atualizar `_REGION: us-east1` e `_APP_VERSION: 1.0.0`.
    - Publicar apenas a tag `${_APP_VERSION}` (evitando multiplicar digests no Artifact Registry).
    - `cuiudo-backend`: `--region=${_REGION}`, `--cpu=1`, `--memory=512Mi`, **`--cpu-throttling`**, `--min-instances=0`, **`--max-instances=1`**, `--concurrency=40`, `--set-secrets=...`, `LITESTREAM_ENABLED=true`, `VAULT_ENABLED=true`, `AUTH_TRANSPORT_MODE=COOKIE_HTTPONLY`, `AUTH_COOKIE_SECURE=true`.
    - `cuiudo-frontend`: `--region=${_REGION}`, `--cpu=1`, `--memory=512Mi`, **`--cpu-throttling`**, `--min-instances=0`, `--max-instances=2`, `--concurrency=80`, build-args `NEXT_PUBLIC_API_BASE_URL=/api/bff` e `NEXT_PUBLIC_AUTH_MODE=COOKIE_HTTPONLY`, env `BACKEND_INTERNAL_URL=<URL real do backend>`.
    - Atualizar `CORS_ALLOWED_ORIGINS` no `cuiudo-backend` com a URL real publicada do `cuiudo-frontend` e rodar smoke-test HTTPS.

---

### Bloco F — Testes Automatizados e Pré-Validação Local (100% Gratuita)

- [ ] **T10.9 — Criar testes automatizados de Cookies `HttpOnly`, CSRF e Vault Snapshot:**
  - **`CookieAuthAndCsrfIntegrationTest` (`@SpringBootTest` + `MockMvc` com `AUTH_TRANSPORT_MODE=COOKIE_HTTPONLY`):**
    1. `POST /api/v1/auth/login` com header `X-Requested-With: CuiudoWeb` retorna `200`, emite `Set-Cookie` contendo `cuiudo_access_token=...`, `HttpOnly`, `SameSite=Lax`, e `token` nulo no JSON.
    2. `GET /api/v1/auth/me` enviando apenas o cookie (sem `Authorization` header) retorna `200` com dados do usuário.
    3. `POST /api/v1/studies/start` enviando cookie **sem** header `X-Requested-With` retorna **`403 Forbidden`** (`CSRF_BLOQUEADO`).
    4. `POST /api/v1/studies/start` enviando cookie + `X-Requested-With: CuiudoWeb` + `Origin: https://site-malicioso.com` retorna **`403 Forbidden`**.
    5. `POST /api/v1/auth/logout` com `X-Requested-With: CuiudoWeb` retorna `Set-Cookie` com `Max-Age=0`.
  - **`VaultSnapshotIntegrationTest` (`@SpringBootTest` + `MockMvc` com `VAULT_ENABLED=false`):**
    1. `POST /api/v1/internal/jobs/vault-snapshot` sem header `X-Internal-Job-Token` retorna `401`.
    2. Com token válido retorna `200` com `integridade: "ok"`, `sha256` de 64 caracteres hexadecimais, nome do arquivo válido e confirma que o arquivo temporário em `APP_TEMP_DIR` foi removido após a execução.
  - Executar `./mvnw test` em `./codebase/backend` garantindo **100% de aprovação de toda a suíte das Sprints 1 a 10**.

- [ ] **T10.10 — Validar modo Produção (`COOKIE_HTTPONLY` + Proxy BFF + Alpine + Mobile Drawer) localmente via Docker Compose:**
  - Configurar temporariamente no `.env` local:
    - Backend: `AUTH_TRANSPORT_MODE=COOKIE_HTTPONLY`, `AUTH_COOKIE_SECURE=false`, `VAULT_ENABLED=false`
    - Frontend: `NEXT_PUBLIC_API_BASE_URL=/api/bff`, `NEXT_PUBLIC_AUTH_MODE=COOKIE_HTTPONLY`, `BACKEND_INTERNAL_URL=http://backend:8080`
  - Executar `docker compose up --build -d` e verificar:
    - Imagem backend Alpine roda SQLite + Flyway sem erros.
    - Login/navegação/estudo/logout funcionam via `/api/bff/*` com cookie `HttpOnly` e **`localStorage` completamente vazio**.
    - `POST /api/v1/internal/jobs/vault-snapshot` retorna `integridade: "ok"` e `sha256`.
    - Menu Mobile Drawer funciona em viewport `375px`.

---

### Bloco G — Provisionamento GCP Always Free (`us-east1`) e Deploy em Produção (`v1.0.0`)

> **Importante (Regra 9):** Antes de executar qualquer comando que crie recursos na nuvem (`gcp-bootstrap.sh` e `gcloud builds submit`), o Programador deve confirmar com o humano que a conta GCP `pptnc-stage` está autenticada (`gcloud config get-value project`), que o faturamento está ativo com **Budget Alert (`US$ 1,00`)** e que o humano autoriza o disparo do deploy.

- [ ] **T10.11 — Executar provisionamento GCP (`infra/scripts/gcp-bootstrap.sh`) em `us-east1`:**
  - Habilitar APIs, criar Artifact Registry com Cleanup Policy (`keepCount: 1`), criar buckets `pptnc-stage-cuiudo-sqlite-repl` e `pptnc-stage-cuiudo-vault` em `us-east1`, criar Service Accounts/IAM e popular os 3 secrets no Secret Manager (`cuiudo-jwt-secret`, `cuiudo-admin-password`, `cuiudo-scheduler-token`).
  - Conferir que todos os recursos estão na região **`us-east1`** e confirmar com o humano a criação do **Budget Alert (`US$ 1,00`)** no console GCP.

- [ ] **T10.12 — Executar Deploy via Cloud Build (`cloudbuild.yaml`) e criar os 2 Jobs do Cloud Scheduler:**
  - Atualizar versão para **`1.0.0`** nos manifests (`pom.xml`, `package.json`, `cloudbuild.yaml`).
  - Disparar deploy via `gcloud builds submit --config=cloudbuild.yaml --substitutions=_APP_VERSION=1.0.0 .`.
  - Criar os 2 jobs do Cloud Scheduler em `us-east1` (`cuiudo-daily-closing` e `cuiudo-vault-snapshot`) apontando para a URL HTTPS real de `cuiudo-backend` com o header `X-Internal-Job-Token`.

---

## 3. Protocolo de Validação Humana em Produção (Go-Live `v1.0.0`)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Validação de Segurança em Produção (HTTPS + Cookies `HttpOnly`):**
   - Acessar a URL HTTPS pública do `cuiudo-frontend` (`https://cuiudo-frontend-...-ue.a.run.app`).
   - Fazer login com `admin` (usando a senha cadastrada no Secret Manager).
   - Abrir o DevTools do navegador:
     - Em **Application > Local Storage**: confirmar que **não existe nenhum token JWT salvo**.
     - Em **Application > Cookies**: confirmar a presença do cookie `cuiudo_access_token` marcado como **`HttpOnly`**, **`Secure`** e **`SameSite=Lax`**.
     - Em **Network**: confirmar que todas as chamadas vão para `/api/bff/...` (mesmo domínio) com o header `X-Requested-With: CuiudoWeb`.
2. **Validação Mobile (Smartphone ou DevTools `375px`):**
   - Acessar pelo celular (ou emulador mobile do DevTools).
   - Abrir o **Menu Mobile Drawer** (botão hambúrguer), validar os links visíveis para `MASTER` e depois testar com uma conta `STUDENT` confirmando que os links administrativos não aparecem no Drawer.
   - Validar rolagem e legibilidade da Home, calendário e das 3 novas tabelas (`Cuiudos que já bateram a meta de hoje`, `Banco de horas por cuiudo`, `Cuiudos fracotes`).
3. **Validação de Persistência Real (Litestream + Restart do Container):**
   - Cadastrar um aluno ou criar um conteúdo em produção e confirmar que aparece na interface.
   - Forçar o reinício de revisão (ou aguardar scale-to-zero e acessar novamente) e confirmar que todos os dados permanecem intactos (restaurados do bucket `pptnc-stage-cuiudo-sqlite-repl`).
4. **Validação dos Jobs de Produção (Cloud Scheduler + Vault Imutável):**
   - Disparar manualmente o job **`cuiudo-vault-snapshot`** pelo Cloud Scheduler (ou `curl` com `X-Internal-Job-Token`) e confirmar no bucket `gs://pptnc-stage-cuiudo-vault/snapshots/YYYY/MM/` que os arquivos `.db` e `.db.sha256` foram gravados com sucesso.
   - Disparar manualmente o job **`cuiudo-daily-closing`** e confirmar retorno HTTP `200` nos logs do Cloud Run.
5. **Conferência Final do Always Free Tier:**
   - Confirmar no Console GCP que:
     - Ambos os serviços Cloud Run estão em **`us-east1`**, `min-instances=0`, `512 MiB`, CPU alocada somente durante requisições (`--cpu-throttling`) e `cuiudo-backend` com **`max-instances=1`**.
     - Ambos os buckets GCS estão em **`us-east1`** (Standard).
     - Artifact Registry `cuiudo-repo` está em **`us-east1`** com tamanho `< 500 MB` e política de limpeza ativa.
     - **Budget Alert (`US$ 1,00`)** está ativo no menu Billing.

---

## 4. Fechamento da Sprint e Release Oficial (`v1.0.0`)

1. Confirmar versão **`1.0.0`** sincronizada em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint10_logs.md` (incluindo URLs públicas de produção sem expor segredos).
3. Executar commit, tag anotada oficial e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-10): hardening producao HttpOnly, Vault GCS, Mobile Drawer e deploy Always Free GCP (v1.0.0)"
   git tag -a v1.0.0 -m "Sprint 10 concluída e validada - Release Oficial Desafio Cuiudo v1.0.0"
   git push origin main --follow-tags
   ```