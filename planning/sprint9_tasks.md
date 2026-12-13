# Sprint 9 — Polimento e Ajustes Gerais (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.9` (anterior `0.1.8` $\rightarrow$ tag `v0.1.9`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/business-rules-details.md` (Seções 5.3, 6.2 e 7.7 — remoção de horas, encerramento forçado, impacto no calendário fechado, auditoria e consulta de sessões elegíveis)  
> - `especification/architecture-details.md` (Seções 5 e 7.4 — endpoints administrativos de sessões e auditoria, logs sem vazamento de segredos)  
> - `especification/layout-details.md` (Seções 1 a 5 — Tela 6 Remoção de Horas e revisão completa de UX/PT-BR/acessibilidade)  
> - `planning/sprint1_logs.md` a `planning/sprint8_logs.md` (revisão de eventuais ajustes ou observações acumuladas)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Concluir as últimas funcionalidades de negócio ainda pendentes de persistência real — **Remoção de Horas e Encerramento Forçado de Sessões Esquecidas pelo Master** (`/api/v1/admin/sessions/*`) e **Histórico Real de Auditoria Administrativa** (`/api/v1/admin/audit-logs`) — além de executar uma **varredura completa de polimento visual, UX, textos 100% PT-BR, Swagger e segurança de logs** em toda a aplicação antes do hardening e deploy em produção da Sprint 10.
* **Entregável:**
  * Tela **`/admin/horas`** 100% funcional em banco SQLite (listar sessões filtradas por aluno, encerrar sessão esquecida aberta mantendo `0` a `120` min, remover horas de sessões finalizadas e visualizar trilha real de auditoria).
  * Aplicação completa, livre de mocks residuais, polida em UX/UI e validada ponta a ponta localmente.
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** migrar autenticação para Cookies `HttpOnly` nem criar o proxy BFF `/api/bff/*` no Next.js — pertencem à **Sprint 10**.
  * **NÃO** implementar o serviço de Vault imutável no GCS (`POST /api/v1/internal/jobs/vault-snapshot`) — pertence à **Sprint 10**.
  * **NÃO** implementar o Menu Mobile Drawer (`Sheet`) — pertence à **Sprint 10** (conforme `planning.md`).
  * **NÃO** executar `gcp-bootstrap.sh`, configurar Secret Manager ou disparar deploy no Cloud Run — pertencem à **Sprint 10**.

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Repositórios e Serviços Reais de Sessões Administrativas e Auditoria

- [ ] **T9.1 — Expandir `StudySessionRepository`, `StudySliceRepository`, `CalendarRepository` e `AuditRepository`:**
  - **`StudySessionRepository`:**
    - `findSessionsForAdmin(Long userId, int limit, int offset)`: implementar consulta equivalente à Seção 7.7 de `business-rules-details.md` (com filtro opcional `AND ss.user_id = ?` quando `userId != null`), retornando sessões `EM_ANDAMENTO` primeiro e depois as mais recentes (`ORDER BY CASE WHEN ss.status = 'EM_ANDAMENTO' THEN 0 ELSE 1 END, ss.started_at DESC LIMIT ? OFFSET ?`), incluindo `usuarioNome`, `conteudoNome`, `minutosCreditados`, `minutosRemovidos` e `minutosRemoviveis = (total_credited_minutes - removed_minutes)`.
    - `updateAfterAdminForceStop(Long sessionId, String endedAtIso, String lastCheckpointIso, int totalCreditedMinutes, int removedMinutes, String updatedAtIso)`:  
      `UPDATE study_sessions SET status = 'FINALIZADA_ADMIN', ended_at = ?, last_checkpoint_at = ?, total_credited_minutes = ?, removed_minutes = ?, updated_at = ? WHERE id = ? AND status = 'EM_ANDAMENTO'`.
    - `updateAfterAdminRemoveHours(Long sessionId, int newRemovedMinutes, String updatedAtIso)`:  
      `UPDATE study_sessions SET removed_minutes = ?, status = 'AJUSTADA_ADMIN', updated_at = ? WHERE id = ?`.
  - **`StudySliceRepository`:**
    - `findSlicesBySessionOrderByDateDesc(Long sessionId)`:  
      `SELECT id, session_id, user_id, content_id, reference_date, credited_minutes, removed_minutes FROM study_session_daily_slices WHERE session_id = ? ORDER BY reference_date DESC` *(ordem obrigatória da data mais recente para a mais antiga)*.
    - `addRemovedMinutesToSlice(Long sliceId, int deltaRemoved, String updatedAtIso)`:  
      `UPDATE study_session_daily_slices SET removed_minutes = removed_minutes + ?, updated_at = ? WHERE id = ?`.
  - **`CalendarRepository`:**
    - `findClosedDay(Long userId, String referenceDate)`: busca eventual registro em `daily_calendar_status`.
    - `updateClosedDayAfterHourRemoval(Long userId, String referenceDate, int newStudiedNetMinutes, String newCalendarStatus)`:  
      `UPDATE daily_calendar_status SET studied_net_minutes = ?, calendar_status = ? WHERE user_id = ? AND reference_date = ?`.
  - **`AuditRepository`:**
    - `findAuditLogsPaginated(int limit, int offset)`:  
      `SELECT a.id, admin_u.display_name AS admin_name, target_u.display_name AS target_name, a.action_type, a.session_id, a.content_id, a.delta_minutes, a.delta_block_cards, a.reason, a.created_at FROM admin_adjustments a INNER JOIN users admin_u ON admin_u.id = a.admin_user_id INNER JOIN users target_u ON target_u.id = a.target_user_id ORDER BY a.created_at DESC, a.id DESC LIMIT ? OFFSET ?`.

- [ ] **T9.2 — Implementar `service/AdminSessionService.java` (Listagem, Encerramento Forçado e Remoção de Horas):**
  - **`listSessions(Long userId, int page, int size)`:**
    - Executar catch-up prévio (`dailyClosingService.runPendingDailyClosings()` e `studyTimeoutService.processExpiredSessions()`) para garantir consistência de sessões `EM_ANDAMENTO`.
    - Normalizar paginação (`page >= 0`, `size` entre `1` e `100`, default `50`) e retornar `List<AdminSessionResponse>`.
  - **`forceStopSession(Long sessionId, ForceStopSessionRequest request, Long adminUserId)` (`@Transactional`):**
    1. Executar catch-up prévio (sem encerrar indevidamente se ainda estiver dentro do limite).
    2. Buscar sessão por `sessionId`; se ausente, `404 Not Found` (`"Sessão de estudo não encontrada."`).
    3. Validar `status == 'EM_ANDAMENTO'`; senão `400 Bad Request` (`"Apenas sessões em andamento podem ser encerradas forçadamente."`).
    4. Calcular tempo real decorrido até `nowUtc`:  
       `int elapsedMinutes = (int) Math.min(maxSessionMinutes, Math.max(0, Duration.between(startedAt, nowUtc).toSeconds() / 60));`  
       Validar `request.minutosMantidos() <= elapsedMinutes`; se exceder, lançar `DomainBadRequestException("Os minutos mantidos (" + request.minutosMantidos() + ") não podem ultrapassar o tempo decorrido da sessão (" + elapsedMinutes + " min).")`.
    5. Reconciliar com eventual checkpoint da meia-noite (`int alreadyCredited = session.totalCreditedMinutes()`):
       - **`int delta = request.minutosMantidos() - alreadyCredited`**
       - **Caso `delta > 0`:** calcular fatias entre `lastCheckpointAt` e `startedAt.plus(request.minutosMantidos(), ChronoUnit.MINUTES)` (garantindo soma exata igual a `delta`), fazer `upsertSlice`, atualizar `users.balance_minutes += delta` e gravar `STUDY_CREDIT` em `hour_ledger` (`description = "Encerramento administrativo de sessão (" + contentName + ") — " + request.motivo()`).
       - **Caso `delta < 0`:** estornar `int toRemove = -delta` das fatias existentes via rotina compartilhada `deductFromSessionSlicesAndUpdateCalendar(session, toRemove, nowUtcIso)`, atualizar `users.balance_minutes -= toRemove` e gravar `ADMIN_HOUR_REMOVAL` em `hour_ledger` (`delta_minutes = -toRemove`).
       - **Caso `delta == 0`:** não gera novo lançamento no `hour_ledger`.
    6. Atualizar `study_sessions` via `updateAfterAdminForceStop(...)` mantendo `total_credited_minutes - removed_minutes == request.minutosMantidos()`.
    7. Gravar `FORCE_STOP_SESSION` em `admin_adjustments` (`admin_user_id = adminUserId`, `target_user_id = session.userId()`, `session_id = sessionId`, `delta_minutes = delta`, `reason = request.motivo().trim()`).
    8. Logar `INFO` e retornar `MessageResponse` em PT-BR informando os minutos mantidos e o saldo atualizado.
  - **`removeHours(Long sessionId, RemoveHoursRequest request, Long adminUserId)` (`@Transactional`):**
    1. Executar catch-up prévio.
    2. Buscar sessão por `sessionId`; se ausente, `404 Not Found` (`"Sessão de estudo não encontrada."`).
    3. Se `status == 'EM_ANDAMENTO'`, lançar `DomainBadRequestException("Não é possível remover horas de uma sessão em andamento. Utilize a opção Encerrar Sessão.")`.
    4. Calcular `int disponivel = session.totalCreditedMinutes() - session.removedMinutes()`.
    5. Validar `request.minutosRemover() >= 1 && request.minutosRemover() <= disponivel`; caso contrário, lançar `DomainBadRequestException("A quantidade informada excede os minutos removíveis disponíveis (" + disponivel + " min).")`.
    6. Chamar rotina compartilhada `deductFromSessionSlicesAndUpdateCalendar(session, request.minutosRemover(), nowUtcIso)`:
       - Percorrer `study_session_daily_slices` da sessão em ordem **`reference_date DESC`** (da data mais recente para a mais antiga).
       - Para cada fatia, abater `take = Math.min(remainingToRemove, slice.creditedMinutes() - slice.removedMinutes())`, chamar `addRemovedMinutesToSlice(slice.id(), take, nowUtcIso)` e registrar `slice.referenceDate()` no conjunto `affectedDates`.
       - Para cada `refDate` em `affectedDates`: se houver linha consolidada em `daily_calendar_status`, recalcular `newNet = studySliceRepository.sumNetMinutesByUserAndDate(session.userId(), refDate)`. Se `closedDay.calendarStatus().equals("VERDE") && newNet < 120`, atualizar para `"AMARELO"` (senão manter `calendar_status` original — **sem cascata retroativa** sobre bloqueios ou eliminação, conforme `business-rules-details.md` Seção 5.3).
    7. Atualizar `study_sessions`: `removed_minutes = session.removedMinutes() + request.minutosRemover()`, `status = 'AJUSTADA_ADMIN'`.
    8. Atualizar `users.balance_minutes = currentBalance - request.minutosRemover()` (pode ficar negativo; será avaliado normalmente no próximo fechamento diário).
    9. Gravar em `hour_ledger`: `entry_type = 'ADMIN_HOUR_REMOVAL'`, `reference_date = todaySP`, `delta_minutes = -request.minutosRemover()`, `balance_after_minutes = newBalance`, `session_id = sessionId`, `description = "Remoção administrativa de horas: " + request.motivo().trim()`.
    10. Gravar em `admin_adjustments`: `action_type = 'REMOVE_HOURS'`, `target_user_id = session.userId()`, `session_id = sessionId`, `delta_minutes = -request.minutosRemover()`, `reason = request.motivo().trim()`.
    11. Logar `INFO` e retornar `RemoveHoursResponse("Horas removidas com sucesso. O saldo e o ranking do aluno foram atualizados.", newBalance)`.

- [ ] **T9.3 — Implementar `service/AdminAuditService.java` e conectar todos os endpoints reais em `AdminController.java`:**
  - `AdminAuditService.listAuditLogs(int page, int size)`: normalizar paginação (`page >= 0`, `size` entre `1` e `100`, default `50`) e retornar `List<AuditLogResponse>` real de `AuditRepository.findAuditLogsPaginated(...)`.
  - Substituir os últimos 4 métodos mockados em `AdminController.java`:
    - `GET /api/v1/admin/sessions` $\rightarrow$ `adminSessionService.listSessions(...)`
    - `POST /api/v1/admin/sessions/{sessionId}/force-stop` $\rightarrow$ `adminSessionService.forceStopSession(...)`
    - `POST /api/v1/admin/sessions/{sessionId}/remove-hours` $\rightarrow$ `adminSessionService.removeHours(...)`
    - `GET /api/v1/admin/audit-logs` $\rightarrow$ `adminAuditService.listAuditLogs(...)`
  - Garantir proteção `ROLE_MASTER` em todos.

---

### Bloco B — Integração Real da Tela `/admin/horas` no Frontend

- [ ] **T9.4 — Conectar `src/app/(authenticated)/admin/horas/page.tsx` aos endpoints reais de sessões e auditoria:**
  - **Filtro de Usuários (`Select`):** carregar lista real de usuários via `GET /api/v1/admin/users` (opção `"Todos os usuários"` + cada aluno) e passar `userId` selecionado para `useSWR(['/admin/sessions', selectedUserId], ...)`.
  - **Tabela de Sessões:**
    - Destacar visualmente linhas `EM_ANDAMENTO` (badge verde pulsante `"Em andamento"`), `FINALIZADA_MANUAL`, `FINALIZADA_TIMEOUT_2H` (`"Timeout 2h"`), `FINALIZADA_ADMIN` (`"Encerrada (Admin)"`) e `AJUSTADA_ADMIN` (`"Ajustada (Admin)"`).
    - Exibir `Creditado`, `Removido` e `Disponível` formatados em `Xh YYmin` com `tabular-nums`.
    - Modal **`Encerrar Sessão`:** exibir duração decorrida aproximada, validar `minutosMantidos` (`0` a `120`) e `motivo` (`>= 3` chars), chamar `POST /api/v1/admin/sessions/{id}/force-stop`, exibir toast de sucesso e revalidar **ambas** as tabelas (`sessions` e `audit-logs`).
    - Modal **`Remover Horas`:** mostrar claramente o limite máximo removível (`1` até `sessao.minutosRemoviveis`), validar com Zod, chamar `POST /api/v1/admin/sessions/{id}/remove-hours`, exibir toast com o novo saldo do aluno e revalidar **ambas** as tabelas (`sessions` e `audit-logs`).
  - **Tabela `"Histórico de Ajustes Administrativos"`:**
    - Carregar dados reais via `useSWR('/admin/audit-logs', () => apiClient.admin.listAuditLogs())`.
    - Traduzir `tipoAcao` para labels amigáveis em PT-BR (`CREATE_USER` $\rightarrow$ `"Criação de usuário"`, `DELETE_USER` $\rightarrow$ `"Remoção de usuário"`, `REACTIVATE_USER` $\rightarrow$ `"Reativação"`, `GRANT_BLOCK_CARDS` $\rightarrow$ `"Bloqueios concedidos"`, `CREATE_CONTENT` $\rightarrow$ `"Novo conteúdo"`, `DELETE_CONTENT` $\rightarrow$ `"Conteúdo removido"`, `FORCE_STOP_SESSION` $\rightarrow$ `"Sessão encerrada"`, `REMOVE_HOURS` $\rightarrow$ `"Horas removidas"`).
    - Exibir data/hora em `America/Sao_Paulo` (`DD/MM/AAAA HH:MM`), administrador, usuário alvo, delta (`-45 min`, `+2 bloqueios`, etc.) e motivo completo.

---

### Bloco C — Polimento Geral, Limpeza de Mocks e Varredura de Qualidade

- [ ] **T9.5 — Limpeza de mocks residuais e atualização da documentação OpenAPI/Swagger:**
  - Revisar todo o código em `./codebase/backend` e `./codebase/frontend` removendo quaisquer classes, variáveis, comentários ou textos com `"mock"`, `"modo protótipo"` ou dados estáticos fictícios que tenham sobrado das Sprints 2 e 3 (exceto `POST /api/v1/internal/jobs/vault-snapshot`, que será implementado na Sprint 10 e deve informar claramente na descrição Swagger que pertence ao hardening de produção).
  - Atualizar `OpenApiConfig.java`: remover a menção a `"dados mockados nesta fase"` e atualizar a descrição em PT-BR refletindo a API funcional completa.

- [ ] **T9.6 — Varredura de Qualidade UX/UI, Idioma 100% PT-BR e Revisão dos Logs das Sprints 1–8:**
  - Reler `planning/sprint1_logs.md` até `planning/sprint8_logs.md` e resolver qualquer pendência menor, dívida técnica ou ajuste visual anotado ao longo do desenvolvimento.
  - Revisar **todas as 6 telas e todos os modais** no frontend conferindo:
    - **100% PT-BR:** zero rótulos, placeholders, tooltips, mensagens de erro Zod ou badges em inglês (`Loading`, `Submit`, `Cancel`, `Active`, etc.).
    - **Estados de Loading e Erro:** skeletons ou spinners limpos em todas as tabelas/cards e tratamento amigável caso o backend esteja indisponível ou retorne `400`/`403`/`404`/`409`/`500`.
    - **Estados Vazios:** mensagens claras e acolhedoras quando não há sessões, logs de auditoria, conteúdos ou alunos online.
    - **Consistência Visual (`layout-details.md`):** alinhamento de tabelas, números com `tabular-nums`, contraste WCAG AA, botões em estado `disabled` durante requisições para evitar duplo clique (`double submit`).

- [ ] **T9.7 — Auditoria de Segurança dos Logs do Backend (`/app/logs/cuiudo-backend.log`):**
  - Revisar todos os `log.info`, `log.warn` e `log.error` no backend garantindo que **nenhuma** linha registre senhas em texto plano, hashes BCrypt, tokens JWT completos nem o valor de `INTERNAL_SCHEDULER_TOKEN`.
  - Confirmar que todas as ações administrativas, logins, sessões e fechamentos diários registram `correlationId`, `userId` e contexto suficiente para diagnóstico.

---

### Bloco D — Testes Automatizados e Validação Integrada

- [ ] **T9.8 — Criar suíte de testes de integração (`AdminHourRemovalIntegrationTest` com `@SpringBootTest` + `MockMvc`):**
  - Cobrir obrigatoriamente os **8 cenários** abaixo em banco SQLite temporário:
    1. **Controle de Acesso (`403`):** Token `STUDENT` chamando `GET /api/v1/admin/sessions`, `force-stop`, `remove-hours` e `GET /api/v1/admin/audit-logs` recebe `403 Forbidden`.
    2. **Encerramento Forçado (`force-stop`) de Sessão Simples:** Sessão `EM_ANDAMENTO` há `75` minutos encerrada pelo Master mantendo `30` minutos $\rightarrow$ `status = 'FINALIZADA_ADMIN'`, aluno recebe exatamente `+30` min em `users.balance_minutes`, `study_session_daily_slices` e `hour_ledger`, sai de `alunosOnline` e gera `FORCE_STOP_SESSION` em `admin_adjustments`.
    3. **Validação de Teto no `force-stop` (`400`):** Tentar manter `60` minutos em uma sessão iniciada há apenas `20` minutos retorna `400 Bad Request` com mensagem clara em PT-BR.
    4. **Encerramento Forçado com Estorno de Checkpoint da Meia-Noite:** Sessão iniciada às `23:10` de dia $D$ teve checkpoint de `50` min no fechamento de $D$ e segue `EM_ANDAMENTO` em $D+1$ $\rightarrow$ Master encerra mantendo apenas `20` min $\rightarrow$ estorna `-30` min de `users.balance_minutes` e das fatias, registra `ADMIN_HOUR_REMOVAL` e mantém saldo líquido da sessão em `20` min.
    5. **Remoção Parcial e Total de Horas (`remove-hours`) + Impacto no Top 3:** Sessão finalizada com `90` min sofre remoção de `40` min $\rightarrow$ `removed_minutes = 40`, `minutosRemoviveis = 50`, `status = 'AJUSTADA_ADMIN'`, `balance_minutes` cai `-40`, `topConteudos` reduz `40` min e gera `REMOVE_HOURS` em `admin_adjustments`. Tentar remover mais `60` min (acima dos `50` disponíveis) retorna `400 Bad Request`.
    6. **Abate na Ordem da Data Mais Recente para a Mais Antiga (Sessão Cruzando Meia-Noite):** Sessão com `40` min em `2026-12-10` e `30` min em `2026-12-11` sofre remoção de `45` min $\rightarrow$ zera totalmente os `30` min de `2026-12-11` (`removed_minutes = 30`) e abate `15` min de `2026-12-10` (`removed_minutes = 15`, restando `25` líquidos em `2026-12-10`).
    7. **Impacto no Calendário Fechado (`VERDE` $\rightarrow$ `AMARELO` Sem Cascata Retroativa):** Dia útil $D$ fechado como `VERDE` (`120` min estudados) sofre remoção administrativa de `30` min $\rightarrow$ `daily_calendar_status` de $D$ atualiza `studied_net_minutes = 90` e `calendar_status = 'AMARELO'`, `users.balance_minutes` cai para `-30`, **sem** consumir bloqueio nem eliminar o aluno retroativamente.
    8. **Auditoria Real Paginada (`/api/v1/admin/audit-logs`):** Validar que todas as ações executadas (`CREATE_USER`, `CREATE_CONTENT`, `FORCE_STOP_SESSION`, `REMOVE_HOURS`, etc.) aparecem ordenadas da mais recente para a mais antiga com nomes reais de administrador e usuário alvo.
  - Executar `./mvnw test` em `./codebase/backend` e confirmar **100% de aprovação de toda a suíte das Sprints 1 a 9**.

- [ ] **T9.9 — Validar lint, build do Frontend e execução integrada via `docker compose up --build -d`:**
  - Executar `npm run lint` e `npm run build` em `./codebase/frontend` sem erros ou warnings críticos.
  - Subir containers com `docker compose up --build -d` e verificar saúde nos logs (`/app/logs/cuiudo-backend.log`).

---

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 10)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Subir o Ambiente Atualizado:**
   - Executar `docker compose up --build -d` na raiz do repositório.
2. **Testar Encerramento Forçado de Sessão Esquecida (`force-stop`):**
   - Em uma janela anônima logado como um aluno, iniciar uma sessão de estudo e aguardar `>= 2` minutos (ou `>= 1` minuto).
   - No navegador principal logado como `admin`, acessar **`Gerenciar Horas`** (`/admin/horas`).
   - Localizar a sessão do aluno com status **`Em andamento`**, clicar em **`Encerrar Sessão`**, informar `0` minutos mantidos (ou `1` minuto) e o motivo `"Aluno esqueceu a sessão aberta"`, e confirmar.
   - Conferir que:
     - A sessão muda para **`Encerrada (Admin)`**.
     - O aluno desaparece da tabela `"Cuiudos estudando"` na Home e recebe exatamente os minutos mantidos.
     - O registro aparece imediatamente na tabela **`Histórico de Ajustes Administrativos`** abaixo com data/hora, admin, aluno, delta e motivo.
3. **Testar Remoção de Horas de Sessão Finalizada (`remove-hours`):**
   - Em `/admin/horas`, localizar uma sessão finalizada com `Disponível > 0` (ex.: `0h 02min`).
   - Clicar em **`Remover Horas`**, remover `1` minuto com motivo `"Correção de lançamento indevido"` e confirmar.
   - Conferir que:
     - O campo `Removido` aumenta e `Disponível` diminui corretamente.
     - Na Home do aluno, o **`BANCO DE HORAS`** e o **`Top 3 Conteúdos`** refletem imediatamente a redução.
     - A linha de auditoria `"Horas removidas"` aparece no topo do histórico.
4. **Testar Filtro por Usuário e Bloqueio de Acesso para Aluno:**
   - Filtrar sessões pelo dropdown `Select` de usuários em `/admin/horas` e confirmar a filtragem correta.
   - Na janela do aluno, tentar acessar `http://localhost:3000/admin/horas` e confirmar redirecionamento imediato para `/`.
5. **Varredura Visual e Qualidade Ponta a Ponta:**
   - Percorrer rapidamente todas as telas (`/login`, `/cadastro`, `/`, `/admin/usuarios`, `/admin/conteudos`, `/admin/horas`) e confirmar:
     - Zero textos em inglês ou menções a "mock" / "modo protótipo".
     - Swagger UI (`http://localhost:8080/swagger-ui.html`) atualizado sem menção a dados mockados.
     - Logs em `docker compose exec backend tail -n 50 /app/logs/cuiudo-backend.log` limpos e sem senhas/tokens.

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.9`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint9_logs.md`.
3. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-9): remocao de horas, auditoria real do admin e polimento geral (v0.1.9)"
   git tag -a v0.1.9 -m "Sprint 9 concluída e validada - Polimento e Ajustes Gerais"
   git push origin main --follow-tags
   ```