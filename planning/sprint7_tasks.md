# Sprint 7 — Detalhes: Lógica de Proteção 2h e Aviso Sonoro (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.7` (anterior `0.1.6` $\rightarrow$ tag `v0.1.7`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/business-rules-details.md` (Seções 3.3, 3.4, 7.5 e 8 — limite de 2 horas, fatiamento na meia-noite, consulta de sessões elegíveis e resiliência SQLite/Cloud Run)  
> - `especification/architecture-details.md` (Seções 4.2, 5, 7.2 e 7.3 — `alertaTimeoutPendente` e `ack-timeout`)  
> - `especification/layout-details.md` (Seções 3.3, 3.4 e 5.3 — Banner de Sessão Ativa, Modal 2 de Alerta de 2h e mitigação de bloqueio de autoplay sonoro)  
> - `planning/sprint6_logs.md` (estado atual do codebase)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Implementar a lógica completa de proteção contra sessões contínuas superiores a **2 horas (`120` minutos)** — no backend (encerramento automático via scheduler + *lazy catch-up*, fatiamento seguro, crédito de saldo e confirmação `ack-timeout`) e no frontend (monitoramento do limite, aviso visual em modal de alta prioridade e aviso sonoro via Web Audio API) — exigindo que o aluno inicie manualmente uma nova sessão caso deseje continuar estudando.
* **Entregável:**
  * Desligamento automático confiável de qualquer sessão que atinja `120` minutos (`2 horas`), com crédito exato no banco de horas e no Top 3.
  * Alerta visual em modal destacado + aviso sonoro audível + indicação no título da aba do navegador, com confirmação persistida (`ack-timeout`) para não repetir após `F5`.
  * Possibilidade imediata de iniciar uma nova sessão de estudo após o encerramento automático.
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** implementar fechamento diário às `23:59:59`, desconto automático de `-2h`, concessão de bloqueios de 30 dias, consumo automático de bloqueios nem eliminação (`CAVEIRA`) — pertencem à **Sprint 8**.
  * **NÃO** implementar remoção de horas/encerramento forçado de sessões pelo admin (`/api/v1/admin/sessions/*`) nem listagem real de auditoria (`/api/v1/admin/audit-logs`) — pertencem à **Sprint 9**.
  * **NÃO** implementar Cookies `HttpOnly`, GCS Vault nem Menu Mobile Drawer — pertencem à **Sprint 10**.

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Parametrização Segura e Repositório de Sessões Expiradas

- [x] **T7.1 — Parametrizar teto da sessão e intervalo do scheduler no `application.yml` e `.env.example`:**
  - Adicionar em `codebase/backend/src/main/resources/application.yml`:
    ```yaml
    app:
      study:
        max-session-minutes: ${APP_STUDY_MAX_SESSION_MINUTES:120}
        timeout-check-ms: ${APP_STUDY_TIMEOUT_CHECK_MS:30000}
    ```
  - Documentar `APP_STUDY_MAX_SESSION_MINUTES=120` no `codebase/backend/.env.example` (valor padrão obrigatório **`120`**, usado apenas em testes automatizados ou validação local rápida e obrigatoriamente restaurado para `120` antes do fechamento).
  - Atualizar `StudySliceCalculator` para aceitar `int maxSessionMinutes` (mantendo sobrecarga padrão com `120`), substituindo a constante fixa `120` no cálculo de $\text{cumMinutes}(t) = \min(\text{maxSessionMinutes}, \lfloor \text{seconds} / 60 \rfloor)$ e em `effectiveEnd = min(targetTime, startedAt + maxSessionMinutes)`.
  - Garantir que `StudyService` e `DashboardService` também leiam `@Value("${app.study.max-session-minutes:120}")` ao calcular `limiteEm` e o teto de `minutosDecorridos`.

- [x] **T7.2 — Expandir `repository/StudySessionRepository.java` com consultas de timeout e confirmação:**
  - Adicionar os métodos JDBC abaixo:
    - `findExpiredActiveSessions(String cutoffIsoUtc)`:
      - Implementar a consulta equivalente à Seção 7.5 de `business-rules-details.md`:  
        `SELECT * FROM study_sessions WHERE status = 'EM_ANDAMENTO' AND started_at <= ? ORDER BY started_at ASC`  
        *(onde `cutoffIsoUtc = nowUtc.minus(maxSessionMinutes, ChronoUnit.MINUTES)` — usar comparação direta sobre timestamps ISO-8601 UTC normalizados evita diferenças de parsing de função `datetime()`).*
    - `finishSessionIfActive(Long sessionId, String newStatus, String endedAtIso, String lastCheckpointIso, int totalCreditedMinutes, int timeoutNotified, String updatedAtIso)`:
      - `UPDATE study_sessions SET status = ?, ended_at = ?, last_checkpoint_at = ?, total_credited_minutes = ?, timeout_notified = ?, updated_at = ? WHERE id = ? AND status = 'EM_ANDAMENTO'`
      - Retorna `int rowsUpdated` (garantia de idempotência contra corrida entre scheduler e *lazy catch-up* ou `stopStudy` manual).
    - `findPendingTimeoutAlertByUserId(Long userId)`:
      - Buscar a sessão mais recente do usuário com `status = 'FINALIZADA_TIMEOUT_2H' AND timeout_notified = 0` fazendo `INNER JOIN contents c ON c.id = ss.content_id` (sem filtrar `c.is_active = 1`), retornando `sessaoId`, `conteudoNome` e `total_credited_minutes`.
    - `findById(Long sessionId)`: buscar sessão por ID (para validação de propriedade no `ack-timeout`).
    - `markTimeoutNotified(Long sessionId, Long userId, String updatedAtIso)`:
      - `UPDATE study_sessions SET timeout_notified = 1, updated_at = ? WHERE id = ? AND user_id = ? AND status = 'FINALIZADA_TIMEOUT_2H'`.

---

### Bloco B — Motor de Timeout no Backend (`StudyTimeoutService`, Scheduler, Lazy Catch-Up e `ack-timeout`)

- [x] **T7.3 — Criar `service/StudyTimeoutService.java` com encerramento idempotente e lock de aplicação:**
  - Implementar método público `int processExpiredSessions()` protegido por lock de instância (`ReentrantLock` ou `synchronized`) para evitar escrita concorrente no SQLite entre o worker agendado e requisições simultâneas.
  - Fluxo para cada sessão retornada por `findExpiredActiveSessions(cutoffIso)`:
    - Executar o fechamento de cada sessão dentro de uma transação (`TransactionTemplate` / método `@Transactional`):
      1. Calcular `effectiveEnd = startedAt.plus(maxSessionMinutes, ChronoUnit.MINUTES)`.
      2. Calcular fatias restantes via `studySliceCalculator.calculateSlices(startedAt, lastCheckpointAt, effectiveEnd, totalCreditedMinutes, maxSessionMinutes)`.
      3. Tentar atualizar atomicamente a sessão via `finishSessionIfActive(sessionId, "FINALIZADA_TIMEOUT_2H", effectiveEndIso, effectiveEndIso, newTotalCredited, 0, nowUtcIso)`.
      4. **Se `rowsUpdated == 0`:** a sessão já foi finalizada manualmente ou por outra thread $\rightarrow$ abortar crédito (idempotência garantida!).
      5. Se `rowsUpdated == 1`:
         - Buscar nome do conteúdo via `contentRepository.findById(contentId)` e saldo atual do usuário.
         - Para cada fatia `DailySliceDelta(refDate, delta)` com `delta > 0`:
           - Fazer `upsertSlice` em `study_session_daily_slices`.
           - Atualizar `runningBalance += delta` e gravar `STUDY_CREDIT` em `hour_ledger` com descrição `"Estudo de " + contentName + " (encerramento automático 2h — " + delta + " min)"`.
         - Atualizar `users.balance_minutes = runningBalance` e `updated_at = nowUtcIso`.
         - Logar `INFO`: `"Sessão encerrada automaticamente por atingir o limite máximo: sessionId={}, userId={}, minutosCreditados={}"`.
  - Retornar a quantidade de sessões encerradas.

- [x] **T7.4 — Habilitar `@EnableScheduling` e criar `scheduler/StudyTimeoutScheduler.java`:**
  - Adicionar `@EnableScheduling` em `DesafioCuiudoApplication.java` (ou `config/SchedulingConfig.java` desabilitável por propriedade em testes quando necessário).
  - Criar `StudyTimeoutScheduler`:
    - `@Scheduled(fixedDelayString = "${app.study.timeout-check-ms:30000}")`
    - Chamar `studyTimeoutService.processExpiredSessions()` dentro de `try/catch` logando qualquer erro inesperado em `ERROR` sem derrubar a thread do agendador.

- [x] **T7.5 — Integrar *Lazy Catch-Up* e `alertaTimeoutPendente` em `StudyService` e `DashboardService`:**
  - Chamar `studyTimeoutService.processExpiredSessions()` no início de:
    - `DashboardService.getDashboard(Long userId, Integer ano, Integer mes)`
    - `StudyService.startStudy(Long userId, StartStudyRequest request)` *(garante que, se o usuário atingiu 2h e clicou logo em seguida para iniciar nova sessão antes do tick de 30s do scheduler, a anterior é encerrada e a nova sessão é criada sem falso `409 Conflict`)*
    - `StudyService.stopStudy(Long userId)` *(se já venceu 2h no instante em que clicou em finalizar, o catch-up encerra como `FINALIZADA_TIMEOUT_2H` e o `stopStudy` deve tratar com clareza — ou retornar `StopStudyResponse` informando o encerramento de 2h em vez de erro inesperado, evitando UX confusa caso clique exatamente aos `02:00:00`).*
  - No `DashboardService.getDashboard(...)`:
    - Consultar `studySessionRepository.findPendingTimeoutAlertByUserId(userId)`.
    - Se presente, montar `TimeoutAlertResponse`:
      - `sessaoId`: `alert.sessionId()`
      - `conteudoNome`: `alert.contentName()`
      - `minutosCreditados`: `alert.totalCreditedMinutes()`
      - `mensagem`: `"Sua sessão de estudo em " + alert.contentName() + " atingiu o limite máximo de 2 horas e foi encerrada automaticamente (" + TimeFormatUtils.formatHoursMinutes(alert.totalCreditedMinutes()) + " registrados). Caso deseje continuar estudando, inicie uma nova sessão."`

- [x] **T7.6 — Implementar `ackTimeout` real em `StudyService` e `StudyController`:**
  - Em `StudyService.acknowledgeTimeout(Long userId, Long sessionId)` (`@Transactional`):
    1. Buscar sessão via `studySessionRepository.findById(sessionId)`; se não existir, lançar `DomainNotFoundException("Sessão de estudo não encontrada.")` (`404`).
    2. Se `!session.userId().equals(userId)`, lançar `DomainForbiddenException("Você não possui permissão para confirmar o alerta desta sessão.")` (`403`).
    3. Se `!"FINALIZADA_TIMEOUT_2H".equals(session.status())`, lançar `DomainBadRequestException("Esta sessão não foi encerrada por limite de tempo.")` (`400`).
    4. Executar `markTimeoutNotified(sessionId, userId, nowUtcIso)` (idempotente: se já estiver `1`, retorna `200 OK` normalmente).
    5. Logar `INFO` e retornar `MessageResponse("Aviso de encerramento confirmado com sucesso.")`.
  - Conectar `POST /api/v1/studies/{sessionId}/ack-timeout` no `StudyController` ao método real do `StudyService`.

---

### Bloco C — Aviso Sonoro (Web Audio API), Monitoramento e Modal de Alerta no Frontend

- [x] **T7.7 — Criar módulo de alerta sonoro `src/lib/sound-alert.ts`:**
  - Implementar controle de `AudioContext` (Web Audio API, sem depender de arquivos MP3 externos):
    - `unlockAudioContext()`: cria ou chama `audioContext.resume()` durante uma interação explícita do usuário (clique), garantindo permissão de áudio no Chrome/Firefox/Safari (`layout-details.md` Seção 5.3).
    - `playTimeoutAlertSound(): Promise<boolean>`:
      - Reproduz uma sequência audível e limpa de **3 bipes** (ex.: notas `880Hz`, `880Hz`, `1174.66Hz`, cada uma com `0.22s` de duração e envelope `exponentialRampToValueAtTime` suave para não estalar o alto-falante), repetida brevemente ou com volume claro (`0.25`).
      - Retorna `true` se conseguiu reproduzir; captura exceções/estado `suspended` e retorna `false` sem lançar erro na UI (para exibir fallback visual `"Som bloqueado pelo navegador — clique para ouvir"` no modal).

- [x] **T7.8 — Aprimorar `StartStudyModal.tsx` e `StatusBanners.tsx` para suporte ao áudio e aproximação do limite:**
  - **`StartStudyModal.tsx`:** no handler do clique em **`Confirmar início`**, chamar `unlockAudioContext()` imediatamente antes da chamada assíncrona `apiClient.studies.start(...)` (aproveitando o gesto do usuário).
  - **`StatusBanners.tsx`:**
    - Adicionar botão discreto (`variant="ghost"`, `size="sm"`, ícone `Volume2`) **`Testar som`** dentro do banner `"Estudando agora"`, que chama `unlockAudioContext()` + `playTimeoutAlertSound()` e exibe toast `"Aviso sonoro habilitado para o encerramento de 2 horas."`.
    - Quando faltarem `$< 10$` minutos para `limiteEm`, destacar a barra de progresso e o texto restante em âmbar/vermelho suave (ex.: `"Faltam X min para o encerramento automático de 2h"`).
    - Adicionar um `useEffect` leve monitorando `sessaoAtiva.limiteEm`: assim que `Date.now() >= Date.parse(sessaoAtiva.limiteEm) + 1000`, disparar automaticamente `onRefreshDashboard()` (com guarda `useRef` por `sessaoAtiva.id` para disparar no máximo 2 tentativas espaçadas por 2s caso o relógio local esteja levemente adiantado em relação ao servidor), garantindo feedback quase instantâneo sem esperar o próximo polling de 15s.

- [x] **T7.9 — Criar `src/components/home/TimeoutAlertModal.tsx` e integrá-lo na Home (`src/app/(authenticated)/page.tsx`):**
  - Receber `alerta: TimeoutAlert | null` e `onConfirmed: () => void`.
  - Quando `alerta !== null`:
    - Abrir `Dialog` Shadcn de alta prioridade (`open={true}`, bloqueando fechamento acidental por clique fora `onPointerDownOutside={(e) => e.preventDefault()}` e `Escape`, exigindo clique explícito em **`Entendi`**).
    - Disparar `playTimeoutAlertSound()` **uma única vez por `alerta.sessaoId`** (guardado via `useRef<number | null>`). Caso `playTimeoutAlertSound()` retorne `false`, exibir um aviso discreto com botão **`Ouvir alerta sonoro`** dentro do modal.
    - Alterar `document.title` para `"[TEMPO ESGOTADO] Desafio Cuiudo"` enquanto o modal estiver aberto, restaurando `"Desafio Cuiudo"` ao confirmar ou desmontar o componente.
    - Layout fiel a `layout-details.md` Seção 3.4:
      - Ícone `BellRing` em destaque (`text-red-700 bg-red-100 p-3 rounded-full`).
      - Título: **`Sessão encerrada automaticamente (2 horas)`**.
      - Texto exibindo `alerta.mensagem` (destacando o nome do conteúdo e o tempo creditado) e orientação clara para clicar em `"Iniciar estudo"` novamente caso queira continuar estudando.
      - Botão primário largura total (`bg-red-700 hover:bg-red-800 text-white`): **`Entendi`** (exibe `"Confirmando..."` durante a chamada).
    - Ao clicar em **`Entendi`**: chamar `apiClient.studies.ackTimeout(alerta.sessaoId)`, restaurar `document.title`, exibir toast `"Aviso confirmado. Você já pode iniciar uma nova sessão se desejar."` e chamar `onConfirmed()` (`mutate()` do dashboard).

---

### Bloco D — Testes Automatizados e Build Integrado

- [ ] **T7.10 — Criar suíte de testes de integração (`StudyTimeoutIntegrationTest` com `@SpringBootTest` + `MockMvc`):**
  - Cobrir obrigatoriamente os 7 cenários abaixo (usando SQLite temporário e `started_at` retroativo ou `Clock` controlado):
    1. **Timeout Exato em 2 Horas:** Sessão iniciada há `125` minutos $\rightarrow$ executar `studyTimeoutService.processExpiredSessions()` $\rightarrow$ verificar `status = 'FINALIZADA_TIMEOUT_2H'`, `ended_at = started_at + 120 min`, `total_credited_minutes = 120` (jamais `125`), `users.balance_minutes += 120`, `hour_ledger` com `STUDY_CREDIT` e `timeout_notified = 0`.
    2. **Idempotência (Sem Dupla Contagem):** Chamar `processExpiredSessions()` novamente em seguida $\rightarrow$ retorna `0` e não altera `balance_minutes` nem cria entradas duplicadas em `hour_ledger`.
    3. **Timeout Cruzando a Meia-Noite (`America/Sao_Paulo`):** Sessão iniciada às `22:00:30` de `2026-12-10` e encerrada por timeout às `00:00:30` de `2026-12-11` $\rightarrow$ fatias exatas de `119` min em `2026-12-10` e `1` min em `2026-12-11` (total `120` min).
    4. **Lazy Catch-Up no Dashboard + `alertaTimeoutPendente`:** Com sessão vencida ainda `EM_ANDAMENTO` no banco, chamar `GET /api/v1/dashboard` $\rightarrow$ retorna `sessaoAtiva = null`, `alunosOnline` sem o usuário, saldo atualizado (`+120` min) e `alertaTimeoutPendente != null` contendo `sessaoId`, `conteudoNome` e `minutosCreditados = 120`.
    5. **Confirmação `ack-timeout` + Segurança entre Usuários:**
       - Outro aluno tentando `POST /api/v1/studies/{sessionId}/ack-timeout` recebe `403 Forbidden`.
       - O dono da sessão chamando `POST /api/v1/studies/{sessionId}/ack-timeout` recebe `200 OK`; chamada subsequente a `GET /api/v1/dashboard` retorna `alertaTimeoutPendente = null`.
    6. **Início Imediato de Nova Sessão Após Timeout (Lazy Catch-Up no `start`):** Com sessão vencida (`> 120 min`), aluno chama diretamente `POST /api/v1/studies/start` $\rightarrow$ sessão antiga é encerrada automaticamente com `120` min e a nova sessão é criada com sucesso (`201 Created`), sem erro `409`.
    7. **Sessão Dentro das 2 Horas Não Sofre Timeout:** Sessão iniciada há `119` minutos permanece `EM_ANDAMENTO` após `processExpiredSessions()`.
  - Executar `./mvnw test` em `./codebase/backend` e confirmar 100% de aprovação (incluindo toda regressão das Sprints 1–6).

- [ ] **T7.11 — Validar lint, build do Frontend e execução integrada via `docker compose up --build -d`:**
  - Executar `npm run lint` e `npm run build` em `./codebase/frontend` sem erros.
  - Confirmar que `APP_STUDY_MAX_SESSION_MINUTES` permanece `120` nos arquivos `.env.example` e `application.yml`.
  - Subir containers com `docker compose up --build -d` e validar logs limpos.

---

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 8)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Preparação Rápida para Teste Local do Timeout (Sem Esperar 2 Horas Reais):**
   - Temporariamente, no `codebase/backend/.env` local (arquivo fora do Git), adicionar:
     ```dotenv
     APP_STUDY_MAX_SESSION_MINUTES=1
     APP_STUDY_TIMEOUT_CHECK_MS=5000
     ```
   - Reiniciar o backend com `docker compose up --build -d`.
   - *(Lembrete obrigatório: ao final do passo 5, remover/restaurar para `120` e `30000`!)*
2. **Validar Desbloqueio de Áudio e Início da Sessão:**
   - Acessar `http://localhost:3000/` logado como aluno (com o volume do computador/navegador ligado).
   - Clicar em **`Iniciar estudo`**, selecionar um conteúdo e clicar em **`Confirmar início`**.
   - No banner verde `"Estudando agora"`, clicar em **`Testar som`** e confirmar que os 3 bipes audíveis são reproduzidos corretamente.
3. **Validar Desligamento Automático, Aviso Sonoro e Mensagem na Tela:**
   - Aguardar **1 minuto** sem clicar em `"Finalizar estudo"`.
   - Confirmar que, automaticamente ao completar o limite:
     - O **aviso sonoro** toca no navegador.
     - O título da aba do navegador muda para **`[TEMPO ESGOTADO] Desafio Cuiudo`**.
     - O **modal destacado** `"Sessão encerrada automaticamente (2 horas)"` aparece na tela exibindo o conteúdo estudado e orientando iniciar nova sessão caso deseje continuar.
     - O aluno sai automaticamente da tabela `"Cuiudos estudando"` e o tempo foi somado ao **`BANCO DE HORAS`** e ao **Top 3**.
4. **Validar Persistência do `ack-timeout` após `F5` e Nova Sessão:**
   - Clicar em **`Entendi`** no modal.
   - Confirmar que o modal fecha e o título da aba volta para `"Desafio Cuiudo"`.
   - Pressionar **`F5`** (recarregar a página) e confirmar que o modal **não reaparece**.
   - Clicar novamente em **`Iniciar estudo`** e confirmar que é possível iniciar uma nova sessão de estudo normalmente.
5. **Restauração Obrigatória da Configuração Real de 2 Horas (`120` min):**
   - Remover ou ajustar no `codebase/backend/.env` local para:
     ```dotenv
     APP_STUDY_MAX_SESSION_MINUTES=120
     APP_STUDY_TIMEOUT_CHECK_MS=30000
     ```
   - Reiniciar com `docker compose up -d` e iniciar uma sessão verificando no banner/rede que o `limiteEm` retornado pela API está exatamente **`2 horas`** à frente de `iniciadaEm`.

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Confirmar que nenhum valor de teste (`1` minuto) foi commitado no repositório — padrão oficial **`120` minutos** (`2 horas`) em `application.yml` e `.env.example`.
2. Atualizar versão para **`0.1.7`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
3. Finalizar o registro completo em `planning/sprint7_logs.md`.
4. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-7): desligamento automatico apos 2h com aviso visual e sonoro (v0.1.7)"
   git tag -a v0.1.7 -m "Sprint 7 concluída e validada - Lógica de Proteção 2h"
   git push origin main --follow-tags
   ```