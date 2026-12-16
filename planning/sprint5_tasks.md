# Sprint 5 — Home e Sessões de Estudo (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.5` (anterior `0.1.4` $\rightarrow$ tag `v0.1.5`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/business-rules-details.md` (Seções 1, 3.1, 3.2, 3.4, 4.3 e 7.1–7.4 — sessões de estudo, fatiamento na meia-noite, consultas SQL da Home)  
> - `especification/architecture-details.md` (Seções 4.3, 5 e 7.2/7.3 — contratos de Dashboard, Conteúdos e Sessões)  
> - `especification/layout-details.md` (Seções 1.1, 3.3 e 3.4 — Home, Calendário, Banco de Horas, Top 3, Tabela Online e Modal Iniciar Estudo)  
> - `planning/sprint4_logs.md` (estado atual da autenticação e SQLite)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Substituir os dados mockados da Home e do fluxo de estudo por **persistência real em SQLite**, entregando o dashboard real (banco de horas, Top 3 conteúdos, calendário mensal — ainda sem dias fechados automaticamente — e tabela `"Cuiudos estudando"` ao vivo) e a **funcionalidade completa de iniciar estudo, escolher conteúdo e finalizar estudo**, incluindo o algoritmo determinístico de divisão na virada da meia-noite (`America/Sao_Paulo`).
* **Entregável:**
  * Visualização real do calendário mensal do usuário (com dias passados ainda vazios e estado ao vivo do dia corrente).
  * Fluxo completo e funcional de iniciar estudo, escolher conteúdo do banco de dados e finalizar estudo com crédito real no banco de horas e no ranking Top 3.
  * Tabela `"Cuiudos estudando"` refletindo sessões `EM_ANDAMENTO` reais de todos os usuários.
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** implementar CRUD administrativo de adição/remoção de conteúdos (`/api/v1/admin/contents/*`) — pertence à **Sprint 6** (utilizar apenas um seeder inicial de conteúdos para destravar o seletor de estudo nesta sprint).
  * **NÃO** implementar o worker de desligamento automático de 2 horas nem o alerta visual/sonoro no frontend — pertencem à **Sprint 7** (o cálculo manual de `stop` já respeita o teto de 120 min, mas a desconexão automática e o som ficam para a Sprint 7).
  * **NÃO** implementar o fechamento diário automático (`23:59:59`), desconto de `-2h`, consumo automático de bloqueios nem concessão de 30 dias — pertencem à **Sprint 8**.
  * **NÃO** implementar remoção de horas/encerramento forçado pelo admin (`/api/v1/admin/sessions/*`) nem auditoria real (`/api/v1/admin/audit-logs`) — pertencem à **Sprint 9**.
  * **NÃO** implementar Cookies `HttpOnly`, GCS Vault nem Menu Mobile Drawer — pertencem à **Sprint 10**.

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Catálogo Inicial de Conteúdos e Exceções de Domínio

- [x] **T5.1 — Criar exceções de domínio e mapeá-las no `GlobalExceptionHandler`:**
  - Criar sob `br.com.cuiudo.desafio.exception`:
    - `DomainNotFoundException` $\rightarrow$ HTTP `404` (`RECURSO_NAO_ENCONTRADO`).
    - `DomainConflictException` $\rightarrow$ HTTP `409` (`CONFLITO_REGRA_NEGOCIO`).
    - `DomainForbiddenException` $\rightarrow$ HTTP `403` (`OPERACAO_NAO_PERMITIDA`).
    - `DomainBadRequestException` $\rightarrow$ HTTP `400` (`REGRA_NEGOCIO_INVALIDA`).
  - Garantir que todas retornam o payload padronizado `ApiErrorResponse` em PT-BR com log `WARN` e `correlationId`.

- [x] **T5.2 — Criar `ContentRepository`, `DefaultContentSeeder` e conectar `GET /api/v1/contents`:**
  - `repository/ContentRepository.java` (JDBC):
    - `findAllActive()`: `SELECT id, name, is_active, created_at FROM contents WHERE is_active = 1 ORDER BY name ASC`.
    - `findActiveById(Long id)`: busca conteúdo com `is_active = 1`.
    - `countAll()`: `SELECT COUNT(*) FROM contents`.
    - `insert(String name, Long createdByUserId, String createdAt)`.
  - `config/DefaultContentSeeder.java` (`ApplicationRunner`, anotado com `@Order(2)` após `MasterUserSeeder` com `@Order(1)`):
    - Executar **somente** se `contentRepository.countAll() == 0`.
    - Buscar o `id` do usuário `MASTER` e inserir 5 conteúdos iniciais de exemplo (`AOC`, `ASDL`, `ALC`, `Cálculo I`, `Engenharia de Software`), permitindo validar o fluxo de estudo nesta sprint (na Sprint 6 o Master poderá adicionar/remover livremente).
    - Logar `INFO` informando a carga inicial do catálogo.
  - Atualizar `ContentController.java` (`GET /api/v1/contents`) para retornar os conteúdos reais de `ContentRepository.findAllActive()`.

---

### Bloco B — Algoritmo Determinístico de Fatiamento e Repositórios de Estudo / Dashboard

- [x] **T5.3 — Criar `service/StudySliceCalculator.java` (Divisão Determinística na Virada do Dia):**
  - Implementar exatamente a fórmula definida em `business-rules-details.md` Seção 3.4:
    - $\text{cumMinutes}(t) = \min\left(120,\ \left\lfloor \frac{\text{secondsBetween}(\text{started\_at}, t)}{60} \right\rfloor\right)$
  - Criar método puro:
    - `List<DailySliceDelta> calculateSlices(Instant startedAt, Instant lastCheckpointAt, Instant targetTime, int alreadyCreditedMinutes)`
  - Regras obrigatórias:
    - Calcular `effectiveEnd = min(targetTime, startedAt.plus(120, ChronoUnit.MINUTES))`.
    - Se `!effectiveEnd.isAfter(lastCheckpointAt)`, retornar lista vazia.
    - Converter `lastCheckpointAt` e `effectiveEnd` para `ZoneId.of("America/Sao_Paulo")`.
    - Se estiverem no mesmo dia calendário $D$: calcular $\Delta = \text{cumMinutes}(effectiveEnd) - alreadyCreditedMinutes$; se $\Delta > 0$, adicionar `DailySliceDelta(D, delta)`.
    - Se cruzarem a meia-noite $M = (D + 1)\text{ 00:00:00 America/Sao\_Paulo}$ (em UTC):
      1. Parte 1 (dia $D$): $\Delta_1 = \text{cumMinutes}(M) - alreadyCreditedMinutes$; se $\Delta_1 > 0$, adicionar `DailySliceDelta(D, delta1)` e somar ao acumulador.
      2. Parte 2 (dia $D+1$): $\Delta_2 = \text{cumMinutes}(effectiveEnd) - (alreadyCreditedMinutes + \Delta_1)$; se $\Delta_2 > 0$, adicionar `DailySliceDelta(D + 1, delta2)`.
  - Garantir que `Clock` seja injetável via `@Bean Clock` (UTC) no `StudyService` e `DashboardService` para permitir testes determinísticos.

- [x] **T5.4 — Criar `repository/StudySessionRepository.java` e `repository/StudySliceRepository.java`:**
  - `StudySessionRepository`:
    - `findActiveByUserId(Long userId)` (`WHERE user_id = ? AND status = 'EM_ANDAMENTO'`).
    - `insertActive(Long userId, Long contentId, String startedAtIso)` retornando o `id` gerado.
    - `finishSession(Long sessionId, String status, String endedAtIso, String lastCheckpointIso, int totalCreditedMinutes, String updatedAtIso)`.
    - `findAllActiveWithUserAndContent()`: implementar exatamente a consulta SQL da Seção 7.3 de `business-rules-details.md` (`ORDER BY ss.started_at ASC`).
  - `StudySliceRepository`:
    - `upsertSlice(Long sessionId, Long userId, Long contentId, String referenceDate, int deltaMinutes, String nowIso)`:
      - `INSERT INTO study_session_daily_slices (...) VALUES (...) ON CONFLICT(session_id, reference_date) DO UPDATE SET credited_minutes = credited_minutes + excluded.credited_minutes, updated_at = excluded.updated_at`.
    - `findTop3ContentsByUser(Long userId)`: implementar exatamente a consulta SQL da Seção 7.2 de `business-rules-details.md`.
    - `sumNetMinutesByUserAndDate(Long userId, String referenceDate)`: implementar exatamente a consulta SQL 2 da Seção 7.4 de `business-rules-details.md`.

- [x] **T5.5 — Criar `repository/CalendarRepository.java`:**
  - `findClosedDaysByUserAndMonth(Long userId, String monthStart, String monthEnd)`: implementar exatamente a consulta SQL 1 da Seção 7.4 de `business-rules-details.md` lendo `daily_calendar_status`.

---

### Bloco C — Serviços Reais (`StudyService` e `DashboardService`) e Controllers

- [x] **T5.6 — Implementar `service/StudyService.java` e atualizar `StudyController.java`:**
  - **`startStudy(Long userId, StartStudyRequest request)` (`@Transactional`):**
    1. Carregar usuário ativo (`deleted_at IS NULL`). Se `status == 'ELIMINADO'`, lançar `DomainForbiddenException("Você foi eliminado do desafio e não pode iniciar novas sessões de estudo.")`.
    2. Validar que o `contentId` existe e está ativo (`is_active == 1`); senão lançar `DomainNotFoundException("Conteúdo não encontrado ou inativo.")`.
    3. Verificar se já existe sessão `EM_ANDAMENTO` para `userId` (além de capturar `DataIntegrityViolationException` do índice único parcial `ux_active_study_session_user`); se existir, lançar `DomainConflictException("Você já possui uma sessão de estudo em andamento.")`.
    4. Inserir nova sessão em `study_sessions` (`started_at = nowUtc`, `last_checkpoint_at = nowUtc`, `status = 'EM_ANDAMENTO'`, `total_credited_minutes = 0`).
    5. Logar `INFO` (`userId`, `sessionId`, `contentId`) e retornar `StartStudyResponse` com `limiteEm = startedAt + 120 min` (HTTP `201 Created`).
  - **`stopStudy(Long userId)` (`@Transactional`):**
    1. Buscar sessão `EM_ANDAMENTO` do usuário; se ausente, lançar `DomainNotFoundException("Você não possui nenhuma sessão de estudo em andamento.")`.
    2. Calcular `effectiveEnd = min(nowUtc, startedAt + 120 min)`.
    3. Chamar `studySliceCalculator.calculateSlices(startedAt, lastCheckpointAt, effectiveEnd, totalCreditedMinutes)`.
    4. Carregar o saldo atual do usuário (`balance_minutes`) e o nome do conteúdo.
    5. Para cada fatia `DailySliceDelta(refDate, delta)` com `delta > 0`:
       - Fazer `upsertSlice` em `study_session_daily_slices`.
       - Atualizar `runningBalance += delta` e gravar `STUDY_CREDIT` em `hour_ledger` (`reference_date = refDate`, `delta_minutes = delta`, `balance_after_minutes = runningBalance`, `session_id = session.id`, `description = "Estudo de " + contentName + " (" + delta + " min)"`).
    6. Se o total de novos minutos (`totalNewMinutes`) for `> 0`, atualizar `users.balance_minutes = runningBalance` e `updated_at = nowUtc`.
    7. Finalizar `study_sessions` com `status = 'FINALIZADA_MANUAL'`, `ended_at = effectiveEnd`, `last_checkpoint_at = effectiveEnd`, `total_credited_minutes = session.totalCreditedMinutes + totalNewMinutes`.
    8. Montar mensagem amigável em PT-BR:
       - Se `totalNewMinutes > 0`: `"Sessão finalizada com sucesso! +" + formatMinutes(totalNewMinutes) + " creditados no seu banco de horas."`
       - Se `totalNewMinutes == 0`: `"Sessão finalizada. Como durou menos de 1 minuto completo, nenhum minuto foi contabilizado."`
    9. Logar `INFO` e retornar `200 OK` (`StopStudyResponse`).
  - *(Obs.: Manter `POST /api/v1/studies/{sessionId}/ack-timeout` pronto como no-op/preparado até a Sprint 7).*

- [x] **T5.7 — Implementar `service/DashboardService.java` e atualizar `DashboardController.java`:**
  - **`getDashboard(Long userId, Integer ano, Integer mes)`:**
    1. Determinar `todaySP = challengeDateUtils.todaySP()`. Se `ano`/`mes` nulos, usar ano e mês de `todaySP`.
    2. Carregar usuário real (`UserSummaryResponse` com `saldoFormatado`, `bloqueios`, `status`, `dataEliminacao`).
    3. Carregar sessão ativa do usuário (`ActiveSessionResponse` ou `null`), calculando `minutosDecorridos = min(120, max(0, floor((now - startedAt)/60)))` e `tempoFormatado = HH:MM`.
    4. Definir `alertaTimeoutPendente = null` (será implementado na Sprint 7).
    5. Montar `CalendarMonthResponse` para `(ano, mes)`:
       - Consultar `daily_calendar_status` do mês (`monthStart` a `monthEnd`).
       - Percorrer todos os dias do mês (`1` até `lengthOfMonth`):
         - Se o dia já constar em `daily_calendar_status`, usar o registro consolidado (`VERDE`, `AMARELO`, `VERMELHO`, `CAVEIRA`, `NEUTRO`).
         - Senão, se o dia for igual a `todaySP` e o usuário estiver `ATIVO`:
           - Calcular `todayMinutes = studySliceRepository.sumNetMinutesByUserAndDate(userId, todaySP)` + minutos decorridos ainda não fatiados de hoje da eventual sessão ativa.
           - Se `todayMinutes >= 120`: status provisório `VERDE`; senão: status `EM_ABERTO`.
         - Para demais dias sem fechamento: retornar `NEUTRO` com `0` minutos.
    6. Carregar `topConteudos` reais (`studySliceRepository.findTop3ContentsByUser(userId)`), numerando `posicao` de `1` a `3` e formatando `tempoFormatado` (`Xh YYmin`).
    7. Carregar `alunosOnline` reais (`studySessionRepository.findAllActiveWithUserAndContent()`), calculando para cada um `minutosDecorridos` (limitado a `120`) e `tempoFormatado` (`HH:MM`).
  - Criar utilitário `service/TimeFormatUtils.java` para padronizar `formatHoursMinutes(int)` (`"4h 00min"`, `"-1h 30min"`) e `formatHHMM(int)` (`"01:58"`).

---

### Bloco D — Integração Real da Home e Fluxo de Estudo no Frontend

- [x] **T5.8 — Conectar a página Home (`src/app/(authenticated)/page.tsx`) ao dashboard real com revalidação automática:**
  - Configurar `useSWR(['/dashboard', ano, mes], ...)` com:
    - `refreshInterval: 15000` (atualiza a lista `"Cuiudos estudando"` e tempos online automaticamente a cada 15s).
    - `revalidateOnFocus: true`.
  - Tratar estado de erro de rede com botão `"Tentar novamente"`.
  - Passar `onRefreshDashboard={() => mutate()}` para os componentes filhos após iniciar ou finalizar estudo.

- [x] **T5.9 — Implementar cronômetro tabular ao vivo (`HH:MM`) no banner ativo e na tabela online:**
  - Criar hook `src/hooks/useElapsedMinutes.ts` que recebe `iniciadaEm: string` (ISO-8601 UTC) e atualiza a cada `5` ou `10` segundos calculando `Math.min(120, Math.max(0, Math.floor((Date.now() - Date.parse(iniciadaEm)) / 60000)))`.
  - Exibir no banner `"Estudando agora"` o tempo ao vivo em `HH:MM` (`tabular-nums`) e barra de progresso de `0%` a `100%` (base `120` min), além do horário previsto de limite (`limiteEm`).
  - Exibir na tabela `"Cuiudos estudando"` o tempo ao vivo atualizado em `HH:MM` para cada aluno online.

- [x] **T5.10 — Conectar `StartStudyModal.tsx`, `StatusBanners.tsx` e `OnlineStudentsSection.tsx` às mutações reais:**
  - **`StartStudyModal`:**
    - Buscar conteúdos ativos reais via `GET /api/v1/contents` sempre que o modal abrir.
    - Ao clicar em **`Confirmar início`**: desabilitar botão (`"Iniciando..."`), chamar `POST /api/v1/studies/start`, fechar o modal, exibir toast `"Sessão de estudo iniciada!"` e acionar `mutate()` imediato do dashboard.
    - Se o backend retornar `409` ou `403`, exibir toast de erro com `err.message` em PT-BR e revalidar o dashboard.
  - **`Finalizar estudo` (no banner e/ou cabeçalho da seção online):**
    - Desabilitar botão durante a requisição (`"Finalizando..."`), chamar `POST /api/v1/studies/stop`, exibir toast com `response.mensagem` retornado pelo backend, acionar `mutate()` do dashboard e `refreshUser()` do `AuthContext`.
  - **Estado `ELIMINADO`:**
    - Confirmar que se `dashboard.usuario.status === 'ELIMINADO'`, o banner escuro de eliminação é renderizado no topo e o botão `"Iniciar estudo"` **não** é renderizado no DOM.

---

### Bloco E — Testes Automatizados e Validação Integrada

- [ ] **T5.11 — Criar testes unitários de domínio (`StudySliceCalculatorTest`):** *(testes escritos; execução via Maven pendente por indisponibilidade de DNS para baixar Maven)*
  - Cobrir obrigatoriamente:
    1. Sessão de `59` segundos $\rightarrow$ `0` minutos (lista vazia).
    2. Sessão de `45m 50s` no mesmo dia $\rightarrow$ `45` minutos em $D$.
    3. Sessão atravessando meia-noite (`23:10:30` de `2026-12-10` até `00:40:20` de `2026-12-11` em `America/Sao_Paulo`) $\rightarrow$ `49` min em `2026-12-10` e `40` min em `2026-12-11` (total `89` min).
    4. Sessão com duração maior que 2h cruzando meia-noite (`22:00:30` de `2026-12-10` até `01:15:00` de `2026-12-11`) $\rightarrow$ teto exato de `120` min (`119` min em `2026-12-10` + `1` min em `2026-12-11`).
    5. Retomada a partir de `lastCheckpointAt` já parcial (simulando checkpoint prévio sem dupla contagem).

- [ ] **T5.12 — Criar testes de integração (`StudyAndDashboardIntegrationTest` com `@SpringBootTest` + `MockMvc`):** *(testes escritos; execução via Maven pendente por indisponibilidade de DNS para baixar Maven)*
  - Cobrir obrigatoriamente:
    1. `GET /api/v1/contents` retorna os conteúdos ativos carregados pelo seeder.
    2. `POST /api/v1/studies/start` cria sessão real (`201`) e `GET /api/v1/dashboard` retorna `sessaoAtiva` e o aluno em `alunosOnline`.
    3. Segunda chamada simultânea a `POST /api/v1/studies/start` pelo mesmo usuário retorna `409 Conflict`.
    4. Dois alunos diferentes iniciam estudo simultaneamente e ambos aparecem em `alunosOnline` ordenados por início.
    5. `POST /api/v1/studies/stop` (usando `Clock` ajustável ou `started_at` retroativo em teste para simular `65` minutos) credita `+65` min em `users.balance_minutes`, grava `STUDY_CREDIT` em `hour_ledger`, grava `study_session_daily_slices`, atualiza `topConteudos` (`1º Lugar` com `1h 05min`) e remove o aluno de `alunosOnline`.
    6. Ao somar `>= 120` min no dia atual, o dia corrente no calendário do dashboard muda de `EM_ABERTO` para `VERDE`.
    7. Usuário com `status = 'ELIMINADO'` recebe `403 Forbidden` ao tentar iniciar estudo.
  - Executar `./mvnw test` e confirmar 100% de aprovação.

- [ ] **T5.13 — Validar build do Frontend e execução integrada via `docker compose up --build -d`:** *(pendente: npm install não concluiu no ambiente executor e Docker não está instalado nele)*
  - Executar `npm run lint` e `npm run build` em `./codebase/frontend` sem erros.
  - Subir containers com `docker compose up --build -d` e verificar saúde de ambos os serviços.

---

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 6)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Subir o Ambiente Atualizado:**
   - Executar `docker compose up --build -d` na raiz do repositório.
   - Conferir nos logs do backend que o `DefaultContentSeeder` criou os conteúdos iniciais (caso a tabela estivesse vazia).
2. **Validar Home Inicial Real (Aluno Novo):**
   - Fazer login com um aluno (ou cadastrar um novo aluno em `/cadastro`).
   - Confirmar na Home (`/`):
     - `BANCO DE HORAS` exibindo `0h 00min`.
     - `Bloqueios de Ofensiva: 1`.
     - `Conteúdos mais estudados:` exibindo estado vazio (`"Você ainda não registrou horas de estudo."`).
     - Calendário mensal sem dias fechados passados e o dia de hoje destacado como **Em Aberto** (borda tracejada vermelha).
     - Tabela `"Cuiudos estudando"` vazia.
3. **Validar Início de Estudo e Presença Online em Tempo Real:**
   - Clicar em **`Iniciar estudo`** (acima da tabela `"Cuiudos estudando"`).
   - Confirmar que o modal carrega os conteúdos reais do SQLite (`AOC`, `ASDL`, `ALC`, etc.).
   - Selecionar `AOC` e clicar em **`Confirmar início`**.
   - Confirmar que:
     - O banner verde `"Estudando agora: AOC"` aparece no topo com cronômetro `00:00`.
     - O botão acima da tabela muda para **`Finalizar estudo`**.
     - O aluno aparece listado na tabela `"Cuiudos estudando"`.
4. **Validar Múltiplos Usuários Online Simultaneamente:**
   - Abrir uma janela anônima do navegador, logar com outro usuário (ex.: `admin` ou um segundo aluno) e acessar `/`.
   - Confirmar que o primeiro aluno já aparece em `"Cuiudos estudando"` estudando `AOC`.
   - Iniciar uma sessão com outro conteúdo no segundo navegador e confirmar que ambos aparecem na tabela (após até 15s ou recarga).
5. **Validar Finalização, Crédito de Minutos e Persistência:**
   - Aguardar pelo menos **1 minuto completo** (ex.: `1m 10s`) na sessão do primeiro aluno.
   - Clicar em **`Finalizar estudo`** e confirmar:
     - Toast em PT-BR informando `+1 min` (ou `+0h 01min`) creditado.
     - `BANCO DE HORAS` atualizado para `0h 01min`.
     - Bloco `"Conteúdos mais estudados:"` exibindo `1º Lugar: AOC — 0h 01min`.
     - Aluno removido da tabela `"Cuiudos estudando"`.
   - Pressionar **`F5`** (recarregar a página) e confirmar que `0h 01min` e `1º Lugar: AOC` permanecem persistidos no banco SQLite.
6. **Validar Navegação do Calendário:**
   - Clicar nos botões `<` e `>` do calendário e confirmar que o mês/ano muda corretamente sem erros.

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.5`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint5_logs.md`.
3. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-5): dashboard real, calendario e fluxo completo de sessoes de estudo (v0.1.5)"
   git tag -a v0.1.5 -m "Sprint 5 concluída e validada - Home e Sessões de Estudo"
   git push origin main --follow-tags
   ```