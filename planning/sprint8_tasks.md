# Sprint 8 — Mecanismo de Bloqueio e Fechamento Diário (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.8` (anterior `0.1.7` $\rightarrow$ tag `v0.1.8`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/business-rules-details.md` (Seções 1, 2.3, 3.4, 4.1, 4.2, 4.3, 7.4, 7.6 e 8 — regras de bloqueio, fechamento às `23:59:59`, calendário, catch-up idempotente e concorrência SQLite)  
> - `especification/architecture-details.md` (Seções 4.2, 5 e 7.5 — endpoint interno `daily-closing` protegido por `X-Internal-Job-Token`)  
> - `especification/layout-details.md` (Seções 1.1, 3.3 e 3.5 — cores/tooltips do calendário, banner `ELIMINADO` e reativação em `/admin/usuarios`)  
> - `planning/sprint7_logs.md` (estado atual do `StudyTimeoutService` e schedulers)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Implementar integralmente o **motor transacional de fechamento diário (`23:59:59 America/Sao_Paulo`)** e o **mecanismo automático de cartas de bloqueio**, assegurando:
  1. **Zero desconto em sábados, domingos e dias anteriores a `first_deduction_date`** (bloqueio só é consumido em dias úteis com desconto ativo).
  2. **Acúmulo automático de `+1` bloqueio a cada 30 dias corridos** para alunos ativos, sem teto de acúmulo.
  3. **Consumo automático de `1` bloqueio** quando o saldo após o desconto diário de `-120` minutos (`-2h`) ficar negativo (`< 0`), zerando o saldo para **`0h 00min`**, salvando o aluno e marcando o dia como **`VERMELHO`**.
  4. **Eliminação automática (`status = 'ELIMINADO'`, `CAVEIRA`)** quando o saldo ficar negativo com `0` bloqueios disponíveis.
  5. **Idempotência e resiliência a cold start** via `daily_job_runs`, agendador `@Scheduled`, endpoint interno `POST /api/v1/internal/jobs/daily-closing` e *catch-up* automático.
* **Entregável:** Motor completo de fechamento diário, bloqueios de ofensiva, eliminação/reativação integradas e calendário histórico consolidado refletido na Home.
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** implementar remoção de horas/encerramento forçado de sessões pelo admin (`/api/v1/admin/sessions/*`) nem listagem real da auditoria (`/api/v1/admin/audit-logs`) — pertencem à **Sprint 9**.
  * **NÃO** implementar Cookies `HttpOnly`, GCS Vault (`/api/v1/internal/jobs/vault-snapshot`), Menu Mobile Drawer nem provisionamento/deploy no GCP — pertencem à **Sprint 10**.

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Repositórios e Suporte a Cutoff Temporal no `StudyTimeoutService`

- [ ] **T8.1 — Criar `repository/DailyJobRunRepository.java` e expandir `CalendarRepository`, `UserRepository` e `StudySessionRepository`:**
  - **`DailyJobRunRepository`:**
    - `findLastClosedDate()`: implementar consulta da Seção 7.6 de `business-rules-details.md`:  
      `SELECT MAX(reference_date) FROM daily_job_runs WHERE status = 'CONCLUIDO'`.
    - `isDateClosed(String referenceDate)`:  
      `SELECT COUNT(*) FROM daily_job_runs WHERE reference_date = ? AND status = 'CONCLUIDO'`.
    - `recordCompletedRun(String referenceDate, String executedAtIso, int processedUsers)`:  
      `INSERT INTO daily_job_runs (reference_date, executed_at, processed_users, status) VALUES (?, ?, ?, 'CONCLUIDO')`.
  - **`CalendarRepository`:**
    - `insertDailyStatus(Long userId, String referenceDate, int studiedNetMinutes, int deductedMinutes, int blockConsumed, String calendarStatus, int closingBalanceMinutes, String closedAtIso)`:  
      `INSERT INTO daily_calendar_status (...) VALUES (...)`.
  - **`UserRepository`:**
    - `findEarliestNonExemptStudentCreatedAt()`:  
      `SELECT MIN(created_at) FROM users WHERE is_challenge_exempt = 0 AND deleted_at IS NULL` (para determinar o ponto inicial do catch-up caso `daily_job_runs` esteja vazio).
    - `findActiveChallengeStudentsCreatedOnOrBefore(String cutoffEndOfDayUtcIso)`:  
      `SELECT * FROM users WHERE role = 'STUDENT' AND is_challenge_exempt = 0 AND status = 'ATIVO' AND deleted_at IS NULL AND created_at < ? ORDER BY id ASC`  
      *(onde `cutoffEndOfDayUtcIso` é exatamente $M = (D+1)\text{ 00:00:00 America/Sao\_Paulo}$ convertido para UTC — garante que apenas alunos cadastrados até `23:59:59` do dia $D$ no fuso oficial participem do fechamento de $D$).*
    - `updateAfterDailyClosing(Long userId, int balanceMinutes, int blockCards, String status, String eliminatedAt, String nextBlockGrantDate, String updatedAtIso)`.
  - **`StudySessionRepository`:**
    - `findActiveSessionsWithCheckpointBefore(String cutoffIsoUtc)`:  
      `SELECT * FROM study_sessions WHERE status = 'EM_ANDAMENTO' AND started_at < ? AND last_checkpoint_at < ? ORDER BY started_at ASC` (para fazer o checkpoint da meia-noite de sessões em andamento no dia $D$).
    - `updateCheckpoint(Long sessionId, String newLastCheckpointIso, int newTotalCreditedMinutes, String updatedAtIso)`:  
      `UPDATE study_sessions SET last_checkpoint_at = ?, total_credited_minutes = ?, updated_at = ? WHERE id = ? AND status = 'EM_ANDAMENTO'`.

- [ ] **T8.2 — Adaptar `StudyTimeoutService` para aceitar instante de corte (`Instant referenceTime`):**
  - Extrair sobrecarga `public int processExpiredSessionsUpTo(Instant referenceTime)` (mantendo `processExpiredSessions()` delegando para `processExpiredSessionsUpTo(Instant.now(clock))`).
  - Garantir que, quando chamada pelo `DailyClosingService` com $M = (D+1)\text{ 00:00:00 America/Sao\_Paulo}$, encerre todas as sessões `EM_ANDAMENTO` com `started_at <= M - maxSessionMinutes` utilizando `effectiveEnd = started_at + maxSessionMinutes` (respeitando o teto exato de `120` min e o fatiamento correto).
  - Evitar deadlock entre `DailyClosingService` e `StudyTimeoutService` (usar ordenação consistente de locks ou método interno chamado sob transação do `DailyClosingService`).

---

### Bloco B — Motor Transacional de Fechamento Diário (`DailyClosingService`)

- [ ] **T8.3 — Criar `service/DailyClosingService.java` implementando exatamente os 5 passos da Seção 4.2 de `business-rules-details.md`:**
  - Injetar `Clock` (UTC), `ChallengeDateUtils`, `StudyTimeoutService`, `StudySliceCalculator`, `StudySessionRepository`, `StudySliceRepository`, `ContentRepository`, `UserRepository`, `LedgerRepository`, `CalendarRepository`, `DailyJobRunRepository` e `TransactionTemplate`.
  - Manter lock de aplicação (`private final ReentrantLock closingLock = new ReentrantLock()`) e cache volátil (`private volatile LocalDate lastVerifiedClosedDate`) para tornar o *lazy catch-up* rápido (`O(1)` em memória quando `yesterdaySP` já foi fechado).
  - **`public List<String> runPendingDailyClosings()`:**
    1. Calcular `LocalDate yesterdaySP = challengeDateUtils.todaySP().minusDays(1)`.
    2. Fast-path sem lock: se `lastVerifiedClosedDate != null && !lastVerifiedClosedDate.isBefore(yesterdaySP)`, retornar `List.of()`.
    3. Adquirir `closingLock` (`try / finally`):
       - Rechecar `lastVerifiedClosedDate` dentro do lock.
       - Determinar `LocalDate startDate`:
         - Consultar `dailyJobRunRepository.findLastClosedDate()`.
         - Se presente: `startDate = lastClosed.plusDays(1)`.
         - Se ausente (`null`): consultar `userRepository.findEarliestNonExemptStudentCreatedAt()`. Se não houver nenhum `STUDENT` cadastrado, atualizar `lastVerifiedClosedDate = yesterdaySP` e retornar `List.of()`. Caso contrário, converter `earliestCreatedAt` para `America/Sao_Paulo` (`LocalDate`) e usar como `startDate`.
       - Para cada data $D$ de `startDate` até `yesterdaySP` (inclusive):
         - Se `!dailyJobRunRepository.isDateClosed(D.toString())`:
           - Executar `closeSingleDayInTransaction(D)` dentro de `transactionTemplate.executeWithoutResult(...)`.
           - Adicionar `D.toString()` à lista `diasFechados`.
       - Atualizar `lastVerifiedClosedDate = yesterdaySP`.
       - Retornar `diasFechados`.
  - **Método `closeSingleDayInTransaction(LocalDate D)` (Ordem estrita dos 5 passos dentro de transação SQLite única):**
    - Calcular corte exato do fim do dia $D$:  
      `Instant cutoffM = D.plusDays(1).atStartOfDay(ChallengeDateUtils.OFFICIAL_ZONE).toInstant();`  
      `String cutoffMIso = cutoffM.truncatedTo(ChronoUnit.SECONDS).toString();`  
      `String nowUtcIso = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString();`
    - **Passo 1 — Encerramento de sessões vencidas (2h) até $M$:**
      - Chamar `studyTimeoutService.processExpiredSessionsUpTo(cutoffM)` (ou versão interna na mesma transação).
    - **Passo 2 — Checkpoint de sessões `EM_ANDAMENTO` atravessando a meia-noite $M$:**
      - Buscar sessões via `findActiveSessionsWithCheckpointBefore(cutoffMIso)`.
      - Para cada sessão aberta iniciada antes de $M$:
        - Calcular fatias até $M$ via `studySliceCalculator.calculateSlices(startedAt, lastCheckpointAt, cutoffM, totalCreditedMinutes, maxSessionMinutes)`.
        - Para cada fatia `(refDate, delta)` com `delta > 0`:
          - Fazer `upsertSlice` em `study_session_daily_slices`.
          - Atualizar `users.balance_minutes += delta` e gravar `STUDY_CREDIT` em `hour_ledger` (`description = "Estudo de " + contentName + " (fechamento diário — " + delta + " min)"`).
        - Atualizar `study_sessions.last_checkpoint_at = cutoffMIso` e `total_credited_minutes += totalNewMinutes` **mantendo `status = 'EM_ANDAMENTO'`** (pois a sessão ainda está dentro das 2 horas!).
    - **Passo 3 — Concessão de bloqueios de 30 dias (antes da avaliação do desconto):**
      - Carregar todos os usuários elegíveis via `findActiveChallengeStudentsCreatedOnOrBefore(cutoffMIso)`.
      - Para cada aluno `u`:
        - `LocalDate nextGrant = LocalDate.parse(u.nextBlockGrantDate())`;
        - Enquanto `!nextGrant.isAfter(D)`:
          - `blockCards += 1`;
          - Gravar em `block_card_ledger`: `event_type = 'CYCLE_30_DAYS_GRANT'`, `delta_cards = +1`, `balance_after_cards = blockCards`, `reference_date = nextGrant.toString()`, `description = "Concessão automática de 1 bloqueio (ciclo de 30 dias)"`.
          - `nextGrant = nextGrant.plusDays(30)`.
    - **Passo 4 — Avaliação de desconto, bloqueio ou eliminação para cada aluno elegível `u`:**
      - Consultar `int studiedNetD = studySliceRepository.sumNetMinutesByUserAndDate(u.id(), D.toString())`.
      - Verificar `boolean isWeekend = (D.getDayOfWeek() == DayOfWeek.SATURDAY || D.getDayOfWeek() == DayOfWeek.SUNDAY)`.
      - Verificar `boolean isBeforeFirstDeduction = D.isBefore(LocalDate.parse(u.firstDeductionDate()))`.
      - **Ramo 1 (`isWeekend || isBeforeFirstDeduction`) — Sem Desconto:**
        - `deductedMinutes = 0`, `blockConsumed = 0`, `closingBalance = currentBalance`.
        - `calendarStatus = (studiedNetD >= 120) ? "VERDE" : "NEUTRO"`.
      - **Ramo 2 (Dia útil `Seg–Sex` com `D >= first_deduction_date`) — Desconto de `-120` min:**
        - `deductedMinutes = 120`.
        - `int newBalance = currentBalance - 120`.
        - Gravar em `hour_ledger`: `entry_type = 'DAILY_DEDUCTION'`, `reference_date = D.toString()`, `delta_minutes = -120`, `balance_after_minutes = newBalance`, `description = "Desconto diário obrigatório de dia útil (-2h 00min)"`.
        - **Se `newBalance < 0`:**
          - **Se `currentBlockCards >= 1` (Bloqueio salva o aluno!):**
            - `currentBlockCards -= 1`.
            - Gravar em `block_card_ledger`: `event_type = 'AUTO_CONSUME'`, `reference_date = D.toString()`, `delta_cards = -1`, `balance_after_cards = currentBlockCards`, `description = "Bloqueio gasto automaticamente para evitar eliminação"`.
            - `int compensation = -newBalance` (zera exatamente o saldo negativo — ex.: `-120` $\rightarrow$ `+120`; `-45` $\rightarrow$ `+45`).
            - Gravar em `hour_ledger`: `entry_type = 'BLOCK_CARD_COMPENSATION'`, `reference_date = D.toString()`, `delta_minutes = compensation`, `balance_after_minutes = 0`, `description = "Compensação automática por uso de 1 carta de bloqueio (saldo zerado)"`.
            - `currentBalance = 0`, `closingBalance = 0`, `blockConsumed = 1`, `calendarStatus = "VERMELHO"`.
          - **Senão (`currentBlockCards == 0` — Aluno eliminado!):**
            - `currentBalance = newBalance`, `closingBalance = newBalance`, `blockConsumed = 0`.
            - `newStatus = "ELIMINADO"`, `eliminatedAt = D.toString()`, `calendarStatus = "CAVEIRA"`.
            - *(Salvaguarda: caso exista alguma inconsistência prévia de sessão aberta deste usuário, encerrar como `FINALIZADA_ADMIN`.)*
        - **Senão (`newBalance >= 0`):**
          - `currentBalance = newBalance`, `closingBalance = newBalance`, `blockConsumed = 0`.
          - `calendarStatus = (studiedNetD >= 120) ? "VERDE" : "AMARELO"`.
      - Atualizar registro do usuário em `users` (`balance_minutes`, `block_cards`, `status`, `eliminated_at`, `next_block_grant_date`, `updated_at`).
      - Inserir registro consolidado em `daily_calendar_status`.
    - **Passo 5 — Registrar conclusão idempotente do dia $D$:**
      - Chamar `dailyJobRunRepository.recordCompletedRun(D.toString(), nowUtcIso, eligibleStudents.size())`.
      - Logar `INFO`: `"Fechamento diário concluído com sucesso: referenceDate={}, alunosProcessados={}"`.
  - Expor método `invalidateCache()` (ou resetar cache no `runPendingDailyClosings` quando chamado explicitamente pelo endpoint interno `/api/v1/internal/jobs/daily-closing`, garantindo que o endpoint sempre consulte o SQLite sem depender do cache volátil!).

---

### Bloco C — Scheduler, Endpoint Interno Protegido e Catch-Up Automático

- [ ] **T8.4 — Criar `scheduler/DailyClosingScheduler.java` e conectar `POST /api/v1/internal/jobs/daily-closing`:**
  - **`DailyClosingScheduler`:**
    - `@Scheduled(cron = "5 0 * * *", zone = "America/Sao_Paulo")`: executa `dailyClosingService.runPendingDailyClosingsForced()` às `00:00:05` no fuso oficial, com `try/catch` logando erro em `ERROR`.
    - `@EventListener(ApplicationReadyEvent.class)` (condicional via propriedade `app.jobs.run-catchup-on-startup: true`, permitindo desabilitar em testes que configuram cenários retroativos antes de disparar o fechamento): executa o catch-up pendente na inicialização do container.
  - **`InternalJobController.java`:**
    - Substituir o mock de `POST /api/v1/internal/jobs/daily-closing` pela chamada real a `dailyClosingService.runPendingDailyClosingsForced()`.
    - Retornar HTTP `200` com `DailyClosingJobResponse`:
      - Se `diasFechados` não vazio: `mensagem = "Fechamento diário executado com sucesso para " + diasFechados.size() + " dia(s)."`
      - Se `diasFechados` vazio: `mensagem = "Nenhum dia pendente para fechamento."`
    - Confirmar que o filtro/interceptor de segurança exige header `X-Internal-Job-Token` igual a `${INTERNAL_SCHEDULER_TOKEN}` (comparação em tempo constante via `MessageDigest.isEqual`), retornando `401 Unauthorized` se ausente ou inválido.

- [ ] **T8.5 — Integrar *Lazy Catch-Up* ordenado nas entradas críticas do sistema:**
  - Chamar `dailyClosingService.runPendingDailyClosings()` **antes** de `studyTimeoutService.processExpiredSessions()` no início de:
    - `DashboardService.getDashboard(...)`
    - `StudyService.startStudy(...)`
    - `StudyService.stopStudy(...)`
    - `AdminUserService.listUsers(...)`
    - `AdminUserService.reactivateUser(...)`
    - `AdminUserService.grantBlockCards(...)`
  - **Motivo:** Caso um container fique desligado/ocioso à meia-noite e um aluno ou admin abra o sistema às 08h da manhã, o fechamento do dia anterior ocorre automaticamente antes de exibir o dashboard ou permitir novas sessões — impedindo, por exemplo, que um aluno que deveria estar `ELIMINADO` inicie um estudo antes do fechamento rodar.

- [ ] **T8.6 — Revisar montagem do Calendário no `DashboardService` para dias consolidados, pré-início e pós-eliminação:**
  - Confirmar no `DashboardService.getDashboard(...)`:
    - Dias existentes em `daily_calendar_status` são retornados exatamente com `calendar_status`, `studied_net_minutes` e `block_consumed == 1`.
    - Para o dia de hoje (`todaySP`) ainda não fechado:
      - Se `status == 'ELIMINADO'`: retornar `NEUTRO` com `0` min (não exibe `EM_ABERTO` nem permite novas marcações).
      - Se `status == 'ATIVO'` e `todayMinutes >= 120`: retornar `VERDE`.
      - Se `status == 'ATIVO'` e `todayMinutes < 120`: retornar `EM_ABERTO`.
    - Para dias futuros ou anteriores ao ingresso sem registro em `daily_calendar_status`: retornar `NEUTRO`.

---

### Bloco D — Polimento de Estados de Bloqueio e Eliminação no Frontend

- [ ] **T8.7 — Revisar e validar renderização de todos os estados do Calendário, Bloqueios e Eliminação na Home:**
  - **`OffensiveCalendar.tsx`:**
    - Confirmar tooltips em PT-BR exatos conforme `layout-details.md` Seção 1.1:
      - `VERDE`: `"Meta cumprida: Xh YYmin estudados"`
      - `AMARELO`: `"Coberto pelo banco de horas (Xh YYmin estudados)"`
      - `VERMELHO`: `"Bloqueio de ofensiva gasto (-2h sem saldo)"` (com ícone `ShieldAlert`)
      - `CAVEIRA`: `"Desafio perdido neste dia (saldo negativo sem bloqueio)"` (com fundo grafite `bg-slate-800` e ícone `Skull`)
      - `NEUTRO`: `"Dia sem desconto (fim de semana / pré-início)"`
      - `EM_ABERTO`: `"Dia atual em andamento (Xh YYmin até agora)"`
    - Garantir que o contador **`Bloqueios de Ofensiva: {usuario.bloqueios}`** atualize imediatamente após fechamento ou concessão.
  - **`StatusBanners.tsx`, `OnlineStudentsSection.tsx` e `AuthContext.tsx`:**
    - Confirmar que, quando `dashboard.usuario.status === 'ELIMINADO'`, o banner escuro exibe a data real `formatDatePTBR(dashboard.usuario.dataEliminacao)` e o botão **`Iniciar estudo`** permanece completamente oculto.
    - Sincronizar o usuário no `AuthContext` caso `dashboard.usuario.status` ou `dashboard.usuario.bloqueios` mude em relação ao estado atual do `AuthContext` (garantindo que o badge `Eliminado` / `Ativo` no `AppHeader` reflita mudanças automáticas do fechamento diário sem precisar fazer logout/login).

---

### Bloco E — Suíte Abrangente de Testes Automatizados e Build Integrado

- [ ] **T8.8 — Criar suíte completa de testes de integração (`DailyClosingIntegrationTest` com `@SpringBootTest` + `MockMvc`):**
  - Cobrir obrigatoriamente **todos os 11 cenários** abaixo com datas reais do calendário e SQLite temporário:
    1. **Dia útil `VERDE`:** Aluno estudou `120` min (saldo `120`) em uma segunda-feira $\rightarrow$ fechamento aplica `-120`, saldo final `0`, `calendar_status = 'VERDE'`, `block_cards` inalterado (`1`).
    2. **Dia útil `AMARELO` (coberto pelo banco):** Aluno tinha `240` min de saldo (4h), estudou `0` min na terça-feira $\rightarrow$ fechamento aplica `-120`, saldo final `120` (`2h`), `calendar_status = 'AMARELO'`, `block_cards` inalterado (`1`).
    3. **Dia útil `VERMELHO` — Bloqueio salva aluno com `-2h` exatas:** Aluno tinha saldo `0` e `1` bloqueio, não estudou na quarta-feira $\rightarrow$ `-120` leva a `-120` $\rightarrow$ consome `1` bloqueio (`block_cards = 0`), compensa `+120` (`BLOCK_CARD_COMPENSATION`), saldo final **`0`**, `status = 'ATIVO'`, `calendar_status = 'VERMELHO'`, `block_consumed = 1`.
    4. **Dia útil `VERMELHO` — Bloqueio salva aluno com saldo negativo parcial (`-45` min):** Aluno estudou `75` min (saldo `75`) e tem `1` bloqueio $\rightarrow$ `-120` leva a `-45` $\rightarrow$ consome `1` bloqueio, compensa `+45`, saldo final **`0`**, `calendar_status = 'VERMELHO'`.
    5. **Dia útil `CAVEIRA` — Eliminação sem bloqueios:** Aluno com saldo `0` e `0` bloqueios não estuda na quinta-feira $\rightarrow$ `-120` leva a `-120`, `status = 'ELIMINADO'`, `eliminated_at = D`, `calendar_status = 'CAVEIRA'`. Tentar `POST /api/v1/studies/start` retorna `403 Forbidden`; login (`POST /api/v1/auth/login`) continua retornando `200 OK`.
    6. **Fim de Semana (Sábado e Domingo) — Sem Desconto:** Aluno com saldo `0` e `0` bloqueios não estuda no sábado (`NEUTRO`, saldo continua `0`, continua `ATIVO`) e estuda `130` min no domingo (`VERDE`, saldo sobe para `130`, `deducted_minutes = 0`).
    7. **Isenção no Dia do Cadastro (`first_deduction_date`):** Aluno cadastrado na sexta-feira não estuda na própria sexta $\rightarrow$ fechamento da sexta marca `NEUTRO` sem desconto (`balance = 0`, `block_cards = 1`); primeiro desconto ocorre apenas na segunda-feira seguinte.
    8. **Acúmulo de Bloqueios a cada 30 dias:** Aluno criado em dia $D_0$ com `1` bloqueio chega a $D_0 + 30$ (mesmo sem gastar o primeiro) $\rightarrow$ recebe `+1` bloqueio (`block_cards = 2`, `CYCLE_30_DAYS_GRANT` em `block_card_ledger`, `next_block_grant_date = D_0 + 60`). Validar também cenário em que o bloqueio de 30 dias é concedido no mesmo dia útil em que o saldo ficaria negativo, salvando o aluno no Passo 4!
    9. **Sessão `EM_ANDAMENTO` atravessando a meia-noite no fechamento:** Sessão iniciada às `23:20:00` de dia útil $D$ (com saldo prévio `80` min) $\rightarrow$ fechamento de $D$ faz checkpoint até `00:00:00` creditando `+40` min em $D$ (total `120` min), mantém a sessão `EM_ANDAMENTO`, aplica `-120`, termina com saldo `0` e dia $D$ marcado como `AMARELO` (estudou `40` min em $D$, coberto pelo banco) sem gastar bloqueio!
    10. **Idempotência + Segurança do Endpoint Interno:** Chamar `POST /api/v1/internal/jobs/daily-closing` sem header `X-Internal-Job-Token` retorna `401`; com token válido fecha dias pendentes; segunda chamada consecutiva retorna `diasFechados = []` sem descontar novamente.
    11. **Reativação Pós-Eliminação Real:** Usuário eliminado no cenário 5 é reativado pelo `MASTER` via `POST /api/v1/admin/users/{id}/reactivate` $\rightarrow$ saldo `-120` zera para `0`, status volta para `ATIVO`, `first_deduction_date` vai para o próximo dia útil e o aluno consegue novamente chamar `POST /api/v1/studies/start` (`201 Created`).
  - Executar `./mvnw test` em `./codebase/backend` e confirmar 100% de aprovação (regressão completa das Sprints 1–8).

- [ ] **T8.9 — Validar lint/build do Frontend e execução integrada via `docker compose up --build -d`:**
  - Executar `npm run lint` e `npm run build` em `./codebase/frontend` sem erros.
  - Subir containers com `docker compose up --build -d` e verificar saúde nos logs.

---

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 9)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo (utilizando um aluno de teste no banco local para simular fechamentos reais de dias passados sem precisar esperar dias reais):

1. **Subir o Ambiente Atualizado:**
   - Executar `docker compose up --build -d` na raiz do repositório.
2. **Criar um Aluno de Teste para Simulação de Dias Passados:**
   - Cadastrar o aluno `teste_bloqueio` em `http://localhost:3000/cadastro` (nasce com saldo `0h 00min` e `1` bloqueio).
3. **Simular Retroativamente 3 Dias Passados (Ex.: Quinta, Sexta e Sábado) e Disparar o Fechamento Real:**
   - O Programador deve fornecer os comandos exatos para o humano rodar via `docker compose exec backend sqlite3 /data/cuiudo.db ...` ajustando apenas para o aluno `teste_bloqueio`:
     - Retroagir `created_at` e `first_deduction_date` para 4 dias úteis/corridos atrás (incluindo pelo menos 2 dias úteis e 1 dia de fim de semana, limpando `daily_job_runs` apenas desses dias de teste).
   - Disparar o endpoint real com o token do `.env`:
     ```bash
     # 1) Teste sem token -> deve retornar 401
     curl -i -X POST http://localhost:8080/api/v1/internal/jobs/daily-closing

     # 2) Execução real com token -> deve retornar 200 listando os dias fechados
     curl -i -X POST http://localhost:8080/api/v1/internal/jobs/daily-closing \
       -H "X-Internal-Job-Token: <SEU_INTERNAL_SCHEDULER_TOKEN>"
     ```
   - Disparar o comando #2 **uma segunda vez** e confirmar que retorna `"diasFechados": []` (idempotência validada).
4. **Conferir Visualmente na Home (`http://localhost:3000/`) Logado como `teste_bloqueio`:**
   - **Fim de semana (Sábado/Domingo):** aparece **Neutro** (cinza), sem desconto e sem consumo de bloqueio.
   - **1º Dia útil sem estudar:** aparece **Vermelho** (ícone escudo), gastou o único bloqueio (`1` $\rightarrow$ `0`) e zerou o saldo (`0h 00min`), salvando o aluno.
   - **2º Dia útil sem estudar (agora com `0` bloqueios):** aparece com a **Caveira** (`CAVEIRA`), aluno passa para **`ELIMINADO`** com saldo `-2h 00min`.
   - Confirmar que `teste_bloqueio` **consegue fazer login**, visualiza o **banner escuro de eliminação** com a data correta, vê o badge **`Eliminado`** no cabeçalho e **não vê o botão `"Iniciar estudo"`**.
   - Passar o mouse sobre cada quadrado colorido no calendário e conferir que todos os tooltips estão em PT-BR com os textos exatos.
5. **Validar Reativação pelo Administrador (`admin`):**
   - Logar como `admin`, ir em **`Usuários`** (`/admin/usuarios`), localizar `teste_bloqueio` (badge `Eliminado`) e clicar em **`Reativar`** (opcionalmente concedendo `+1` bloqueio extra e informando o motivo).
   - Logar novamente como `teste_bloqueio` e confirmar que o saldo voltou para `0h 00min`, o banner de eliminação sumiu e o botão **`Iniciar estudo`** reapareceu e funciona normalmente.
   - *(Opcional: remover `teste_bloqueio` ao final para manter o banco local limpo.)*

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.8`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint8_logs.md`.
3. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-8): motor de fechamento diario, mecanismo de bloqueios e eliminacao automatica (v0.1.8)"
   git tag -a v0.1.8 -m "Sprint 8 concluída e validada - Mecanismo de Bloqueio e Fechamento Diário"
   git push origin main --follow-tags
   ```