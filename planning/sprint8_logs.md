# Sprint 8 — Logs de Execução (Mecanismo de Bloqueio e Fechamento Diário)

> **Projeto:** Desafio Cuiudo
> **Versão alvo após validação:** `0.1.8`
> **Status da Sprint:** `AGUARDANDO_VALIDACAO_HUMANA` *(implementação realizada; validações automatizadas de backend/infra ainda bloqueadas pelas limitações do ambiente)*
> **Agente Executor:** Programador
> **Data da execução:** `2026-12-16` (`America/Sao_Paulo`)

---

## 1. Registro Cronológico de Ações

| Data/Hora (`America/Sao_Paulo`) | Task | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| :--- | :--- | :--- | :--- | :--- |
| 2026-12-16 | Preparação | Extraído o projeto em diretório de trabalho; conferidos `project.md`, `especification/business-rules-details.md`, `especification/architecture-details.md`, `especification/layout-details.md`, `planning/sprint7_logs.md` e `planning/sprint8_tasks.md`. Confirmado branch `main` e árvore limpa no commit inicial `1a4800e`. | Nenhum arquivo do projeto alterado nesta etapa. | Escopo e estado inicial identificados. |
| 2026-12-16 | T8.1 | Adicionadas consultas para localizar o último fechamento, verificar idempotência e registrar fechamento concluído; adicionados métodos de consolidação diária, identificação de estudantes elegíveis e checkpoint de sessões ativas. | `repository/DailyJobRunRepository.java` (novo); `CalendarRepository.java`; `UserRepository.java`; `StudySessionRepository.java`. | Implementado suporte de persistência para o motor diário. |
| 2026-12-16 | T8.2 | Introduzido `processExpiredSessionsUpTo(Instant referenceTime)`, mantendo a API anterior delegando para o instante do `Clock`. Criada variante de uso interno para executar timeouts dentro da transação diária, usando o instante efetivo `início + 120 min` para o encerramento. | `service/StudyTimeoutService.java`. | Suporte ao cutoff temporal implementado sem remover o processamento existente. |
| 2026-12-16 | T8.3 | Criado o motor de catch-up: lock local, cache do último dia verificado, busca inicial pelo cadastro não isento mais antigo, iteração até ontem em `America/Sao_Paulo`, verificação idempotente e transação `REQUIRES_NEW` por data. Implementados, na ordem definida, timeout, checkpoint, concessão de bloqueios, desconto/compensação/eliminação e persistência de calendário + `daily_job_runs`. | `service/DailyClosingService.java` (novo); `config/TimeConfiguration.java`. | Motor diário implementado com atomicidade por data. |
| 2026-12-16 | T8.3 | Fechamento também encerra como `FINALIZADA_ADMIN` qualquer sessão ainda ativa do estudante eliminado, preservando o instante de corte no fim da sessão e o instante efetivo de atualização. | `UserRepository.java`; `DailyClosingService.java`. | Salvaguarda incluída para inconsistências históricas de sessões. |
| 2026-12-16 | T8.4 | Criado scheduler diário em `00:00:05` no fuso oficial, execução de catch-up no startup configurável e endpoint interno conectado ao método forçado, mantendo proteção por `X-Internal-Job-Token`. | `scheduler/DailyClosingScheduler.java` (novo); `InternalJobController.java`; `DailyClosingJobResponse.java`; `application.yml`. | Scheduler e endpoint real implementados; mock do fechamento substituído. |
| 2026-12-16 | T8.5 | Acrescentado catch-up antes das operações críticas de dashboard, início/finalização de estudo, listagem administrativa, reativação e concessão manual de bloqueios. | `DashboardService.java`; `StudyService.java`; `AdminUserService.java`. | Entradas críticas passam a consolidar dias pendentes antes de responder/alterar estado. |
| 2026-12-16 | T8.6 | Ajustada a leitura do status diário do dashboard para considerar a meta de 120 minutos de estudo e manter datas posteriores à eliminação/sem consolidação como neutras, conforme as regras do calendário. | `DashboardService.java`. | Regras de exibição diária integradas ao resultado do dashboard. |
| 2026-12-16 | T8.7 | Atualizados ícones e tooltips em português para os status do calendário; ajustado o banner de eliminação para não inventar data quando ausente; sincronização do usuário autenticado passou a atualizar status e quantidade de bloqueios após respostas do dashboard. | `components/home/OffensiveCalendar.tsx`; `components/home/StatusBanners.tsx`; `contexts/AuthContext.tsx`; `app/(authenticated)/page.tsx`. | Apresentação do calendário/eliminação e estado de autenticação atualizados. |
| 2026-12-16 | T8.8 | Criado `DailyClosingIntegrationTest` com 11 cenários para metas diária, saldo, compensação integral/parcial, eliminação, fim de semana, primeira data de desconto, ciclo de 30 dias, sessão na virada do dia, endpoint/token/idempotência e reativação. Revisados os auxiliares de login, as datas iniciais dos cenários e a salvaguarda de sessão. | `src/test/java/br/com/cuiudo/desafio/dailyclosing/DailyClosingIntegrationTest.java` (novo). | Os 11 cenários foram escritos e revisados estaticamente; execução pendente, pois o Maven Wrapper não conseguiu baixar sua distribuição. |
| 2026-12-16 | T8.9 | Executados lint e verificação de tipos do frontend. Tentado build de produção; o Next.js não conseguiu resolver `fonts.googleapis.com` para baixar `Inter` e `JetBrains Mono`. | Nenhum arquivo versionado adicional. | `npm run lint`: PASSOU. `tsc --noEmit --incremental false`: PASSOU. `npm run build`: BLOQUEADO por DNS/rede externa. |
| 2026-12-16 | T8.8/T8.9 | Tentado `./mvnw test` em `codebase/backend`; o wrapper tentou baixar Apache Maven `3.9.16` e falhou com `curl: (6) Could not resolve host: dlcdn.apache.org`. Verificada disponibilidade de Docker; binário `docker` ausente neste ambiente. | Nenhum arquivo do projeto alterado nesta etapa. | Testes do backend e validação Docker/Compose não executados neste ambiente. |
| 2026-12-17 | Correção pós-validação T8.8 | Analisada a execução reportada pelo usuário (`52` testes, `1` falha). A falha estava nas asserções de `CYCLE_30_DAYS_GRANT` e `AUTO_CONSUME`: ambas usavam `ledgerCount()`, que consulta `hour_ledger`, embora os eventos pertençam a `block_card_ledger`. Criado `blockLedgerCount()` e direcionadas as duas asserções à tabela correta; nenhuma regra de produção foi alterada. | `codebase/backend/src/test/java/br/com/cuiudo/desafio/dailyclosing/DailyClosingIntegrationTest.java`; `planning/sprint8_logs.md`. | Correção aplicada; reexecução de `./mvnw test` necessária para confirmar a suíte verde. |
| 2026-12-16 | Revisão final | Executado `git diff --check`; conferido `git status`. Não foram alterados `.env`, dependências instaladas, versões, commit, tag ou remoto. | `planning/sprint8_logs.md`. | Sem erros de whitespace; alterações permanecem não commitadas e não enviadas. |

---

## 2. Evidências de Testes Automatizados e Build

| Verificação | Resultado | Evidência / Limitação |
| :--- | :--- | :--- |
| `npm run lint` (`codebase/frontend`) | **PASSOU** | ESLint terminou sem erros ou warnings (`--max-warnings=0`). |
| `node node_modules/typescript/bin/tsc --noEmit --incremental false` (`codebase/frontend`) | **PASSOU** | Verificação TypeScript terminou sem mensagens de erro. |
| `npm run build` (`codebase/frontend`) | **BLOQUEADO** | Next.js falhou ao buscar `Inter` e `JetBrains Mono` em `fonts.googleapis.com`: `getaddrinfo EAI_AGAIN`. Nenhuma alteração de fontes foi feita, pois não pertence ao escopo da Sprint. |
| `./mvnw test` (`codebase/backend`) | **EXECUTADO PELO USUÁRIO — 1 FALHA; CORREÇÃO APLICADA, RETESTE PENDENTE** | Resultado reportado: 52 testes, 1 falha, 0 erros. `DailyClosingIntegrationTest.grantsThirtyDayBlockBeforeDeductionAndCanUseItOnTheSameDay` consultava `hour_ledger` para eventos armazenados em `block_card_ledger`. A consulta de teste foi corrigida; executar novamente para confirmar. |
| `docker compose up --build -d` | **NÃO EXECUTADO** | O binário `docker` não está instalado/disponível no ambiente de execução. Saúde dos containers e integração ponta a ponta continuam pendentes. |
| `git diff --check` | **PASSOU** | Nenhuma inconsistência de whitespace detectada. |

**Importante:** há evidência do primeiro resultado da suíte Java reportado pelo usuário (52 testes, 1 falha); a causa foi identificada como consulta à tabela errada no próprio teste e corrigida. A suíte Java ainda precisa ser reexecutada após a correção. Também não há evidência de execução bem-sucedida do build de produção do frontend ou dos containers.

---

## 3. Divergências, Decisões Técnicas e Limitações

1. **`ChallengeDateUtils`:** a implementação existente é uma classe utilitária estática/final, não um bean Spring injetável. Foi preservada a API estática, usando o `Clock` injetado no motor para calcular o dia oficial e permitir testes determinísticos, em vez de alterar a natureza da classe fora da necessidade.
2. **Expressão do scheduler:** o planejamento descreve cinco campos, mas `@Scheduled` do Spring usa seis campos incluindo segundos. Foi utilizada `5 0 0 * * *`, que representa `00:00:05` no fuso `America/Sao_Paulo`.
3. **Atomicidade e SQLite:** cada data é processada em transação própria `REQUIRES_NEW`. Os métodos de entrada do catch-up usam `NOT_SUPPORTED` para suspender transações do chamador enquanto consultam o marcador global e abrem as transações diárias, evitando manter uma leitura/snapshot SQLite antigo antes das gravações. O timeout executado no fechamento participa da mesma transação daquela data.
4. **Sessões em eliminação:** além do timeout e checkpoint, qualquer sessão ainda aberta após o processamento é encerrada como `FINALIZADA_ADMIN`, conforme a regra de negócio para inconsistências históricas.
5. **Versão:** o planejamento considera `0.1.7` como versão anterior, mas os arquivos presentes no repositório ainda indicam `0.1.6` em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml`. Nenhuma versão foi alterada nesta etapa: a seção 4 das tasks reserva a atualização para `0.1.8` após aprovação humana.
6. **Ambiente:** Maven e Google Fonts não puderam ser acessados por DNS/rede; Docker não está instalado. Não foi feita alteração de infraestrutura, fontes ou dependências para contornar essas limitações, pois isso excederia o escopo.
7. **Escopo/fechamento:** itens explicitamente reservados às Sprints 9 e 10 não foram implementados. Nenhum `.env` foi alterado ou incluído neste log. Não houve `git add`, commit, tag ou push.

---

## 4. Validação Humana e Fechamento

- **Validação Humana Aprovada em:** `PENDENTE`.
- **Testes de backend/build Docker:** `PENDENTE` — executar em ambiente com Maven, acesso às dependências e Docker.
- **Commit Hash:** `PENDENTE`.
- **Tag criada e enviada:** `PENDENTE` (`v0.1.8`, somente após aprovação humana).

A Sprint permanece em `AGUARDANDO_VALIDACAO_HUMANA`; a correção do teste precisa ser revalidada com uma nova execução completa de `./mvnw test` antes da aprovação humana. Executar integralmente o Protocolo de Validação Humana da seção 3 de `planning/sprint8_tasks.md`; somente após aprovação, cumprir a seção 4 para atualizar a versão, commitar, criar a tag anotada e fazer push.
