# Sprint 5 — Logs de Execução (Home e Sessões de Estudo)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo:** `0.1.5`  
> **Status da Sprint:** `EM_ANDAMENTO` *(atualizar para `EM_ANDAMENTO` $\rightarrow$ `AGUARDANDO_VALIDACAO_HUMANA` $\rightarrow$ `CONCLUIDA`)*  
> **Agente Executor:** Programador

---

## 1. Registro Cronológico de Ações

| Data/Hora (`America/Sao_Paulo`) | Task | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| :--- | :---: | :--- | :--- | :---: |
| 2026-12-15 15:36 | Preparação | Conferidas as tasks e os documentos de referência; confirmado que a migration V1 já contém as 9 tabelas e índices necessários. | `project.md`, `especification/*`, `planning/sprint4_logs.md` | Escopo confirmado; sem alteração de schema. |
| 2026-12-15 15:38 | T5.1 | Criadas exceções de domínio 400/403/404/409, aproveitando o mapeamento existente de `ApiException` para `ApiErrorResponse`, log WARN e correlationId. | `exception/Domain*Exception.java` | Implementado. |
| 2026-12-15 15:39 | T5.2 | Criado `ContentRepository` e `DefaultContentSeeder` com ordem 2, após o `MasterUserSeeder` (ordem 1); carga condicional dos cinco conteúdos somente quando `contents` está vazia; `GET /contents` conectado ao SQLite. | `repository/ContentRepository.java`, `config/DefaultContentSeeder.java`, `config/MasterUserSeeder.java`, `controller/ContentController.java` | Implementado. |
| 2026-12-15 15:41 | T5.3 | Criado cálculo determinístico puro de fatias, com teto de 120 minutos, fuso `America/Sao_Paulo`, divisão na meia-noite e prevenção de dupla contagem; criado bean `Clock` UTC. | `service/StudySliceCalculator.java`, `domain/DailySliceDelta.java`, `config/TimeConfiguration.java` | Implementado; cenários de borda também verificados em execução Java isolada. |
| 2026-12-15 15:43 | T5.4–T5.5 | Criados repositórios JDBC para sessões, fatias e calendário, com consultas de sessões online ordenadas, Top 3, minutos líquidos e dias consolidados. | `repository/StudySessionRepository.java`, `StudySliceRepository.java`, `CalendarRepository.java` | Implementado; SQL exercitado em SQLite local. |
| 2026-12-15 15:45 | T5.6–T5.7 | Implementados `StudyService` e `DashboardService`: início/finalização manual, créditos em fatias, ledger, atualização de saldo, sessão ativa, calendário, Top 3 e estudantes online; `/ack-timeout` mantido como no-op reservado à Sprint 7. | `service/StudyService.java`, `DashboardService.java`, `TimeFormatUtils.java`, `controller/StudyController.java`, `DashboardController.java`, `repository/UserRepository.java` | Implementado no código. |
| 2026-12-15 15:47 | T5.8–T5.10 | Home ligada ao dashboard real via SWR com refresh de 15s/foco, cronômetro HH:MM ao vivo com teto de 120min, modal conectado ao catálogo real e mutações de início/finalização com atualização do dashboard e do usuário. | `frontend/src/app/(authenticated)/page.tsx`, `components/home/*`, `hooks/useElapsedMinutes.ts` | Implementado no código. |
| 2026-12-15 15:48 | T5.11–T5.12 | Criados testes unitários dos cinco cenários de fatiamento e testes de integração para conteúdo, início, conflito, múltiplos usuários online, crédito/ledger/Top 3, calendário verde e usuário eliminado. | `src/test/.../StudySliceCalculatorTest.java`, `src/test/.../StudyAndDashboardIntegrationTest.java` | Testes escritos; execução bloqueada antes da compilação pelo download do Maven. |
| 2026-12-15 15:49 | Verificação estática | `git diff --check` passou; 33 arquivos TS/TSX analisados sintaticamente sem diagnósticos; imports locais sem destino não encontrados; JSON de `package.json` e `tsconfig.json` válidos; migration SQLite criou 9 tabelas e consultas de catálogo/sessão/fatia/ledger/Top 3 foram exercitadas. | Projeto Sprint 5 | Verificações estáticas passaram. |
| 2026-12-15 15:50 | T5.11–T5.13 | `./mvnw test` não alcançou compilação: Wrapper não conseguiu resolver `dlcdn.apache.org` para Maven 3.9.16. `npm install` não concluiu no ambiente executor e não gerou `node_modules`; Docker não está instalado neste executor. | Logs de execução | Build/testes completos pendentes no computador do usuário. |

---

## 2. Evidências de Testes Automatizados e Build

* **Comando `./mvnw test` (`./codebase/backend`):** não executado até o estágio de testes; Maven Wrapper tentou baixar Apache Maven 3.9.16 e falhou com `Could not resolve host: dlcdn.apache.org`. Portanto, os testes de unidade/integração foram criados, mas não há resultado de execução.
* **Comando `npm run lint && npm run build` (`./codebase/frontend`):** não executado; `npm install` não concluiu no ambiente executor e `node_modules` não foi instalado. Foram realizadas apenas verificações sintáticas TypeScript/TSX.
* **Execução `docker compose up --build -d`:** não executada neste ambiente porque Docker CLI/daemon não estão instalados. Logs do `DefaultContentSeeder` e saúde dos containers precisam ser verificados no computador do usuário.
* **Verificações estáticas:** `git diff --check` sem erros; 33 arquivos TS/TSX analisados sintaticamente com zero diagnósticos; imports locais `@/` sem destino ausente; `package.json`, `tsconfig.json`, POM XML e YAMLs válidos; migration V1 executada em SQLite com 9 tabelas; SQLs do catálogo, online, fatias, ledger e Top 3 exercitados; `StudySliceCalculator` compilado e executado isoladamente para os casos 49+40 e 119+1.


## 2.1. Correções identificadas durante a validação local

| Data | Task | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| :--- | :---: | :--- | :--- | :---: |
| 2026-12-15 | T5.12–T5.13 | Corrigida a detecção do caminho do job interno: em MockMvc, `getServletPath()` pode vir vazio; o filtro passou a derivar o caminho de `getRequestURI()` removendo `getContextPath()`. Removida toda instrumentação temporária de logs. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/security/InternalJobTokenFilter.java` | Correção preparada; reexecução local pendente. |
| 2026-12-15 | T5.13 | O teste de saúde passou a fornecer configurações isoladas para JWT, usuário MASTER de bootstrap e token interno, além do banco SQLite temporário. | `codebase/backend/src/test/java/br/com/cuiudo/desafio/controller/HealthControllerTest.java` | Correção preparada; execução local pendente. |
| 2026-12-15 | T5.13 | O teste legado `BffControllersContractTest` foi reduzido aos contratos de validação de entrada ainda relevantes. Serviços são mockados e filtros são desativados apenas nessa fatia MVC; autenticação/autorização e fluxos reais permanecem cobertos pelos testes de integração. | `codebase/backend/src/test/java/br/com/cuiudo/desafio/controller/BffControllersContractTest.java` | Correção preparada; execução local pendente. |
| 2026-12-15 | T5.12 | Restaurado o teste de integração de autenticação sem `Environment`, `System.out` ou logs temporários de diagnóstico; mantidos os cenários de token interno ausente e válido. | `codebase/backend/src/test/java/br/com/cuiudo/desafio/security/AuthenticationAndUserManagementIntegrationTest.java` | Instrumentação removida; reexecução local pendente. |

**Limitação do ambiente executor:** esta cópia de trabalho não possui Maven instalado e o Maven Wrapper não conseguiu baixar a distribuição 3.9.16 por falha de resolução DNS (`dlcdn.apache.org`). Portanto, não foi possível executar a suíte nesta sessão. A validação automatizada completa, lint/build do frontend e Docker continuam pendentes no computador de desenvolvimento. A versão permanece `0.1.4`; não foram criados commit, tag ou push.

---

## 3. Divergências, Dúvidas ou Decisões Alinhadas com o Humano

* **Divergência de regra do calendário:** `business-rules-details.md` Seção 2.2, item 4, descreve que o dia de cadastro permanece `NEUTRO` quando ainda não há 120 minutos, antes da primeira data de desconto. Já a task Sprint 5 T5.7 e o protocolo humano da Seção 3 determinam que o dia corrente de um usuário `ATIVO` sem fechamento deve aparecer como `EM_ABERTO` abaixo de 120 minutos. Para esta entrega foi seguida a task específica da Sprint 5 e seu protocolo de validação (`EM_ABERTO`), mantendo os dias passados sem fechamento como `NEUTRO`.
* **Escopo preservado:** não foi implementado timeout/worker de 2h, fechamento diário, desconto automático, concessão/consumo de bloqueios, CRUD administrativo de conteúdos nem ajustes/auditoria de sessões.
* **Versão:** permanece `0.1.4` até a conclusão do protocolo humano; não houve commit, tag ou push.

---

## 4. Validação Humana e Fechamento

* **Validação Humana Aprovada em:** `____-__-__ __:__` *(pendente)*
* **Commit Hash:** `________`
* **Tag Criada e Enviada:** `v0.1.5`