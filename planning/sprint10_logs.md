# Sprint 10 — Logs de Execução (Produção, Segurança, Mobile Drawer e Deploy Always Free GCP)

> **Projeto:** Desafio Cuiudo
>
> **Versão Alvo:** **`1.0.0`**
>
> **Status da Sprint:** `EM_ANDAMENTO` — implementação parcial registrada; Drawer integrado ao `AppHeader`, mas validação mobile/Docker, testes de backend e etapas GCP ainda pendentes.
>
> **Agente Executor:** Programador

## 1. Registro Cronológico de Ações

> Data de registro: `2026-12-18` (`America/Sao_Paulo`). O ambiente de execução não forneceu um horário confiável por ação; por isso, não foram inventados horários individuais.

| Data/Hora (`America/Sao_Paulo`) | Task | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| ----- | ----- | ----- | ----- | ----- |
| 2026-12-18 (hora não aferida) | Inspeção inicial | Lidos `project.md`, `planning/sprint10_tasks.md`, especificações detalhadas de arquitetura, layout e infraestrutura, além do log da Sprint 9.5. Confirmado o escopo T10.1–T10.12 e a regra de não executar provisionamento/deploy sem confirmação humana. | Nenhum arquivo alterado nesta etapa. | Escopo delimitado. Identificados bloqueios de decisão e ambiente antes de implementar as etapas correspondentes. |
| 2026-12-18 (hora não aferida) | T10.1 | Adicionado transporte configurável `BEARER` / `COOKIE_HTTPONLY`; criação e expiração de cookie `HttpOnly`; login sem JWT no JSON em modo cookie; leitura estrita do cookie no filtro JWT quando ativo. | `application.yml`, `AuthCookieManager.java` (novo), `AuthController.java`, `JwtAuthenticationFilter.java`. | Código implementado. Testes de backend ainda não executados. |
| 2026-12-18 (hora não aferida) | T10.2 | Criado filtro CSRF condicionado ao modo cookie, exigindo `X-Requested-With: CuiudoWeb`, validando `Origin` quando enviado e excluindo endpoints internos; incluído na cadeia de segurança e desabilitado o registro Servlet duplicado. | `CsrfHeaderAndOriginFilter.java` (novo), `SecurityConfig.java`. | Código implementado. Validação de integração aguarda execução da suíte Maven. |
| 2026-12-18 (hora não aferida) | T10.3 | Criado Route Handler BFF para GET/POST/PUT/PATCH/DELETE, com validação de segmentos de rota, preservação da query string e headers necessários, propagação de `Set-Cookie` e resposta `502` padronizada em falha de conexão. | `src/app/api/bff/[...path]/route.ts` (novo). | Implementação criada; TypeScript aprovado. Sem validação funcional com backend em execução. |
| 2026-12-18 (hora não aferida) | T10.4 | Ajustado cliente HTTP para `credentials: include`, cabeçalho anti-CSRF e ausência de `localStorage`/Bearer em `COOKIE_HTTPONLY`; ajustado bootstrap/login/logout do contexto de autenticação; polling SWR para 60s, sem atualização em aba oculta/offline e com revalidação ao retornar. | `api-client.ts`, `AuthContext.tsx`, `types/api.ts`, `src/app/(authenticated)/page.tsx`. | ESLint direto e TypeScript aprovados. Fluxo ponta a ponta não validado por ausência de Docker/runtime local. |
| 2026-12-18 (hora não aferida) | T10.5 | Adicionado SDK GCS sob BOM; criado serviço com lock, `VACUUM INTO`, `PRAGMA integrity_check`, SHA-256 em streaming de 8192 bytes, upload somente-criação de `.db` e `.sha256` e remoção de temporário. Conectado ao endpoint interno e documentado o campo lógico `arquivo`. | `pom.xml`, `VaultSnapshotService.java` (novo), `InternalJobController.java`, `VaultSnapshotJobResponse.java`. | Implementação criada. Não foi possível compilar/executar devido ao wrapper Maven não conseguir obter a distribuição nesta sessão. |
| 2026-12-18 (hora não aferida) | T10.6 | Criado componente genérico `Sheet` com base em Radix Dialog e suporte a lados `left`/`right`. A integração no `AppHeader` foi inicialmente suspensa para esclarecer a divergência do lado do Drawer. | `src/components/ui/sheet.tsx` (novo). | Parcial na primeira execução; decisão humana registrada posteriormente nesta sessão. |
| 2026-12-18 (hora não aferida) | T10.7 | Ajustado runtime backend para `eclipse-temurin:21-jre-alpine`, com dependências necessárias, usuário não-root e JVM otimizada; estágio de build Maven Alpine; alinhados entrypoints e arquivos Litestream com intervalos de 5s/24h/72h/24h. | `codebase/backend/Dockerfile`, `infra/entrypoint-backend.sh`, `codebase/backend/.docker/entrypoint-backend.sh`, `infra/litestream.yml`, `codebase/backend/.docker/litestream.yml`. | Arquivos atualizados. Sem build de imagem, pois Docker não está instalado no ambiente. |
| 2026-12-18 (hora não aferida) | T10.8 | Refeito bootstrap declarativo para `us-east1`: APIs, Artifact Registry e cleanup keepCount 1, buckets com configurações distintas, SAs/IAM de menor privilégio e metadados dos três secrets; incluídos comandos idempotentes de Scheduler para uso após disponibilizar URL/token. Atualizado Cloud Build para tag única da versão, Cloud Run 512Mi/request-based, health probes, SAs, secrets, BFF e smoke tests; ajustado Compose para os modos de autenticação. | `infra/scripts/gcp-bootstrap.sh`, `cloudbuild.yaml`, `docker-compose.yml`. | `bash -n` e parse YAML aprovados. Nenhum comando GCP foi executado. O script cria metadados dos secrets, mas não popula valores secretos. |
| 2026-12-18 (hora não aferida) | T10.9 | Criados testes de integração para login/cookie, acesso com cookie, bloqueios CSRF por header/Origin, logout e snapshot local com validação SHA-256/limpeza do temporário; ajustado teste de contrato para os novos beans. | `CookieAuthAndCsrfIntegrationTest.java` (novo), `VaultSnapshotIntegrationTest.java` (novo), `BffControllersContractTest.java`. | Testes escritos, mas não executados. `./mvnw test` não iniciou os testes: o wrapper tentou baixar Maven 3.9.16 e a obtenção da distribuição não foi concluída nesta sessão. |
| 2026-12-18 (hora não aferida) | T10.10 | Verificada disponibilidade das ferramentas para Compose e validação visual. | Nenhum arquivo adicional. | Bloqueado: `docker` não está instalado; não foi possível iniciar os serviços, testar login/logout, SQLite no Alpine, Vault via HTTP nem viewport 375px. |
| 2026-12-18 (hora não aferida) | T10.11 | Revisado o bootstrap, sem invocá-lo. | `infra/scripts/gcp-bootstrap.sh`. | Não executado. `gcloud` não está instalado e não houve confirmação humana dos requisitos prévios (projeto autenticado `pptnc-stage`, faturamento/Budget Alert US$ 1,00 e autorização explícita). Nenhum recurso foi criado. |
| 2026-12-18 (hora não aferida) | T10.12 | Preparado `cloudbuild.yaml` com versão `1.0.0` e comandos pós-deploy para Scheduler. | `cloudbuild.yaml`, `infra/scripts/gcp-bootstrap.sh`. | Não executado. `gcloud` ausente e etapa depende da conclusão do bootstrap, secrets, URL HTTPS e autorização humana. Nenhum deploy/job foi disparado. |
| 2026-12-18 (hora não aferida) | Release / versão | Sincronizados os manifests da aplicação e pipeline para `1.0.0`, conforme alvo expresso da Sprint 10. | `codebase/backend/pom.xml`, `codebase/frontend/package.json`, `codebase/frontend/package-lock.json`, `cloudbuild.yaml`. | Conferência estrutural confirmou `1.0.0` nos quatro pontos. Não foi criado commit ou tag. |
| 2026-12-18 (hora não aferida) | T10.6 — decisão e integração | Após confirmação explícita do usuário de que o Drawer deve abrir à direita, integrado o `Sheet` ao `AppHeader`. Em mobile, a barra usa `md:hidden`/`md:flex`, o menu é aberto por botão hambúrguer de 44×44px e o Drawer usa `side="right"`, largura `w-72`, logo/nome, identificação do usuário, badge, links filtrados para `MASTER`, destaque de rota ativa, fechamento ao navegar e logout no rodapé. Para os rótulos e conteúdo não abrangidos pela decisão sobre o lado, foi mantida a definição textual da T10.6. | `codebase/frontend/src/components/layout/AppHeader.tsx`, `planning/sprint10_logs.md`. | Integração de código concluída. Validação automatizada/visual em 375px e verificação de overflow ainda pendentes. |
| 2026-12-18 (hora não aferida) | T10.6 — validação estática | Reexecutados ESLint e TypeScript após a integração final do Drawer; tentativa de build Next.js e instalação offline das dependências. | `AppHeader.tsx`, frontend. | ESLint e TypeScript aprovados após o ajuste final; `git diff --check` aprovado. `next build` bloqueado pela indisponibilidade DNS de `fonts.googleapis.com` para Inter/JetBrains Mono. `npm ci --offline` não concluiu por pacote `zod` ausente do cache. A checagem visual em 375px segue pendente. |
| 2026-12-18 (hora não aferida) | Verificações finais locais | Executados `git diff --check`, `bash -n` nos scripts e parse de YAML/JSON. ESLint e TypeScript executados diretamente pelos CLIs instalados. | Todos os arquivos modificados acima. | `git diff --check`, sintaxe Bash, YAML, JSON, ESLint direto e TypeScript aprovados. Build Next bloqueado por DNS do Google Fonts; testes Maven e validação Docker/GCP pendentes. |
| 2026-12-18 20:34:02 -03:00 (horário informado pelo usuário) | Correção de compilação T10.5 | Corrigida a chamada de upload do manifesto `.sha256`: os bytes agora são enviados por `ByteArrayInputStream` à sobrecarga `storage.create(BlobInfo, InputStream, Storage.BlobWriteOption...)`, compatível com `BlobWriteOption.doesNotExist()` e com a regra de objeto somente-criação da especificação. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/service/VaultSnapshotService.java`, `planning/sprint10_logs.md`. | Correção aplicada em resposta ao erro de compilação reportado pelo usuário. `./mvnw test` precisa ser reexecutado localmente para confirmar a compilação e a suíte; nenhuma aprovação foi presumida. |

| 2026-12-18 20:39:18 -03:00 (horário informado pelo usuário) | T10.2/T10.9 — correção da falha CSRF | Analisado o resultado da suíte Maven: compilação concluída e 74 testes executados, com uma falha no contrato de bloqueio por ausência de `X-Requested-With` (esperado `403`, recebido `400`). Ajustado `CsrfHeaderAndOriginFilter` para usar `requestURI` como fallback quando `servletPath` estiver vazio e remover o `contextPath` com limite de segmento. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/security/CsrfHeaderAndOriginFilter.java`, `planning/sprint10_logs.md`. | Correção aplicada; a suíte Maven deve ser executada novamente pelo usuário para confirmar o resultado. Nenhum teste foi alterado para mascarar a falha. |

## 2. Evidências de Testes Automatizados e Pré-Validação Local

* **Backend — `cd codebase/backend && ./mvnw test`:** após a correção de `VaultSnapshotService.java` com `ByteArrayInputStream` e a sobrecarga `storage.create(BlobInfo, InputStream, Storage.BlobWriteOption...)`, o usuário executou a suíte em `2026-12-18 20:39:18 -03:00`. A compilação passou e foram executados 74 testes: 73 aprovados, 1 falha, 0 erros e 0 ignorados. A falha foi `CookieAuthAndCsrfIntegrationTest.mutatingRequestWithoutRequestedWithHeaderIsBlockedAsCsrf`: esperado HTTP `403`, recebido `400`. A resposta `400` é compatível com a requisição chegando à validação do controller sem passar pelo bloqueio CSRF. Foi ajustado `CsrfHeaderAndOriginFilter.shouldNotFilter` para resolver o path pelo `getRequestURI()` quando `getServletPath()` vier vazio (situação possível no MockMvc), removendo o `contextPath` quando presente. **A correção do filtro ainda precisa ser validada por nova execução da suíte local; não presumir aprovação.**

* **Frontend — ESLint:** `node node_modules/eslint/bin/eslint.js src --max-warnings=0` — **aprovado, exit code 0**, incluindo a nova integração de `AppHeader.tsx`. `npm run lint` não foi confiável neste ZIP porque o launcher em `node_modules/.bin` está com resolução quebrada; a invocação direta do CLI instalado passou.

* **Frontend — TypeScript:** `node node_modules/typescript/bin/tsc --noEmit --incremental false` — **aprovado, exit code 0**, incluindo a nova integração do Drawer.

* **Frontend — build:** `node node_modules/next/dist/bin/next build` — **tentado novamente após a integração do Drawer e não concluído**. Next.js iniciou a compilação, mas falhou ao buscar as fontes `Inter` e `JetBrains Mono` via `fonts.googleapis.com` (`getaddrinfo EAI_AGAIN`). Isso é uma limitação de rede nesta sessão; não constitui evidência de build de produção aprovado. A tentativa de `npm ci --offline --ignore-scripts --no-audit --no-fund` também não concluiu porque o pacote `zod` exigido pelo lockfile não estava no cache local; para ESLint e TypeScript foram usados os pacotes do `node_modules` presente no ZIP original, sem incluir esse diretório no artefato entregue.

* **Docker Compose (`COOKIE_HTTPONLY` + BFF + Alpine + Drawer):** **não executado**, pois o comando `docker` não está instalado. Não foram validados boot do SQLite/Flyway em Alpine, integração browser/backend, cookie real no navegador, `localStorage` vazio ou layout mobile de 375px.

* **Validações estáticas adicionais:** `git diff --check` aprovado; `bash -n infra/scripts/gcp-bootstrap.sh infra/entrypoint-backend.sh codebase/backend/.docker/entrypoint-backend.sh` aprovado; parse de `cloudbuild.yaml`, `docker-compose.yml` e ambos os `litestream.yml` aprovado; parse dos manifests `package.json` e `package-lock.json` aprovado, ambos em `1.0.0`.

## 3. Evidências de Provisionamento e Deploy Always Free GCP (`pptnc-stage` / `us-east1`)

* **Região configurada nos arquivos:** `us-east1`.
* **Artifact Registry (`cuiudo-repo`):** política de limpeza `keepCount: 1` definida no script; recurso não criado/verificado.
* **Buckets:** nomes e políticas configurados no script (`pptnc-stage-cuiudo-sqlite-repl` sem versionamento; `pptnc-stage-cuiudo-vault` com versionamento, retenção 14d e lifecycle para versões não correntes após 30 dias); não criados/verificados.
* **Service Accounts/IAM:** quatro identidades e bindings definidos no script; não criados/verificados.
* **Secret Manager:** nomes dos três secrets definidos. Valores não foram gerados nem inseridos. Nenhum segredo real foi solicitado, presumido ou incluído nos arquivos.
* **Budget Alert (`US$ 1,00`):** não configurado/verificado.
* **Tamanho total no Artifact Registry:** não disponível — nenhum repositório/imagem foi publicado.
* **URL pública Frontend (`cuiudo-frontend`):** não disponível — deploy não executado.
* **URL pública Backend (`cuiudo-backend`):** não disponível — deploy não executado.
* **Teste real `cuiudo-vault-snapshot`:** não executado; não há snapshot `.db`, manifesto `.sha256` ou hash de produção a registrar.
* **Teste real `cuiudo-daily-closing`:** não executado.
* **Persistência pós-restart (Litestream):** não testada em infraestrutura GCP.
* **Motivo do bloqueio:** CLI `gcloud` ausente e ausência da confirmação humana exigida pela própria Sprint 10 antes de criar recursos/custos. Nenhum comando `gcloud`, bootstrap, Cloud Build ou Scheduler foi disparado.

## 4. Divergências, Dúvidas ou Decisões Alinhadas com o Humano

* **Drawer — decisão humana recebida:** o usuário confirmou que o Drawer deve abrir à direita. O `AppHeader.tsx` foi implementado com `side="right"`. Para conteúdo e rótulos que também diferem entre T10.6 e `layout-details.md` Seção 2.3, foi mantida a definição específica da T10.6: `nomeExibicao`, badge `Master`/`Ativo`/`Eliminado` e links `Início`, `Usuários`, `Conteúdos` e `Gerenciar Horas`. A validação visual em viewport 375px permanece pendente.
* **Versão de origem:** o código-fonte recebido continha `0.1.6`; o log da Sprint 9.5 documenta `0.1.10` como versão-alvo ainda não validada/concluída. O arquivo de tasks da Sprint 10 declara expressamente `1.0.0` como alvo e tag `v1.0.0`; os manifests desta sprint foram sincronizados com esse alvo.
* **Always Free / nuvem:** os arquivos de infraestrutura foram ajustados para `us-east1`, request-based, `512 MiB`, escalabilidade especificada e cleanup. As cotas gratuitas não foram presumidas como custo garantido: cobrança e orçamento ainda precisam ser verificados pelo titular da conta.
* **Segredos:** o bootstrap cria os recursos de Secret Manager, mas deixa as versões secretas para inserção segura pelo titular. `cuiudo-jwt-secret`, `cuiudo-admin-password` e `cuiudo-scheduler-token` não possuem valores criados nesta execução.
* **Nenhuma especificação foi modificada.** Nenhuma atividade fora de T10.1–T10.12 foi iniciada.

## 5. Validação Humana e Fechamento da Release Oficial

* **Validação Humana em Produção Aprovada em:** `PENDENTE — não há ambiente publicado nesta execução`.
* **Commit Hash:** `NÃO CRIADO`.
* **Tag Criada e Enviada:** `NÃO CRIADA — v1.0.0 pendente`.
* **Push:** não executado.

### Protocolo a executar antes de commit/tag

O protocolo da Seção 3 de `planning/sprint10_tasks.md` ainda não pode ser concluído porque não existe URL de produção. Depois de concluir os testes automatizados, a validação Docker e o provisionamento/deploy com autorização, executar **todos** os itens seguintes e registrar evidências reais neste log:

1. **Segurança HTTPS/cookie:** acessar o frontend HTTPS; autenticar como `admin`; no DevTools confirmar ausência de JWT no Local Storage, cookie `cuiudo_access_token` com `HttpOnly`, `Secure` e `SameSite=Lax`; confirmar chamadas Same-Origin `/api/bff/*` com `X-Requested-With: CuiudoWeb`.
2. **Mobile (375px):** abrir o Drawer; testar links e permissões para `MASTER` e `STUDENT`; verificar rolagem/overflow da Home, calendário e três tabelas indicadas nas tasks.
3. **Persistência Litestream:** criar um registro real em produção; aguardar scale-to-zero ou reiniciar o container; confirmar que os dados continuam presentes após restore do bucket de réplica.
4. **Jobs/Vault:** executar `cuiudo-vault-snapshot`; conferir no bucket os arquivos `.db` e `.db.sha256`, verificar `sha256sum` e integridade `ok`; executar `cuiudo-daily-closing` e confirmar HTTP `200` nos logs do Cloud Run.
5. **Always Free/infra:** conferir ambos os serviços e buckets em `us-east1`; serviços com `min-instances=0`, `512 MiB`, CPU throttling; backend com `max-instances=1`; tamanho do Artifact Registry abaixo de 500 MB e cleanup ativo; Budget Alert US$ 1,00 ativo.
6. **Registrar no log** data/hora da validação, URLs públicas, hash do snapshot e resultados observados, sem incluir segredos.
7. **Somente após aprovação humana de todos os itens**, executar os comandos de commit, tag anotada e push documentados na Seção 4 de `planning/sprint10_tasks.md`.

**Estado atual:** não fazer commit, não criar tag e não fazer push. A Sprint permanece `EM_ANDAMENTO`.
