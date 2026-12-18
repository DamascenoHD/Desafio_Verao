# Sprint 9.5 — Rankings e Tabelas da Home (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.10` (anterior `0.1.9` $\rightarrow$ tag `v0.1.10`; Sprint 10 será promovida para `1.0.0`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/business-rules-details.md` (Seções 1, 2.3, 3.4, 4 e 6.2 — perfis, isenção do `MASTER`, fatiamento diário e status dos alunos)  
> - `especification/architecture-details.md` (Seções 5 e 7.2 — contrato `GET /api/v1/dashboard`)  
> - `especification/layout-details.md` (Seções 1.1, 1.2 e 3.3 — paleta, tipografia tabular, ícones Lucide e padrão visual da Home)  
> - `planning/sprint9_logs.md` (estado atual consolidado após a Sprint 9)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Enriquecer a tela Home (`/`) adicionando **3 novos cards com tabelas em tempo real** posicionados abaixo do card principal (logo abaixo da seção `"Cuiudos estudando"`), visíveis para **todos os usuários logados** (`ATIVO`, `ELIMINADO` e `MASTER`), sempre excluindo o usuário `MASTER` (`is_challenge_exempt = 1`) dos dados listados:
  1. **`"Cuiudos que já bateram a meta de hoje"`** — alunos ativos que já acumularam **$\ge 120$ minutos (`2 horas`)** no dia corrente (`America/Sao_Paulo`), somando fatias já registradas hoje **+** minutos decorridos hoje de eventual sessão `EM_ANDAMENTO`, ordenados do maior tempo estudado para o menor.
  2. **`"Banco de horas por cuiudo"`** — ranking dos alunos **`ATIVO`** ordenado do maior banco de horas para o menor, exibindo posição (`#`), `Aluno`, `Banco de horas` e `Bloqueios`.
  3. **`"Cuiudos fracotes"`** — lista de todos os alunos atualmente **`ELIMINADO`** (saindo automaticamente da lista caso o `MASTER` os reative ou remova), exibindo ícone de caveira (`Skull`), `Aluno`, `Data da eliminação` e `Saldo final`.
* **Entregável:** Backend (`GET /api/v1/dashboard` estendido + testes automatizados) e Frontend (3 novos cards responsivos e em 100% PT-BR na Home) integrados, testados e validados.
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** alterar regras de negócio de desconto diário, timeout de 2h ou remoção administrativa de horas (já fechadas nas Sprints 7–9).
  * **NÃO** migrar autenticação para Cookies `HttpOnly`, criar proxy `/api/bff/*`, implementar Vault GCS, implementar Menu Mobile Drawer (`Sheet`) nem realizar deploy no GCP — pertencem exclusivamente à **Sprint 10 (`v1.0.0`)**.

---

## 2. Regras de Negócio Detalhadas das 3 Novas Tabelas

1. **Exclusão Obrigatória do `MASTER` e de Removidos:**
   - Todas as 3 tabelas consideram **exclusivamente** usuários com `role = 'STUDENT' AND is_challenge_exempt = 0 AND deleted_at IS NULL`.
   - O administrador `MASTER` (ex.: `admin`) **nunca** aparece como linha em nenhuma das 3 tabelas, embora possa visualizar todas elas ao acessar a Home.
2. **Tabela 1 — `"Cuiudos que já bateram a meta de hoje"`:**
   - **Público elegível:** alunos `ATIVO` (`status = 'ATIVO'`).
   - **Cálculo determinístico de minutos de hoje (`todaySP = LocalDate.now(America/Sao_Paulo)`):**
     - $\text{minutosHoje}(u) = \text{minutosLiquidosFatiadosHoje}(u, \text{todaySP}) + \text{minutosPendentesSessaoAtivaHoje}(u, \text{todaySP})$
     - Onde:
       - `minutosLiquidosFatiadosHoje` = `COALESCE(SUM(credited_minutes - removed_minutes), 0)` em `study_session_daily_slices` para `reference_date = todaySP`.
       - `minutosPendentesSessaoAtivaHoje` = soma das fatias correspondentes a `todaySP` retornadas por `StudySliceCalculator.calculateSlices(startedAt, lastCheckpointAt, nowUtc, totalCreditedMinutes, maxSessionMinutes)` caso o aluno tenha sessão `EM_ANDAMENTO` (respeitando o teto de `maxSessionMinutes = 120` e a virada de meia-noite).
   - **Filtro:** incluir somente alunos com `minutosHoje >= 120` (aplica-se a todos os dias da semana, incluindo finais de semana caso o aluno tenha estudado $\ge 2\text{h}$ no dia).
   - **Ordenação:** `minutosHoje DESC`, desempate por `display_name COLLATE NOCASE ASC`.
   - **Indicador complementar:** incluir flag booleana `estudandoAgora` indicando se o aluno ainda possui sessão `EM_ANDAMENTO` no momento.
3. **Tabela 2 — `"Banco de horas por cuiudo"`:**
   - **Público elegível:** apenas alunos `ATIVO` (`status = 'ATIVO'`).
   - **Ordenação:** `balance_minutes DESC`, desempate por `block_cards DESC`, `display_name COLLATE NOCASE ASC`.
   - **Campos exibidos:** `posicao` (`1, 2, 3...`), `nomeExibicao`, `saldoMinutos`, `saldoFormatado` (`Xh YYmin`), `bloqueios`.
4. **Tabela 3 — `"Cuiudos fracotes"`:**
   - **Público elegível:** todos os alunos atualmente com `status = 'ELIMINADO'`.
   - **Dinâmica com Reativação/Remoção:** se o `MASTER` reativar o aluno (`status = 'ATIVO'`), ele sai imediatamente de `"Cuiudos fracotes"` e reaparece em `"Banco de horas por cuiudo"`; se o `MASTER` o remover (`deleted_at IS NOT NULL`), ele deixa de aparecer em todas as tabelas.
   - **Ordenação:** `eliminated_at DESC`, desempate por `display_name COLLATE NOCASE ASC`.
   - **Campos exibidos:** `nomeExibicao`, `dataEliminacao` (`YYYY-MM-DD`, exibido em `DD/MM/AAAA`), `saldoMinutos`, `saldoFormatado` (`Xh YYmin`, ex.: `-2h 00min`).

---

## 3. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Contratos DTO e Consultas SQL no Backend (`./codebase/backend`)

- [x] **T9.5.1 — Criar os novos DTOs em `dto/dashboard/` e estender `DashboardResponse`:**
  - Criar os 3 novos `record` Java com anotações `@Schema` em PT-BR:
    - `DailyGoalAchieverResponse(Long usuarioId, String nomeExibicao, int minutosEstudadosHoje, String tempoFormatado, boolean estudandoAgora)`
    - `HourBankRankingResponse(int posicao, Long usuarioId, String nomeExibicao, int saldoMinutos, String saldoFormatado, int bloqueios)`
    - `EliminatedStudentResponse(Long usuarioId, String nomeExibicao, String dataEliminacao, int saldoMinutos, String saldoFormatado)`
  - Estender `DashboardResponse` adicionando os 3 campos (sem quebrar nenhum campo já existente):
    - `List<DailyGoalAchieverResponse> cuiudosMetaHoje`
    - `List<HourBankRankingResponse> rankingBancoHoras`
    - `List<EliminatedStudentResponse> cuiudosFracotes`
  - Garantir que `OpenApiConfig` / Swagger reflitam automaticamente os novos campos no schema de `GET /api/v1/dashboard`.

- [x] **T9.5.2 — Adicionar consultas JDBC dedicadas em `UserRepository` e `StudySliceRepository`:**
  - **`UserRepository`:**
    - `findActiveChallengeStudentsForRanking()`:
      ```sql
      SELECT id, display_name, balance_minutes, block_cards
      FROM users
      WHERE role = 'STUDENT'
        AND is_challenge_exempt = 0
        AND status = 'ATIVO'
        AND deleted_at IS NULL
      ORDER BY balance_minutes DESC, block_cards DESC, display_name COLLATE NOCASE ASC
      ```
    - `findEliminatedChallengeStudents()`:
      ```sql
      SELECT id, display_name, eliminated_at, balance_minutes
      FROM users
      WHERE role = 'STUDENT'
        AND is_challenge_exempt = 0
        AND status = 'ELIMINADO'
        AND deleted_at IS NULL
      ORDER BY eliminated_at DESC, display_name COLLATE NOCASE ASC
      ```
  - **`StudySliceRepository`:**
    - `findNetMinutesByDateForActiveChallengeStudents(String referenceDate)`:
      ```sql
      SELECT s.user_id, COALESCE(SUM(s.credited_minutes - s.removed_minutes), 0) AS net_minutes
      FROM study_session_daily_slices s
      INNER JOIN users u ON u.id = s.user_id
      WHERE s.reference_date = ?
        AND u.role = 'STUDENT'
        AND u.is_challenge_exempt = 0
        AND u.status = 'ATIVO'
        AND u.deleted_at IS NULL
      GROUP BY s.user_id
      ```
  - **`StudySessionRepository`:**
    - Confirmar/criar método `findActiveSessionsForActiveChallengeStudents()` retornando as sessões `EM_ANDAMENTO` de alunos `STUDENT` `ATIVO` (`is_challenge_exempt = 0 AND deleted_at IS NULL`) contendo `user_id`, `started_at`, `last_checkpoint_at` e `total_credited_minutes`.

- [x] **T9.5.3 — Integrar o cálculo das 3 listas no `DashboardService.getDashboard(...)`:**
  - Aproveitar o fluxo existente (já executado após o catch-up de `dailyClosingService` e `studyTimeoutService`) para montar as 3 listas:
    1. **`rankingBancoHoras`:** consultar `userRepository.findActiveChallengeStudentsForRanking()`, atribuir `posicao` sequencial (`1, 2, 3...`) e formatar `saldoFormatado` com `TimeFormatUtils.formatHoursMinutes(balanceMinutes)`.
    2. **`cuiudosMetaHoje`:**
       - Carregar mapa `userId -> netMinutesToday` de `studySliceRepository.findNetMinutesByDateForActiveChallengeStudents(todaySP.toString())`.
       - Carregar sessões ativas via `findActiveSessionsForActiveChallengeStudents()`. Para cada sessão ativa, usar `studySliceCalculator.calculateSlices(startedAt, lastCheckpointAt, nowUtc, totalCreditedMinutes, maxSessionMinutes)` e somar no mapa do usuário apenas as fatias cujo `referenceDate.equals(todaySP)`, marcando o `userId` no conjunto `studyingNowIds`.
       - Cruzar com os alunos ativos carregados em `findActiveChallengeStudentsForRanking()`, filtrar `totalMinutesToday >= 120`, ordenar por `totalMinutesToday DESC, displayName COLLATE NOCASE ASC` e mapear para `DailyGoalAchieverResponse` (`tempoFormatado = TimeFormatUtils.formatHoursMinutes(totalMinutesToday)`).
    3. **`cuiudosFracotes`:** consultar `userRepository.findEliminatedChallengeStudents()` e mapear para `EliminatedStudentResponse` (`saldoFormatado = TimeFormatUtils.formatHoursMinutes(balanceMinutes)`).
  - Atualizar eventuais construtores de `DashboardResponse` em testes unitários/WebMvcTest anteriores para compilar sem erros.

---

### Bloco B — Contratos TypeScript e 3 Novos Cards na Home (`./codebase/frontend`)

- [x] **T9.5.4 — Atualizar contratos TypeScript (`src/types/api.ts`):**
  - Adicionar interfaces:
    - `DailyGoalAchiever`: `{ usuarioId: number; nomeExibicao: string; minutosEstudadosHoje: number; tempoFormatado: string; estudandoAgora: boolean }`
    - `HourBankRankingItem`: `{ posicao: number; usuarioId: number; nomeExibicao: string; saldoMinutos: number; saldoFormatado: string; bloqueios: number }`
    - `EliminatedStudentItem`: `{ usuarioId: number; nomeExibicao: string; dataEliminacao: string | null; saldoMinutos: number; saldoFormatado: string }`
  - Estender `DashboardData` com `cuiudosMetaHoje: DailyGoalAchiever[]`, `rankingBancoHoras: HourBankRankingItem[]` e `cuiudosFracotes: EliminatedStudentItem[]`.

- [x] **T9.5.5 — Criar componente `src/components/home/CommunityTablesSection.tsx` (3 Cards Limpos abaixo do Card Principal):**
  - Renderizar um container `mt-6 space-y-6` contendo **3 cards independentes** (`bg-white rounded-xl border border-slate-200 shadow-sm p-6`), visíveis para **todos os usuários logados** (`ATIVO`, `ELIMINADO` e `MASTER`), sempre com tabelas em `>= 640px` e cards compactos em `< 640px`:
  - **Card 1 — `"Cuiudos que já bateram a meta de hoje"`:**
    - Cabeçalho: ícone `CheckCircle2` (`text-emerald-600`) + título `"Cuiudos que já bateram a meta de hoje"` + badge `{cuiudosMetaHoje.length} {singular/plural}` (`bg-emerald-50 text-emerald-700 border-emerald-200`).
    - Subtítulo discreto: `"Alunos que já acumularam 2 horas ou mais de estudo hoje."`
    - Colunas da tabela: `#`, `Aluno` (destacando `"(você)"` se `usuarioId === currentUserId` e exibindo badge discreto `"Estudando agora"` se `estudandoAgora === true`), `Tempo estudado hoje` (`font-mono tabular-nums font-semibold text-emerald-700`).
    - Estado vazio: `"Nenhum cuiudo bateu a meta de 2 horas hoje ainda. Bora estudar!"`.
  - **Card 2 — `"Banco de horas por cuiudo"`:**
    - Cabeçalho: ícone `Trophy` (`text-amber-600`) + título `"Banco de horas por cuiudo"` + badge `{rankingBancoHoras.length} ativos`.
    - Subtítulo discreto: `"Ranking dos alunos ativos ordenado do maior saldo para o menor."`
    - Colunas da tabela:
      - `#` (destaque sutil ouro/prata/bronze para `1º`, `2º` e `3º` lugares)
      - `Aluno` (destacando a linha do usuário logado com fundo sutil `bg-red-50/40` e tag `"(você)"`)
      - `Banco de horas` (`font-mono tabular-nums font-semibold`, verde/slate para `>= 0` e vermelho se `< 0`)
      - `Bloqueios` (ícone `Shield` `text-red-700` + quantidade numérica `tabular-nums`)
    - Estado vazio: `"Nenhum aluno ativo cadastrado no desafio."`.
  - **Card 3 — `"Cuiudos fracotes"`:**
    - Cabeçalho: ícone `Skull` (`text-slate-800`) + título `"Cuiudos fracotes"` + badge `{cuiudosFracotes.length} eliminados` (`bg-slate-900 text-white`).
    - Subtítulo discreto: `"Alunos que perderam o desafio por ficarem com saldo negativo sem bloqueios disponíveis."`
    - Colunas da tabela:
      - `Aluno` (ícone `Skull` `h-4 w-4 text-slate-700` ao lado do `nomeExibicao`, com tag `"(você)"` se for o usuário logado)
      - `Data da eliminação` (`formatDatePTBR(dataEliminacao)` ou `"—"`)
      - `Saldo final` (`font-mono tabular-nums font-semibold text-red-700`, ex.: `-2h 00min`)
    - Estado vazio: `"Nenhum cuiudo fracote até o momento! Todos seguem firmes no desafio."`.

- [x] **T9.5.6 — Integrar `CommunityTablesSection` na página Home (`src/app/(authenticated)/page.tsx`):**
  - Renderizar `<CommunityTablesSection ... />` imediatamente **abaixo do card principal branco da Home** (que contém Calendário, Banco de Horas, Top 3 e `"Cuiudos estudando"`), passando `cuiudosMetaHoje`, `rankingBancoHoras`, `cuiudosFracotes` e `currentUserId={dashboard.usuario.id}`.
  - Garantir que o skeleton de carregamento da Home cubra suavemente a nova seção e que a atualização automática (`refreshInterval: 15000`) e o `mutate()` após iniciar/finalizar estudo mantenham as 3 tabelas sempre atualizadas.

---

### Bloco C — Testes Automatizados e Build Integrado

- [ ] **T9.5.7 — Criar suíte de testes de integração (`HomeCommunityTablesIntegrationTest` com `@SpringBootTest` + `MockMvc`):**
  - Cobrir obrigatoriamente os **7 cenários** abaixo em banco SQLite temporário:
    1. **Exclusão Total do `MASTER`:** `admin` (`MASTER`, `is_challenge_exempt = 1`) inicia/finaliza sessão de `120` min hoje e acumula saldo positivo $\rightarrow$ `admin` **não aparece** em `cuiudosMetaHoje`, `rankingBancoHoras` nem `cuiudosFracotes`; contudo, ao chamar `GET /api/v1/dashboard` com token `MASTER`, visualiza normalmente os alunos nas 3 listas.
    2. **Meta de Hoje Somando Sessões Finalizadas + Sessão `EM_ANDAMENTO`:**
       - Aluno A tem `90` min finalizados hoje + sessão `EM_ANDAMENTO` há `40` min hoje (total `130` min) $\rightarrow$ aparece em `cuiudosMetaHoje` com `minutosEstudadosHoje = 130`, `tempoFormatado = "2h 10min"`, `estudandoAgora = true`.
       - Aluno B tem `150` min finalizados hoje (sem sessão ativa) $\rightarrow$ aparece em **1º lugar** em `cuiudosMetaHoje` (`150` min > `130` min), com `estudandoAgora = false`.
       - Aluno C tem `119` min hoje $\rightarrow$ **não** aparece em `cuiudosMetaHoje`.
    3. **Sessão `EM_ANDAMENTO` Cruzando a Meia-Noite Não Conta Minutos de Ontem para Hoje:**
       - Aluno iniciou sessão ontem às `23:30` e hoje são `00:45` (`45` min hoje + `30` min ontem) com `80` min já estudados hoje $\rightarrow$ total de hoje = `125` min ($\ge 120$, entra na tabela); se tivesse `60` min hoje $\rightarrow$ total de hoje = `105` min (`< 120`, não entra).
    4. **Ranking `"Banco de horas por cuiudo"` Ordenado com Bloqueios e Apenas Ativos:**
       - 3 alunos ativos com saldos `300`, `120` e `0` min e bloqueios distintos + 1 aluno `ELIMINADO` + 1 aluno `REMOVIDO` $\rightarrow$ `rankingBancoHoras` contém apenas os 3 ativos na ordem `300` (`posicao = 1`), `120` (`posicao = 2`), `0` (`posicao = 3`) com seus respectivos `bloqueios`.
    5. **`"Cuiudos fracotes"` e Dinâmica de Reativação:**
       - Aluno eliminado pelo fechamento diário (`status = 'ELIMINADO'`, `eliminated_at = D`, `balance_minutes = -120`) aparece em `cuiudosFracotes` com `dataEliminacao = D` e `saldoFormatado = "-2h 00min"`, e **não** aparece em `rankingBancoHoras`.
       - Após `MASTER` chamar `POST /api/v1/admin/users/{id}/reactivate`, o aluno **desaparece** de `cuiudosFracotes` e **reaparece** em `rankingBancoHoras` com `saldoMinutos = 0`.
    6. **Visibilidade para Aluno Eliminado:** Token do aluno `ELIMINADO` chamando `GET /api/v1/dashboard` recebe normalmente as 3 listas preenchidas (vendo a si próprio em `cuiudosFracotes`).
    7. **Impacto de Remoção Administrativa de Horas na Meta de Hoje:** Se um aluno tinha `130` min hoje e o `MASTER` remove `20` min (ficando `110` min líquidos hoje), ele deixa de aparecer em `cuiudosMetaHoje` imediatamente.
  - Executar `./mvnw test` em `./codebase/backend` e confirmar **100% de aprovação de toda a suíte das Sprints 1 a 9.5**.

- [ ] **T9.5.8 — Validar lint, build do Frontend e execução integrada via `docker compose up --build -d`:**
  - Executar `npm run lint` e `npm run build` em `./codebase/frontend` sem erros.
  - Subir containers com `docker compose up --build -d` e verificar saúde nos logs.

---

## 4. Protocolo de Validação Humana (Obrigatório Antes da Sprint 10)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Subir o Ambiente Atualizado:**
   - Executar `docker compose up --build -d` na raiz do repositório.
2. **Validar Ordem Visual e Layout dos 3 Cards na Home (`http://localhost:3000/`):**
   - Confirmar que, logo abaixo do card principal (onde termina `"Cuiudos estudando"`), aparecem os **3 cards limpos separados** exatamente nesta ordem:
     1. **`Cuiudos que já bateram a meta de hoje`**
     2. **`Banco de horas por cuiudo`**
     3. **`Cuiudos fracotes`**
   - Conferir que todos os títulos, cabeçalhos, estados vazios e valores estão em **100% PT-BR** com alinhamento tabular limpo.
3. **Validar Exclusão do `MASTER` e Visibilidade para Todos os Perfis:**
   - Logado como **`admin` (`MASTER`)**, acessar `/` e confirmar que ele consegue visualizar os 3 cards, mas **`Administrador Master` não aparece listado em nenhuma das 3 tabelas**.
   - Logado como **aluno `ATIVO`** e como **aluno `ELIMINADO`**, confirmar que ambos visualizam os 3 cards corretamente (com o destaque `"(você)"` na sua própria linha).
4. **Validar `"Banco de horas por cuiudo"`:**
   - Com pelo menos 2 alunos ativos com saldos diferentes (e quantidades diferentes de bloqueios), confirmar que a ordenação está do **maior saldo para o menor** e exibe corretamente as colunas `#`, `Aluno`, `Banco de horas` e `Bloqueios`.
5. **Validar `"Cuiudos que já bateram a meta de hoje"` (Incluindo Sessão em Andamento):**
   - Validar com um aluno que tenha `>= 2h` acumuladas hoje (seja por sessões finalizadas ou somando uma sessão `EM_ANDAMENTO` — o Programador pode fornecer um pequeno `UPDATE` SQL opcional no ambiente local para simular `119` min já estudados hoje e o aluno iniciar uma sessão por `1` minuto para vê-lo entrar ao vivo na tabela com badge `"Estudando agora"`!).
6. **Validar `"Cuiudos fracotes"` e Reativação:**
   - Com um aluno `ELIMINADO`, confirmar que ele aparece em **`Cuiudos fracotes`** com **ícone de caveira**, **data da eliminação (`DD/MM/AAAA`)** e **saldo final** (ex.: `-2h 00min`), e **não** aparece em `"Banco de horas por cuiudo"`.
   - Reativar esse aluno em `/admin/usuarios` como `admin`, voltar à Home (`/`) e confirmar que ele **saiu** de `"Cuiudos fracotes"` e **voltou** para `"Banco de horas por cuiudo"` com `0h 00min`.

---

## 5. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.10`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint9_5_logs.md`.
3. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-9.5): tabelas de meta de hoje, ranking banco de horas e cuiudos fracotes na Home (v0.1.10)"
   git tag -a v0.1.10 -m "Sprint 9.5 concluída e validada - Rankings e Tabelas da Home"
   git push origin main --follow-tags
   ```