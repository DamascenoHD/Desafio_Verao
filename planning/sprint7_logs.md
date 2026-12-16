# Sprint 7 — Logs de Execução (Lógica de Proteção 2h e Aviso Sonoro)

> **Projeto:** Desafio Cuiudo
> **Versão alvo após validação:** `0.1.7`
> **Status:** `EM_ANDAMENTO` — implementação T7.1–T7.9 concluída; T7.10/T7.11 parcialmente verificadas por limitações do ambiente; validação humana ainda pendente.
> **Agente executor:** Programador
> **Data da execução:** `2026-12-16` (`America/Sao_Paulo`)

---

## 1. Registro cronológico de ações

| Data/Hora (`America/Sao_Paulo`) | Task | Ação realizada | Arquivos criados / alterados | Resultado |
| :--- | :---: | :--- | :--- | :---: |
| 2026-12-16 16:18–16:20 | Preparação | Extração e inspeção do repositório; leitura de `project.md`, especificações obrigatórias, planejamento Sprint 7 e logs Sprint 6; conferência de branch, HEAD e estado Git. O repositório iniciou limpo na `main`, HEAD `a867ecd` (Sprint 6). | Nenhum arquivo | Concluído |
| 2026-12-16 16:20–16:21 | Referências | Identificada uma referência incorreta no texto da T7.5: a seção 4.2 de `architecture-details.md` trata de senhas; os contratos relevantes de `alertaTimeoutPendente` e `ack-timeout` estão nas seções 7.2/7.3. A implementação seguiu os contratos efetivamente descritos, sem ampliar o escopo. | `planning/sprint7_logs.md` | Registrado |
| 2026-12-16 16:21–16:23 | T7.1 | Parametrizados o teto e o intervalo do scheduler, mantendo os padrões oficiais em 120 minutos e 30000 ms; adicionados os valores ao exemplo de ambiente. Criada sobrecarga configurável da calculadora e injeção do limite em StudyService/DashboardService. | `codebase/backend/src/main/resources/application.yml`; `codebase/backend/.env.example`; `codebase/backend/src/main/java/br/com/cuiudo/desafio/service/StudySliceCalculator.java`; `StudyService.java`; `DashboardService.java` | Implementado; padrão 120 confirmado |
| 2026-12-16 16:22–16:23 | T7.2 | Adicionadas consultas JDBC para sessões vencidas, sessão por ID, alerta pendente, finalização condicional idempotente e confirmação do alerta; criados os records de domínio necessários. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/repository/StudySessionRepository.java`; `domain/StudySession.java`; `domain/PendingTimeoutAlert.java` | Implementado |
| 2026-12-16 16:23–16:25 | T7.3 | Criado `StudyTimeoutService` com `ReentrantLock`, corte por `max-session-minutes`, encerramento por sessão em `REQUIRES_NEW`, atualização condicional antes do crédito, fatiamento diário, ledger e atualização de saldo. Consulta de candidatos isolada com `PROPAGATION_NOT_SUPPORTED` para não manter leitura SQLite aberta enquanto as transações de escrita são executadas. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/service/StudyTimeoutService.java` | Implementado; execução automatizada pendente |
| 2026-12-16 16:25 | T7.4 | Habilitado o agendamento Spring; criado scheduler com intervalo configurável, captura e log `ERROR`; disponibilizada a propriedade `app.study.scheduling-enabled` para desabilitação nos testes. | `DesafioCuiudoApplication.java`; `scheduler/StudyTimeoutScheduler.java` | Implementado |
| 2026-12-16 16:25–16:26 | T7.5 | Integrado *lazy catch-up* no dashboard, início e encerramento; preenchido `alertaTimeoutPendente` com conteúdo, minutos e mensagem; no limite exato, o encerramento manual retorna a informação do timeout em vez de erro inesperado. | `StudyService.java`; `DashboardService.java` | Implementado |
| 2026-12-16 16:26 | T7.6 | Conectado `POST /api/v1/studies/{sessionId}/ack-timeout` ao serviço; incluídas validações de existência, propriedade e status, atualização idempotente e documentação das respostas HTTP. | `StudyService.java`; `codebase/backend/src/main/java/br/com/cuiudo/desafio/controller/StudyController.java` | Implementado |
| 2026-12-16 16:26–16:27 | T7.7 | Criado módulo Web Audio API com `AudioContext` compartilhado, desbloqueio por gesto explícito, três bipes com envelope de ganho e retorno booleano para fallback. O desbloqueio tenta retomar o contexto sempre que não está `running`. | `codebase/frontend/src/lib/sound-alert.ts` | Implementado; reprodução real depende da validação no navegador |
| 2026-12-16 16:27–16:28 | T7.8 | Integrados desbloqueio ao clique de início, botão “Testar som”, aviso âmbar nos últimos 10 minutos, progresso baseado em `limiteEm` retornado pela API e atualização do dashboard no limite com até duas tentativas separadas por 2 s. Atualizado o texto do modal de início, removendo a instrução obsoleta da Sprint 6 sobre finalização manual. | `codebase/frontend/src/components/home/StartStudyModal.tsx`; `StatusBanners.tsx`; `codebase/frontend/src/hooks/useElapsedMinutes.ts` | Implementado |
| 2026-12-16 16:28 | T7.9 | Criado modal de alta prioridade com som uma vez por sessão, fallback para áudio bloqueado, título temporário da aba, prevenção de fechamento acidental e confirmação persistida; integrado à Home e ao refresh do dashboard. | `codebase/frontend/src/components/home/TimeoutAlertModal.tsx`; `codebase/frontend/src/app/(authenticated)/page.tsx` | Implementado |
| 2026-12-16 16:28–16:29 | T7.10 | Ampliados os testes unitários da calculadora e criados sete cenários de integração: timeout exato, idempotência, meia-noite, catch-up no dashboard, autorização/ack, início de nova sessão e sessão ainda dentro do limite. Asserções de JSON nulo ajustadas para validar `null` explicitamente. | `codebase/backend/src/test/java/br/com/cuiudo/desafio/service/StudySliceCalculatorTest.java`; `codebase/backend/src/test/java/br/com/cuiudo/desafio/study/StudyTimeoutIntegrationTest.java` | Testes escritos; execução bloqueada |
| 2026-12-16 16:29 | T7.10 | Tentativa de `./mvnw test` em `codebase/backend`. O wrapper tentou baixar Apache Maven 3.9.16 e falhou com `curl: (6) Could not resolve host: dlcdn.apache.org`. | Nenhum arquivo de código | **Não executado** — sem resolução DNS; aprovação dos testes não confirmada |
| 2026-12-16 16:29–16:30 | T7.11 | Corrigidos links simbólicos de `node_modules/.bin` apenas no diretório ignorado pelo Git (o ZIP trouxe esses executáveis como arquivos comuns). `npm run lint` e `tsc --noEmit --incremental false` concluíram sem erros. | Apenas `codebase/frontend/node_modules/.bin` (ignorado pelo Git; sem alteração versionada) | Lint e TypeScript aprovados |
| 2026-12-16 16:30 | T7.11 | Tentativa de `npm run build`. O Next.js falhou ao buscar Inter e JetBrains Mono via Google Fonts: `getaddrinfo EAI_AGAIN fonts.googleapis.com`. | Nenhum arquivo de código | **Não aprovado** — bloqueio DNS externo |
| 2026-12-16 16:30 | T7.11 | Verificadas as versões CLI do Docker e do Compose; ambas retornaram `docker: command not found`. | Nenhum arquivo | **Não executado** — Docker ausente no ambiente |
| 2026-12-16 16:30–16:32 | Revisão final | Corrigidas a transação da consulta de candidatos, asserções de campos nulos, mensagem obsoleta do modal e retomada do AudioContext. Executado `git diff --check` sem apontamentos; removido `tsconfig.tsbuildinfo` gerado pela verificação TypeScript. Confirmado que `.env` local, arquivos de versão, commit, tag e push não foram alterados/executados. | `planning/sprint7_tasks.md`; este log; arquivos listados acima | Revisão estática concluída; nenhuma alteração fora do escopo identificada |

---

## 2. Evidências de testes automatizados e build

| Verificação | Resultado | Evidência / observação |
| :--- | :---: | :--- |
| `npm run lint` (`codebase/frontend`) | **PASSOU** | ESLint executado com `--max-warnings=0`; nenhuma advertência/erro na execução final. |
| `node node_modules/typescript/bin/tsc --noEmit --incremental false` (`codebase/frontend`) | **PASSOU** | Verificação de tipos concluída sem saída de erro. |
| `npm run build` (`codebase/frontend`) | **BLOQUEADO** | Next.js não conseguiu buscar `Inter` e `JetBrains Mono` em `fonts.googleapis.com` (`EAI_AGAIN`). Não classificar como build aprovado. |
| `./mvnw test` (`codebase/backend`) | **BLOQUEADO** | Maven Wrapper não conseguiu baixar Maven 3.9.16 de `dlcdn.apache.org` (`curl: (6) Could not resolve host`). A suíte Sprint 7 e a regressão Sprint 1–6 não foram executadas nesta sessão. |
| `docker compose up --build -d` | **NÃO EXECUTADO** | O binário `docker` não está instalado/disponível no ambiente (`docker: command not found`). Logs/health dos containers não verificados. |
| `git diff --check` | **PASSOU** | Nenhum erro de whitespace encontrado. |
| Configuração oficial | **PASSOU** | `application.yml`: `APP_STUDY_MAX_SESSION_MINUTES:120`, `APP_STUDY_TIMEOUT_CHECK_MS:30000`; `.env.example`: `120` e `30000`. O `.env` local não foi alterado. |

**Importante:** existem relatórios antigos em `codebase/backend/target/surefire-reports` oriundos do estado anterior do ZIP. Eles não foram usados como evidência de aprovação da Sprint 7.

---

## 3. Divergências, dúvidas ou decisões alinhadas com o humano

- A referência a `architecture-details.md` seção 4.2 em `sprint7_tasks.md` não corresponde ao tema de timeout; essa seção descreve armazenamento de senhas. Para os contratos de alerta e `ack-timeout`, foram utilizadas as seções 7.2/7.3 e os campos já definidos nos DTOs do projeto. Não houve alteração da especificação nem ampliação do escopo.
- O arquivo ZIP contém `node_modules/.bin` com arquivos comuns em vez de links simbólicos executáveis. Os links de `eslint` e `next` foram reparados somente no diretório ignorado `node_modules`; isso não alterou arquivos versionados.
- As verificações que dependem de rede (download do Maven e fontes Google) e Docker permanecem pendentes por limitações do ambiente de execução. Não foram simuladas nem registradas como aprovadas.
- Não foram iniciados itens das Sprints 8, 9 ou 10. Não foram modificados `pom.xml`, `package.json`, `cloudbuild.yaml`, o `.env` local ou as versões do projeto; a atualização para `0.1.7` fica para depois da validação humana, conforme o fluxo de fechamento solicitado.
- Nenhum commit, tag ou push foi realizado.

---

## 4. Validação humana e fechamento

- **Validação humana aprovada em:** `PENDENTE`
- **Commit hash:** `PENDENTE`
- **Tag criada e enviada:** `PENDENTE` (`v0.1.7` somente após aprovação)

A Sprint permanece `EM_ANDAMENTO` até que as verificações automatizadas bloqueadas possam ser executadas e o Protocolo de Validação Humana da seção 3 de `planning/sprint7_tasks.md` seja concluído. Após aprovação humana, atualizar as versões para `0.1.7`, realizar commit/tag e push conforme a seção 4 do planejamento.
