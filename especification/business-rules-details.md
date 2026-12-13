# Especificação Detalhada de Regras de Negócio — Projeto Desafio Cuiudo

> **Documento fonte:** [`business-rules.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/business-rules.md)  
> **Documentos relacionados:** [`project.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/project.md), [`layout.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/layout.md), [`planning.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/planning/planning.md)  
> **Escopo:** Definição exaustiva do domínio, regras de negócio, máquina de estados, modelagem de banco de dados SQLite, algoritmos temporais, consultas SQL e análise de riscos/conflitos antes do início do código.

---

## 1. Convenções Gerais, Domínio e Fuso Horário

1. **Identidade do Projeto:** Todo o domínio, nomenclatura de entidades, mensagens e payloads pertencem exclusivamente ao projeto **Desafio Cuiudo** (nenhuma referência a `PokeAPI` ou `PPTNC Poke Deck`).
2. **Idioma:** Toda regra, enumeração visível ao usuário, descrição de extrato e mensagem de erro deve ser expressa em **Português do Brasil (PT-BR)**.
3. **Fuso Horário Oficial (`America/Sao_Paulo`):**
   - Todas as regras de virada do dia (`00:00:00`), fechamento diário (`23:59:59`), cálculo de dia útil (segunda a sexta-feira), concessão de ciclos de 30 dias e agrupamento do calendário utilizam exclusivamente o fuso **`America/Sao_Paulo`**.
   - Timestamps persistidos no SQLite devem ser armazenados no padrão **ISO-8601 UTC** (`YYYY-MM-DDTHH:MM:SSZ`) e convertidos explicitamente para `America/Sao_Paulo` na camada de domínio ao calcular datas lógicas (`reference_date`).
   - Datas lógicas de calendário (`reference_date`, `first_deduction_date`, `next_block_grant_date`, `eliminated_at`) são persistidas em formato **`YYYY-MM-DD`** já no fuso `America/Sao_Paulo`.
4. **Unidade de Medida e Precisão de Tempo:**
   - Contam apenas **horas e minutos**; segundos **não** são contabilizados no banco de horas nem nos relatórios.
   - Para eliminar imprecisão de ponto flutuante, **todos os saldos, durações creditadas e metas são armazenados em inteiros de minutos (`INTEGER`)**:
     - Meta diária em dia útil: **`120` minutos** (`2 horas`).
     - Limite máximo de uma sessão contínua: **`120` minutos** (`2 horas`).
     - Valor inteiro de minutos de um intervalo: `floor(segundos_decorridos / 60)`.
   - **Formatação de exibição (PT-BR):**
     - Banco de horas e Top 3 conteúdos: exibidos em horas e minutos (ex.: `4h 00min` ou `4h 15min`; valores negativos no extrato/pós-derrota como `-1h 30min`).
     - Cronômetro de usuários online: exibido em formato `HH:MM` (ex.: `01:58`), representando horas e minutos decorridos sem exibição obrigatória de segundos na listagem geral.

---

## 2. Perfis de Usuário, Cadastro e Ciclo de Vida

### 2.1 Perfis (`role`)

| Perfil | Origem | Isento do Desafio (`is_challenge_exempt`) | Permissões Principais |
| :--- | :--- | :---: | :--- |
| **`MASTER`** | Criado automaticamente no bootstrap do sistema (`seed`). | **Sim (`1`)** | Acessar painel administrativo: criar/remover/reativar usuários, distribuir bloqueios, adicionar/remover conteúdos e remover horas/encerrar sessões esquecidas. Também pode visualizar a Home. |
| **`STUDENT`** | Auto-cadastro público (`/cadastro`) ou criado pelo `MASTER`. | **Não (`0`)** | Participar do desafio diário, visualizar Home, iniciar/finalizar sessões de estudo (enquanto `ATIVO`) e acompanhar seu histórico. |

> [!NOTE]
> **Resolução de Conflito — Credenciais do Usuário Master (`business-rules.md` vs `archicterure.md`):**  
> `business-rules.md` define usuário/senha padrão `admin/admin`, enquanto `archicterure.md` proíbe credenciais hardcoded no código-fonte.  
> **Decisão adotada:** No bootstrap da aplicação, caso não exista nenhum registro com `role = 'MASTER'`, o backend lê `ADMIN_DEFAULT_USERNAME` e `ADMIN_DEFAULT_PASSWORD` das variáveis de ambiente (definidos como `admin`/`admin` no `.env` local de desenvolvimento e via Secret Manager em produção), aplica o hash **BCrypt** (fator de custo mínimo `10`, recomendado `12`) e cria o usuário `MASTER` com `is_challenge_exempt = 1`, `balance_minutes = 0`, `block_cards = 0` e `status = 'ATIVO'`.

### 2.2 Regras de Auto-Cadastro e Criação de Participante (`STUDENT`)

1. A tela de **Cadastro** é acessível exclusivamente a partir de um botão/link na tela de **Login** (única área não autenticada além do próprio Login).
2. Campos obrigatórios no cadastro:
   - `username`: identificador único de login (normalizado com `trim` e case-insensitive `COLLATE NOCASE`, 3 a 40 caracteres alfanuméricos/underscore/ponto).
   - `display_name`: nome de exibição do aluno na tabela `"Cuiudos estudando"` (3 a 80 caracteres).
   - `password`: senha em texto plano trafegada via HTTPS/HTTP local e imediatamente convertida em **BCrypt** no backend antes da persistência (mínimo de 6 caracteres no cadastro público; nunca armazenada ou logada em claro).
3. Estado inicial imediato de todo novo `STUDENT`:
   - `status = 'ATIVO'` (entra imediatamente ativo no desafio, sem fila de aprovação).
   - `balance_minutes = 0`.
   - `block_cards = 1` (registro inicial `INITIAL_GRANT` em `block_card_ledger`).
   - `first_deduction_date`: **próximo dia útil** após a data de criação em `America/Sao_Paulo`:
     - Seg–Qui $\rightarrow$ dia seguinte (`+1 dia`).
     - Sex $\rightarrow$ próxima segunda-feira (`+3 dias`).
     - Sáb $\rightarrow$ próxima segunda-feira (`+2 dias`).
     - Dom $\rightarrow$ próxima segunda-feira (`+1 dia`).
   - `next_block_grant_date`: `created_date_sp.plusDays(30)` (30 dias corridos após a data do cadastro).
4. Caso um usuário novo estude no próprio dia do cadastro (antes de `first_deduction_date`), os minutos estudados já acumulam no seu `balance_minutes` e, se somarem $\ge 120$ minutos naquele dia, o dia já aparece como **VERDE** no calendário; caso contrário, fica **NEUTRO** (sem desconto).

### 2.3 Máquina de Estados do Usuário (`status`)

```mermaid
stateDiagram-v2
    [*] --> ATIVO : Cadastro público ou criação pelo Master
    ATIVO --> ELIMINADO : Fechamento diário (dia útil) com saldo < 0 e block_cards == 0
    ELIMINADO --> ATIVO : Reativação pelo Master (zera saldo negativo e reinicia próximo dia útil)
    ATIVO --> REMOVIDO : Remoção pelo Master (soft delete)
    ELIMINADO --> REMOVIDO : Remoção pelo Master (soft delete)
```

#### Comportamento por estado:
- **`ATIVO`**:
  - Faz login normalmente.
  - Pode iniciar e finalizar sessões de estudo.
  - Aparece na lista de usuários do painel administrativo e participa do desafio (se `is_challenge_exempt = 0`).
- **`ELIMINADO`** (perdeu o desafio):
  - **Consegue fazer login normalmente** e acessar a Home em modo **somente leitura**.
  - A interface exibe o banner/aviso de eliminação e a **caveirinha** no dia em que perdeu o desafio, porém **não exibe o botão `"Iniciar estudo"`**.
  - O backend retorna **`403 Forbidden`** (código de domínio em PT-BR) caso tente chamar `POST /api/v1/studies/start`.
  - Não sofre novos descontos diários de `-120` min nem recebe novos bloqueios de 30 dias enquanto permanecer `ELIMINADO`.
  - Caso estivesse com alguma sessão aberta por inconsistência prévia no instante da eliminação, ela é encerrada antes do cálculo de fechamento.
- **`REMOVIDO`** (exclusão lógica pelo Master):
  - Não consegue mais fazer login (`401 Unauthorized` / conta desativada).
  - Se possuía sessão `EM_ANDAMENTO` no momento da remoção, a sessão é encerrada imediatamente (`FINALIZADA_ADMIN`) com `0` minutos adicionais ou minutos até o corte, removendo-o da lista online.
  - Soft delete (`deleted_at` preenchido) preserva a integridade referencial das tabelas de auditoria (`hour_ledger`, `admin_adjustments`) e dos snapshots do Vault.

---

## 3. Regras das Sessões de Estudo

### 3.1 Catálogo de Conteúdos (`contents`)
1. O usuário só pode escolher conteúdos cadastrados e ativos (`is_active = 1`) no banco de dados.
2. Apenas o usuário `MASTER` pode adicionar novos conteúdos ou remover conteúdos existentes.
3. A remoção de um conteúdo pelo `MASTER` realiza **soft delete** (`is_active = 0`, `deleted_at = now()`):
   - O conteúdo deixa imediatamente de aparecer no modal de seleção de `"Iniciar estudo"`.
   - O histórico de sessões passadas e o ranking de **"3 conteúdos mais estudados"** dos alunos permanecem íntegros (não apagam horas já conquistadas).
   - Caso exista uma sessão `EM_ANDAMENTO` usando um conteúdo recém-removido, a sessão continua válida até ser encerrada normalmente (não quebra o fluxo em andamento).

### 3.2 Início, Unicidade e Encerramento Manual
1. Apenas usuários com `status = 'ATIVO'` podem iniciar uma sessão.
2. **Exclusividade de sessão ativa:** Um usuário só pode ter **no máximo 1 sessão `EM_ANDAMENTO`** por vez.
   - Garantido no banco via índice único parcial:  
     `CREATE UNIQUE INDEX ux_active_study_session_user ON study_sessions(user_id) WHERE status = 'EM_ANDAMENTO';`
   - Tentativas simultâneas/duplicadas retornam `409 Conflict` (`"Você já possui uma sessão de estudo em andamento."`).
3. Ao clicar em **"Iniciar estudo"**, o usuário seleciona um `content_id` ativo no modal; o backend grava `started_at = now_utc`, `last_checkpoint_at = now_utc`, `status = 'EM_ANDAMENTO'`.
4. Ao clicar em **"Finalizar estudo"**, o backend calcula os minutos decorridos desde `last_checkpoint_at` até `effective_end = MIN(now_utc, started_at + 120 minutos)`, divide na virada do dia se necessário (Seção 3.4), credita o saldo em `balance_minutes`, grava em `study_session_daily_slices` e `hour_ledger`, e encerra com `status = 'FINALIZADA_MANUAL'`.

### 3.3 Limite Máximo de 2 Horas e Desligamento Automático (`Sprint 7`)
1. Nenhuma sessão de estudo contínua pode exceder **`120` minutos (`2 horas`)**.
2. **Mecanismo Backend (Fonte da Verdade):**
   - Um worker agendado executa periodicamente (a cada `30 segundos` enquanto o container estiver ativo) e também antes de qualquer leitura de status/fechamento diário (estratégia **lazy catch-up** para resiliência caso o container fique ocioso no Cloud Run).
   - Para toda sessão `EM_ANDAMENTO` onde `now_utc >= started_at + 120 minutos`:
     - Define `effective_end = started_at + 120 minutos`.
     - Fatiamento/crédito das fatias restantes até `effective_end`.
     - Atualiza `status = 'FINALIZADA_TIMEOUT_2H'`, `ended_at = effective_end`, `timeout_notified = 0`.
3. **Mecanismo Frontend (Feedback Imediato):**
   - A interface acompanha o `started_at` da sessão ativa e, ao completar `02:00:00` (ou ao receber confirmação da API de sessão encerrada com `status = 'FINALIZADA_TIMEOUT_2H'` e `timeout_notified = 0`):
     - Exibe mensagem/modal destacado na tela informando que a sessão atingiu o limite máximo de 2 horas e foi encerrada automaticamente, orientando iniciar nova sessão caso deseje continuar.
     - Emite **aviso sonoro** (Web Audio API / arquivo de áudio embutido com fallback visual caso autoplay esteja bloqueado).
     - Envia confirmação (`POST /api/v1/studies/{id}/ack-timeout`) marcando `timeout_notified = 1` para evitar repetição do alerta após F5.

### 3.4 Algoritmo Determinístico de Divisão na Virada do Dia (`00:00:00 America/Sao_Paulo`)
> **Regra confirmada:** Os minutos de uma sessão que atravessa `00:00:00` (`America/Sao_Paulo`) são divididos entre o dia anterior ($D$) e o dia seguinte ($D+1$).

Para garantir que **não haja perda de minutos de borda**, **nem contagem dupla**, **nem ultrapassagem do teto de 120 minutos**, define-se a função acumulativa monotônica:

$$\text{cumMinutes}(t) = \min\left(120,\ \left\lfloor \frac{\text{secondsBetween}(\text{started\_at}, t)}{60} \right\rfloor\right)$$

Dado um intervalo a processar $[\text{last\_checkpoint\_at},\ t_{\text{limite}}]$ (onde $t_{\text{limite}} = \min(\text{now},\ \text{started\_at} + 120\text{ min})$):
1. Converte `last_checkpoint_at` e $t_{\text{limite}}$ para o fuso `America/Sao_Paulo`.
2. Se estiverem no mesmo dia calendário $D$:
   - $\Delta = \text{cumMinutes}(t_{\text{limite}}) - \text{session.total\_credited\_minutes}$.
   - Se $\Delta > 0$, realiza upsert em `study_session_daily_slices` para `(session_id, D)` somando $\Delta$ minutos, credita $+\Delta$ em `users.balance_minutes` e grava `hour_ledger` (`STUDY_CREDIT`).
   - Atualiza `session.total_credited_minutes += \Delta` e `session.last_checkpoint_at = t_limite`.
3. Se cruzarem uma meia-noite $M$ (`(D + 1) 00:00:00` no fuso `America/Sao_Paulo`, convertida para UTC):
   - **Parte 1 (Dia $D$):** processa até $M$:
     - $\Delta_1 = \text{cumMinutes}(M) - \text{session.total\_credited\_minutes}$.
     - Credita $\Delta_1$ na fatia de $D$ (`study_session_daily_slices` e `hour_ledger` com `reference_date = D`).
     - Atualiza `total_credited_minutes += \Delta_1` e `last_checkpoint_at = M`.
   - **Parte 2 (Dia $D+1$):** processa de $M$ até $t_{\text{limite}}$:
     - $\Delta_2 = \text{cumMinutes}(t_{\text{limite}}) - \text{session.total\_credited\_minutes}$.
     - Credita $\Delta_2$ na fatia de $D+1$ (`study_session_daily_slices` e `hour_ledger` com `reference_date = D+1`).
     - Atualiza `total_credited_minutes += \Delta_2` e `last_checkpoint_at = t_limite`.

#### Exemplo prático de validação:
- Sessão inicia às `23:10:30` de `2026-12-10` e termina às `00:40:20` de `2026-12-11` (duração total real: `89m50s` = `89` min):
  - Em $M = \text{2026-12-11 00:00:00}$: $\text{cumMinutes}(M) = \lfloor 2970 / 60 \rfloor = 49$ min $\rightarrow$ creditados em `2026-12-10`.
  - No término `00:40:20`: $\text{cumMinutes}(t_{\text{limite}}) = \lfloor 5390 / 60 \rfloor = 89$ min $\rightarrow$ $\Delta_2 = 89 - 49 = 40$ min $\rightarrow$ creditados em `2026-12-11`.
  - Total creditado: `49 + 40 = 89` min.
- Sessão inicia às `22:00:30` de `2026-12-10` e sofre timeout de 2h às `00:00:30` de `2026-12-11`:
  - Até $M$: `119` min em `2026-12-10`.
  - No timeout `00:00:30`: $120 - 119 = 1$ min em `2026-12-11`.
  - Total creditado: exatamente `120` min (`2 horas`), sem ultrapassar o teto.

---

## 4. Regras de Bloqueio, Desconto Diário e Calendário

### 4.1 Concessão de Cartas de Bloqueio (`block_cards`)
1. **Inicial:** Todo `STUDENT` começa com **`1` carta de bloqueio**.
2. **Acúmulo a cada 30 dias:** A cada **30 dias corridos** em que o usuário esteja `ATIVO` (e não isento), o sistema concede automaticamente **`+1` carta de bloqueio**, acumulável sem teto máximo:
   - Enquanto `D >= u.next_block_grant_date`:
     - `u.block_cards += 1`
     - Grava `block_card_ledger` (`event_type = 'CYCLE_30_DAYS_GRANT'`, `delta_cards = +1`, `reference_date = u.next_block_grant_date`).
     - `u.next_block_grant_date = u.next_block_grant_date.plusDays(30)`.
3. **Distribuição manual pelo Admin:** O `MASTER` pode conceder $+N$ ($N \ge 1$) cartas de bloqueio a qualquer `STUDENT` ativo (ou durante reativação), registrando `ADMIN_GRANT` em `block_card_ledger` e log em `admin_adjustments`.

### 4.2 Consumo de Bloqueio e Desconto às `23:59:59`
1. **Horário lógico de fechamento do dia $D$:** `23:59:59` (`America/Sao_Paulo`).
   - **Nota operacional (Cloud Run & Precisão de 1 segundo):** Para que um aluno que estudou de `22:00:00` a `23:59:59` ou até `00:00:00` não perca o último minuto nem deixe o dia sem fechar caso a instância Cloud Run escale para zero à meia-noite, o fechamento referente ao dia $D$ é executado com corte exato em $M = (D+1)\text{ 00:00:00}$ (`America/Sao_Paulo`) — imediatamente após `23:59:59` do dia $D$ — tanto por agendador (`@Scheduled` / Cloud Scheduler) quanto por **catch-up automático idempotente** na inicialização ou primeira requisição de um novo dia!
2. **Ordem estrita de execução para fechar o dia $D$ (em transação única SQLite):**
   - **Passo 1 — Encerramento de sessões vencidas (2h):** Fecha todas as sessões `EM_ANDAMENTO` cujo `started_at + 120 minutos <= M`.
   - **Passo 2 — Checkpoint de sessões abertas na virada do dia:** Para toda sessão `EM_ANDAMENTO` com `last_checkpoint_at < M`, executa o fatiamento até $M$ (Seção 3.4), creditando os minutos estudados no dia $D$ até o fim do dia $D$, sem encerrar a sessão que ainda esteja dentro das 2h!
   - **Passo 3 — Concessão de bloqueios de 30 dias:** Para todo `STUDENT` `ATIVO` com `next_block_grant_date <= D`, concede os bloqueios vencidos (garantindo que um bloqueio completado no dia $D$ já possa salvá-lo no fechamento do próprio dia $D$).
   - **Passo 4 — Avaliação por usuário `STUDENT` com `status = 'ATIVO'` e `deleted_at IS NULL` (onde `DATE(created_at, 'America/Sao_Paulo') <= D`):**
     - Calcula `studied_net_D` = $\sum (\text{credited\_minutes} - \text{removed\_minutes})$ de `study_session_daily_slices` do usuário para `reference_date = D`.
     - **Ramo 1 — Fim de semana (`Sábado` ou `Domingo`) OU dia de isenção inicial (`D < u.first_deduction_date`):**
       - **Não há desconto de `-120` min.** (`deducted_minutes = 0`).
       - Se `studied_net_D >= 120`: `calendar_status = 'VERDE'`.
       - Senão (`0 <= studied_net_D < 120`): `calendar_status = 'NEUTRO'`.
       - *(Observação: quaisquer minutos estudados entre `1` e `119` continuam somados no `balance_minutes` do usuário, apenas o quadrado do calendário fica neutro por não ter atingido a meta de 2 horas.)*
     - **Ramo 2 — Dia útil (`Segunda` a `Sexta`) com `D >= u.first_deduction_date`:**
       - Aplica desconto diário: `deducted_minutes = 120`, `new_balance = u.balance_minutes - 120`.
       - Registra `hour_ledger` (`DAILY_DEDUCTION`, `delta_minutes = -120`, `balance_after_minutes = new_balance`).
       - **Se `new_balance < 0`:**
         - **Se `u.block_cards >= 1`:**
           - Consome 1 bloqueio: `u.block_cards -= 1`, registra `AUTO_CONSUME` (`-1`) em `block_card_ledger`.
           - **Zera o saldo negativo:** registra `BLOCK_CARD_COMPENSATION` (`delta_minutes = -new_balance`, `balance_after_minutes = 0`) em `hour_ledger` e define `u.balance_minutes = 0`.
           - `calendar_status = 'VERMELHO'`, `block_consumed = 1`, `closing_balance_minutes = 0`.
         - **Senão (`u.block_cards == 0`):**
           - Usuário perde o desafio: `u.status = 'ELIMINADO'`, `u.eliminated_at = D`, `u.balance_minutes = new_balance`.
           - `calendar_status = 'CAVEIRA'`, `block_consumed = 0`, `closing_balance_minutes = new_balance`.
       - **Senão (`new_balance >= 0`):**
         - `u.balance_minutes = new_balance`.
         - Se `studied_net_D >= 120`: `calendar_status = 'VERDE'`.
         - Senão (`studied_net_D < 120`): `calendar_status = 'AMARELO'`.
     - Insere o registro consolidado em `daily_calendar_status`.
   - **Passo 5:** Registra `D` como `CONCLUIDO` em `daily_job_runs` (garantindo que $D$ nunca seja processado duas vezes).

### 4.3 Tabela Resumo das Cores do Calendário

| Status Visual | Código | Condição Exata |
| :--- | :--- | :--- |
| **Verde** | `VERDE` | Dia fechado (útil ou fim de semana) em que o usuário estudou **`>= 120` minutos** (`>= 2h`) líquidos e permaneceu com saldo $\ge 0$ (ou dia corrente em andamento em que já atingiu `>= 120` min hoje). |
| **Amarelo** | `AMARELO` | Dia útil fechado (com desconto ativo) em que estudou **`< 120` minutos**, mas o saldo prévio acumulado no banco cobriu os `-120` minutos mantendo saldo $\ge 0$. |
| **Vermelho** | `VERMELHO` | Dia útil fechado em que após o desconto de `-120` min o saldo ficou **`< 0`** e **1 carta de bloqueio foi gasta** (zerando o saldo para `00:00`). |
| **Caveira** | `CAVEIRA` | Dia útil fechado em que após o desconto de `-120` min o saldo ficou **`< 0`** e o usuário possuía **`0` cartas de bloqueio**, sendo `ELIMINADO`. |
| **Neutro / Sem Cor** | `NEUTRO` | Sábado/domingo com `< 120` min estudados, dia de cadastro/reativação antes de `first_deduction_date` com `< 120` min, dias anteriores ao ingresso ou dias após eliminação. |
| **Em Aberto (Hoje)** | `EM_ABERTO` | Estado calculado em tempo real apenas para o dia corrente ainda não fechado quando o usuário `ATIVO` ainda tem `< 120` min estudados hoje. |

---

## 5. Ações Exclusivas do Usuário Master (`admin`)

Todas as ações abaixo exigem `role = 'MASTER'` (retornam `403 Forbidden` para `STUDENT`) e registram obrigatoriamente uma linha em `admin_adjustments`:

1. **Gestão de Usuários:**
   - **Criar usuário:** cria `STUDENT` (ou outro `MASTER` se explicitamente permitido? **Regra segura:** interface cria `STUDENT` com senha em BCrypt, saldo inicial `0`, `1` bloqueio e próximo dia útil como `first_deduction_date`).
   - **Remover usuário:** soft delete (`status = 'REMOVIDO'`, `deleted_at = now_utc`), encerrando eventual sessão ativa. Não permite que o `MASTER` remova a si próprio (`400 Bad Request`).
   - **Reativar usuário eliminado (`ELIMINADO` $\rightarrow$ `ATIVO`):**
     - Requer que o usuário esteja `ELIMINADO`.
     - Altera `status = 'ATIVO'` e `eliminated_at = NULL`.
     - Se `balance_minutes < 0`, grava lançamento `ADMIN_REACTIVATION_RESET` em `hour_ledger` ajustando `balance_minutes = 0`.
     - Recalcula `first_deduction_date` para o **próximo dia útil** após a data da reativação (impedindo eliminação imediata no mesmo dia).
     - Reinicia `next_block_grant_date = data_reativacao + 30 dias`.
     - Opcionalmente aceita `grant_block_cards >= 0` no mesmo fluxo.
   - **Distribuir cartas de bloqueio:** soma `cards_to_add >= 1` em `users.block_cards` de um `STUDENT` (não removido) e grava `ADMIN_GRANT` em `block_card_ledger`.
2. **Gestão de Conteúdos:**
   - **Adicionar conteúdo:** insere novo conteúdo único (validação case-insensitive `UNIQUE COLLATE NOCASE`, nome entre 2 e 80 caracteres).
   - **Remover conteúdo:** soft delete (`is_active = 0`, `deleted_at = now_utc`).
3. **Remoção de Horas / Sessões Esquecidas:**
   - **Caso A — Sessão ainda `EM_ANDAMENTO`:** O Master pode encerrar a sessão imediatamente definindo o total de minutos válidos a manter (`kept_minutes` entre `0` e o tempo real decorrido até o teto de 120 min), ou forçar parada com `kept_minutes = 0`. Se a sessão já tiver recebido minutos via checkpoint da meia-noite, o excedente é estornado do mesmo modo que no Caso B.
   - **Caso B — Sessão já finalizada (`FINALIZADA_MANUAL`, `FINALIZADA_TIMEOUT_2H`, etc.):**
     - O Master escolhe a sessão e informa `remove_minutes` ($1 \le \text{remove\_minutes} \le \text{total\_credited\_minutes} - \text{removed\_minutes}$).
     - O sistema abate `remove_minutes` das fatias em `study_session_daily_slices` **da data mais recente para a mais antiga** (pois o esquecimento ocorre no final da sessão).
     - Atualiza `study_sessions.removed_minutes += remove_minutes`, `status = 'AJUSTADA_ADMIN'`.
     - Atualiza `users.balance_minutes -= remove_minutes` e grava `ADMIN_HOUR_REMOVAL` (`-remove_minutes`) em `hour_ledger`.
     - Se alguma fatia pertencer a um dia já fechado em `daily_calendar_status`: atualiza `studied_net_minutes` naquele dia; se `calendar_status = 'VERDE'` cair para `studied_net_minutes < 120`, atualiza para `'AMARELO'` (caso `closing_balance_minutes >= 0` originalmente) sem reexecutar retroativamente bloqueios/eliminações em cascata — o impacto real no saldo recai sobre o `balance_minutes` atual e será avaliado no próximo fechamento diário.
     - Exige campo `reason` (motivo da remoção/ajuste) gravado em `admin_adjustments`.

---

## 6. Modelagem Completa do Banco de Dados SQLite

> **Pragmas obrigatórios na inicialização da conexão:**  
> `PRAGMA foreign_keys = ON;`  
> `PRAGMA journal_mode = WAL;`  
> `PRAGMA synchronous = NORMAL;`  
> `PRAGMA busy_timeout = 5000;`

### 6.1 Diagrama Entidade-Relacionamento

```mermaid
erDiagram
    users ||--o{ study_sessions : realiza
    contents ||--o{ study_sessions : categoriza
    study_sessions ||--o{ study_session_daily_slices : fatiada_em
    users ||--o{ study_session_daily_slices : acumula
    contents ||--o{ study_session_daily_slices : contabiliza
    users ||--o{ hour_ledger : movimenta
    study_sessions ||--o{ hour_ledger : origina
    admin_adjustments ||--o{ hour_ledger : ajusta
    users ||--o{ block_card_ledger : possui
    users ||--o{ daily_calendar_status : consolida
    users ||--o{ admin_adjustments : alvo_ou_autor
```

### 6.2 DDL Completo das Tabelas e Índices

```sql
CREATE TABLE IF NOT EXISTS users (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    username              TEXT NOT NULL COLLATE NOCASE,
    display_name          TEXT NOT NULL,
    password_hash         TEXT NOT NULL,
    role                  TEXT NOT NULL CHECK (role IN ('MASTER', 'STUDENT')),
    status                TEXT NOT NULL CHECK (status IN ('ATIVO', 'ELIMINADO', 'REMOVIDO')),
    is_challenge_exempt   INTEGER NOT NULL DEFAULT 0 CHECK (is_challenge_exempt IN (0, 1)),
    balance_minutes       INTEGER NOT NULL DEFAULT 0,
    block_cards           INTEGER NOT NULL DEFAULT 1 CHECK (block_cards >= 0),
    first_deduction_date  TEXT NOT NULL,     -- YYYY-MM-DD (America/Sao_Paulo)
    next_block_grant_date TEXT NOT NULL,     -- YYYY-MM-DD (America/Sao_Paulo)
    eliminated_at         TEXT NULL,         -- YYYY-MM-DD (America/Sao_Paulo)
    created_at            TEXT NOT NULL,     -- ISO-8601 UTC
    updated_at            TEXT NOT NULL,     -- ISO-8601 UTC
    deleted_at            TEXT NULL          -- ISO-8601 UTC
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_users_username_active
    ON users(username) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS ix_users_status_exempt
    ON users(status, is_challenge_exempt) WHERE deleted_at IS NULL;


CREATE TABLE IF NOT EXISTS contents (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    name               TEXT NOT NULL COLLATE NOCASE,
    is_active          INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1)),
    created_by_user_id INTEGER NOT NULL REFERENCES users(id),
    created_at         TEXT NOT NULL,
    deleted_at         TEXT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_contents_name_active
    ON contents(name) WHERE is_active = 1;


CREATE TABLE IF NOT EXISTS study_sessions (
    id                     INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id                INTEGER NOT NULL REFERENCES users(id),
    content_id             INTEGER NOT NULL REFERENCES contents(id),
    started_at             TEXT NOT NULL, -- ISO-8601 UTC
    last_checkpoint_at     TEXT NOT NULL, -- ISO-8601 UTC
    ended_at               TEXT NULL,     -- ISO-8601 UTC
    status                 TEXT NOT NULL CHECK (
                               status IN (
                                   'EM_ANDAMENTO',
                                   'FINALIZADA_MANUAL',
                                   'FINALIZADA_TIMEOUT_2H',
                                   'FINALIZADA_ADMIN',
                                   'AJUSTADA_ADMIN'
                               )
                           ),
    total_credited_minutes INTEGER NOT NULL DEFAULT 0 CHECK (total_credited_minutes >= 0 AND total_credited_minutes <= 120),
    removed_minutes        INTEGER NOT NULL DEFAULT 0 CHECK (removed_minutes >= 0 AND removed_minutes <= total_credited_minutes),
    timeout_notified       INTEGER NOT NULL DEFAULT 0 CHECK (timeout_notified IN (0, 1)),
    created_at             TEXT NOT NULL,
    updated_at             TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_active_study_session_user
    ON study_sessions(user_id) WHERE status = 'EM_ANDAMENTO';

CREATE INDEX IF NOT EXISTS ix_study_sessions_status_started
    ON study_sessions(status, started_at);


CREATE TABLE IF NOT EXISTS study_session_daily_slices (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    session_id       INTEGER NOT NULL REFERENCES study_sessions(id),
    user_id          INTEGER NOT NULL REFERENCES users(id),
    content_id       INTEGER NOT NULL REFERENCES contents(id),
    reference_date   TEXT NOT NULL, -- YYYY-MM-DD (America/Sao_Paulo)
    credited_minutes INTEGER NOT NULL CHECK (credited_minutes >= 0),
    removed_minutes  INTEGER NOT NULL DEFAULT 0 CHECK (removed_minutes >= 0 AND removed_minutes <= credited_minutes),
    created_at       TEXT NOT NULL,
    updated_at       TEXT NOT NULL,
    UNIQUE(session_id, reference_date)
);

CREATE INDEX IF NOT EXISTS ix_slices_user_date
    ON study_session_daily_slices(user_id, reference_date);

CREATE INDEX IF NOT EXISTS ix_slices_user_content
    ON study_session_daily_slices(user_id, content_id);


CREATE TABLE IF NOT EXISTS admin_adjustments (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    admin_user_id  INTEGER NOT NULL REFERENCES users(id),
    target_user_id INTEGER NOT NULL REFERENCES users(id),
    action_type    TEXT NOT NULL CHECK (
                       action_type IN (
                           'CREATE_USER',
                           'DELETE_USER',
                           'REACTIVATE_USER',
                           'GRANT_BLOCK_CARDS',
                           'CREATE_CONTENT',
                           'DELETE_CONTENT',
                           'REMOVE_HOURS',
                           'FORCE_STOP_SESSION'
                       )
                   ),
    session_id     INTEGER NULL REFERENCES study_sessions(id),
    content_id     INTEGER NULL REFERENCES contents(id),
    minutes_delta  INTEGER NULL,
    cards_delta    INTEGER NULL,
    reason         TEXT NOT NULL,
    created_at     TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_admin_adjustments_target_created
    ON admin_adjustments(target_user_id, created_at DESC);


CREATE TABLE IF NOT EXISTS hour_ledger (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id               INTEGER NOT NULL REFERENCES users(id),
    reference_date        TEXT NOT NULL, -- YYYY-MM-DD (America/Sao_Paulo)
    entry_type            TEXT NOT NULL CHECK (
                              entry_type IN (
                                  'STUDY_CREDIT',
                                  'DAILY_DEDUCTION',
                                  'BLOCK_CARD_COMPENSATION',
                                  'ADMIN_HOUR_REMOVAL',
                                  'ADMIN_REACTIVATION_RESET'
                              )
                          ),
    delta_minutes         INTEGER NOT NULL,
    balance_after_minutes INTEGER NOT NULL,
    session_id            INTEGER NULL REFERENCES study_sessions(id),
    admin_adjustment_id   INTEGER NULL REFERENCES admin_adjustments(id),
    description           TEXT NOT NULL,
    created_at            TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_hour_ledger_user_created
    ON hour_ledger(user_id, created_at DESC);


CREATE TABLE IF NOT EXISTS block_card_ledger (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id             INTEGER NOT NULL REFERENCES users(id),
    reference_date      TEXT NOT NULL, -- YYYY-MM-DD (America/Sao_Paulo)
    event_type          TEXT NOT NULL CHECK (
                            event_type IN (
                                'INITIAL_GRANT',
                                'CYCLE_30_DAYS_GRANT',
                                'AUTO_CONSUME',
                                'ADMIN_GRANT'
                            )
                        ),
    delta_cards         INTEGER NOT NULL,
    balance_after_cards INTEGER NOT NULL CHECK (balance_after_cards >= 0),
    admin_adjustment_id INTEGER NULL REFERENCES admin_adjustments(id),
    description         TEXT NOT NULL,
    created_at          TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_block_card_ledger_user_created
    ON block_card_ledger(user_id, created_at DESC);


CREATE TABLE IF NOT EXISTS daily_calendar_status (
    id                      INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id                 INTEGER NOT NULL REFERENCES users(id),
    reference_date          TEXT NOT NULL, -- YYYY-MM-DD (America/Sao_Paulo)
    studied_net_minutes     INTEGER NOT NULL DEFAULT 0,
    deducted_minutes        INTEGER NOT NULL DEFAULT 0,
    block_consumed          INTEGER NOT NULL DEFAULT 0 CHECK (block_consumed IN (0, 1)),
    calendar_status         TEXT NOT NULL CHECK (
                                calendar_status IN ('VERDE', 'AMARELO', 'VERMELHO', 'CAVEIRA', 'NEUTRO')
                            ),
    closing_balance_minutes INTEGER NOT NULL,
    closed_at               TEXT NOT NULL,
    UNIQUE(user_id, reference_date)
);

CREATE INDEX IF NOT EXISTS ix_daily_calendar_user_date
    ON daily_calendar_status(user_id, reference_date);


CREATE TABLE IF NOT EXISTS daily_job_runs (
    reference_date  TEXT PRIMARY KEY, -- YYYY-MM-DD (America/Sao_Paulo)
    executed_at     TEXT NOT NULL,
    processed_users INTEGER NOT NULL DEFAULT 0,
    status          TEXT NOT NULL CHECK (status IN ('CONCLUIDO', 'FALHOU'))
);
```

---

## 7. Consultas SQL Essenciais do Domínio

### 7.1 Resumo do Usuário Logado (Banco de Horas, Bloqueios e Status)
```sql
SELECT
    u.id,
    u.username,
    u.display_name,
    u.role,
    u.status,
    u.is_challenge_exempt,
    u.balance_minutes,
    u.block_cards,
    u.eliminated_at
FROM users u
WHERE u.id = :userId
  AND u.deleted_at IS NULL;
```

### 7.2 Top 3 Conteúdos Mais Estudados pelo Usuário
```sql
SELECT
    c.id AS content_id,
    c.name AS content_name,
    SUM(s.credited_minutes - s.removed_minutes) AS total_net_minutes
FROM study_session_daily_slices s
INNER JOIN contents c ON c.id = s.content_id
WHERE s.user_id = :userId
GROUP BY c.id, c.name
HAVING SUM(s.credited_minutes - s.removed_minutes) > 0
ORDER BY total_net_minutes DESC, c.name ASC
LIMIT 3;
```
*(Nota: caso exista uma sessão `EM_ANDAMENTO`, o Top 3 contabiliza sessões/fatias já consolidadas; opcionalmente o backend pode somar os minutos ainda não checkpointados da sessão ativa do dia corrente para feedback dinâmico).*

### 7.3 Alunos Estudando no Momento ("Cuiudos estudando")
```sql
SELECT
    ss.id AS session_id,
    u.id AS user_id,
    u.display_name,
    c.id AS content_id,
    c.name AS content_name,
    ss.started_at
FROM study_sessions ss
INNER JOIN users u ON u.id = ss.user_id
INNER JOIN contents c ON c.id = ss.content_id
WHERE ss.status = 'EM_ANDAMENTO'
  AND u.deleted_at IS NULL
ORDER BY ss.started_at ASC;
```
*(O backend calcula `elapsed_minutes = MIN(120, floor((now_utc - started_at) / 60))` antes de retornar ao frontend).*

### 7.4 Calendário Mensal do Usuário (Dias Fechados + Dia Atual em Andamento)
```sql
-- 1) Dias já fechados do mês (ex: '2026-12-01' a '2026-12-31')
SELECT
    reference_date,
    studied_net_minutes,
    deducted_minutes,
    block_consumed,
    calendar_status,
    closing_balance_minutes
FROM daily_calendar_status
WHERE user_id = :userId
  AND reference_date BETWEEN :monthStart AND :monthEnd
ORDER BY reference_date ASC;

-- 2) Minutos já consolidados no dia corrente (:todayDate, ainda não fechado)
SELECT
    COALESCE(SUM(credited_minutes - removed_minutes), 0) AS today_net_minutes
FROM study_session_daily_slices
WHERE user_id = :userId
  AND reference_date = :todayDate;
```
*(Ao montar a resposta do dia corrente `:todayDate` no serviço: soma `today_net_minutes` + minutos decorridos ainda não fatiados de uma eventual sessão `EM_ANDAMENTO` hoje. Se o usuário estiver `ATIVO` e a soma for $\ge 120$, retorna status provisório `VERDE`; se `< 120`, retorna `EM_ABERTO`; se o usuário estiver `ELIMINADO`, o dia atual não ganha mais marcação).*

### 7.5 Sessões Elegíveis a Timeout de 2 Horas
```sql
SELECT *
FROM study_sessions
WHERE status = 'EM_ANDAMENTO'
  AND datetime(started_at, '+120 minutes') <= datetime(:nowUtc);
```

### 7.6 Última Data Fechada (para Catch-Up Idempotente)
```sql
SELECT MAX(reference_date) AS last_closed_date
FROM daily_job_runs
WHERE status = 'CONCLUIDO';
```
*(Caso `daily_job_runs` esteja vazio, utiliza a menor data `DATE(created_at)` entre os usuários `STUDENT` para iniciar o catch-up até `yesterday_sp`, garantindo que dias sem servidor ativo nunca fiquem sem fechamento).*

### 7.7 Lista de Sessões para Remoção de Horas pelo Master
```sql
SELECT
    ss.id AS session_id,
    u.id AS user_id,
    u.username,
    u.display_name,
    c.name AS content_name,
    ss.started_at,
    ss.ended_at,
    ss.status,
    ss.total_credited_minutes,
    ss.removed_minutes,
    (ss.total_credited_minutes - ss.removed_minutes) AS removable_minutes
FROM study_sessions ss
INNER JOIN users u ON u.id = ss.user_id
INNER JOIN contents c ON c.id = ss.content_id
WHERE u.deleted_at IS NULL
  AND (
      ss.status = 'EM_ANDAMENTO'
      OR (ss.total_credited_minutes - ss.removed_minutes) > 0
  )
ORDER BY ss.started_at DESC
LIMIT :limit OFFSET :offset;
```

---

## 8. Riscos, Conflitos e Pontos de Atenção Documentados

1. **Conflito `admin/admin` vs. Proibição de Segredos Hardcoded:**
   - Resolvido via leitura exclusiva de variáveis de ambiente no bootstrap (`ADMIN_DEFAULT_USERNAME` e `ADMIN_DEFAULT_PASSWORD`), com `.env` ignorado no `.gitignore` e `.env.example` documentado.
   - **Risco em produção:** Nunca deixar `admin/admin` em produção no GCP (`pptnc-stage`); definir senha forte no Secret Manager antes do deploy público.
2. **Inatividade do Container no Cloud Run à Meia-Noite (`23:59:59`):**
   - Como o Cloud Run pode escalar para `0` instâncias quando não há requisições (`min-instances=0`), depender apenas de `@Scheduled` em memória falharia em dias sem tráfego à noite.
   - **Mitigação obrigatória:** Combinar **Cloud Scheduler** (disparando um endpoint interno protegido `POST /api/v1/internal/jobs/daily-closing` às `00:00:05 America/Sao_Paulo`) **com** uma rotina idempotente de **catch-up automático** executada na inicialização da aplicação e antes de leituras críticas caso `yesterday_sp` ainda não conste em `daily_job_runs`.
3. **Sessão `EM_ANDAMENTO` quando o Aluno Remove ou Fecha o Navegador:**
   - Mesmo com o alerta sonoro/visual no frontend após 2h, o navegador pode ser fechado sem clicar em "Finalizar".
   - O timeout no backend garante teto absoluto de `120` minutos; e caso o aluno tenha esquecido mesmo antes de 2h (ou fechado 2h completas sem estudar de fato), o Master possui a ferramenta de **remoção de horas** e encerramento forçado.
4. **Reativação e Ajuste Retroativo de Horas:**
   - Caso o Master remova horas de uma sessão já fechada em um dia passado, a correção deduz diretamente do `balance_minutes` atual e do ranking Top 3, sem recalcular em cascata bloqueios ou eliminações de dias posteriores (evitando efeitos colaterais imprevisíveis). Se a remoção deixar o saldo negativo hoje, o próximo fechamento avaliará normalmente.
5. **Concorrência de Escrita no SQLite:**
   - SQLite permite apenas **um escritor por vez**. Além de `journal_mode = WAL`, `busy_timeout = 5000` e `max-instances = 1` no Cloud Run, operações de fechamento diário, início/fim de sessão e remoção de horas pelo Admin devem ocorrer dentro de transações curtas e sincronizadas no backend (`@Transactional` + lock de aplicação no serviço de fechamento).
