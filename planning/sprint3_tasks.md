# Sprint 3 — Mock Frontend (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.3` (anterior `0.1.2` $\rightarrow$ tag `v0.1.3`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/layout-details.md` (Design System completo, cores, tipografia, logo, cabeçalho, telas 1 a 6, modais e prévias `previa1.png` a `previa5.png`)  
> - `especification/architecture-details.md` (Seções 2.2, 3 e 7 — contratos JSON dos endpoints)  
> - `planning/sprint2_logs.md` (endpoints mockados disponíveis no backend)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Implementar o asset do frontend (`./codebase/frontend`) com **todas as telas e modais da aplicação** em **100% PT-BR**, visualmente fiéis às prévias (`previa1.png` a `previa5.png`) e ao Design System GECOMP (`layout-details.md`), já conectadas aos endpoints mockados do backend da Sprint 2 — **ainda sem mecanismo real de autenticação nem bloqueio de acesso entre rotas**.
* **Entregável:** Telas protótipo navegáveis, fiéis ao resultado final e integradas ao BFF mockado para validação visual e ajustes humanos.
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** alterar código do backend (`./codebase/backend`) — já entregue na Sprint 2.
  * **NÃO** implementar guards reais de autenticação, armazenamento de JWT ou bloqueio de rotas por perfil (`STUDENT` vs `MASTER`) — pertencem à **Sprint 4**.
  * **NÃO** implementar lógica real de cronômetro/persistência de sessões de estudo — pertence à **Sprint 5**.
  * **NÃO** implementar persistência real de conteúdos — pertence à **Sprint 6**.
  * **NÃO** implementar lógica de desligamento automático de 2 horas nem aviso sonoro Web Audio — pertencem à **Sprint 7**.
  * **NÃO** implementar lógica de concessão/consumo automático de bloqueios — pertence à **Sprint 8**.
  * **NÃO** implementar o Menu Mobile Drawer (`Sheet`) nem proxy `/api/bff` para Cookies `HttpOnly` — pertencem à **Sprint 10** (manter apenas classes responsivas Tailwind para não quebrar o layout em viewports menores).

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Componentes Shadcn/UI, Contratos TypeScript, Formatadores e Cliente BFF

- [x] **T3.1 — Instalar componentes Shadcn/UI necessários e configurar notificações (`Toaster`):**
  - Instalar via CLI do Shadcn/UI (ou criar em `src/components/ui/` seguindo o padrão Radix + Tailwind configurado na Sprint 1):
    - `input`, `label`, `dialog`, `alert-dialog`, `table`, `select`, `tooltip`, `separator`, `sonner` (toast).
  - Registrar `<Toaster richColors position="top-right" />` e `<TooltipProvider>` no `src/app/layout.tsx`.

- [x] **T3.2 — Criar contratos TypeScript (`src/types/api.ts`) espelhando os DTOs da Sprint 2:**
  - Tipar exatamente os contratos JSON definidos em `architecture-details.md` Seção 7 e implementados na Sprint 2:
    - `UserRole` (`'MASTER' | 'STUDENT'`), `UserStatus` (`'ATIVO' | 'ELIMINADO' | 'REMOVIDO'`), `CalendarDayStatus` (`'VERDE' | 'AMARELO' | 'VERMELHO' | 'CAVEIRA' | 'NEUTRO' | 'EM_ABERTO'`), `SessionStatus`.
    - `UserSummary`, `LoginRequest`, `LoginResponse`, `RegisterRequest`, `RegisterResponse`, `MessageResponse`.
    - `ActiveSession`, `TimeoutAlert`, `CalendarDay`, `CalendarMonth`, `TopContent`, `OnlineStudent`, `DashboardData`, `ContentItem`.
    - `StartStudyRequest`, `StartStudyResponse`, `StopStudyResponse`.
    - `AdminCreateUserRequest`, `ReactivateUserRequest`, `ReactivateUserResponse`, `GrantBlocksRequest`, `GrantBlocksResponse`, `CreateContentRequest`, `AdminSession`, `ForceStopSessionRequest`, `RemoveHoursRequest`, `RemoveHoursResponse`, `AuditLogItem`.
    - `ApiErrorResponse` e `FieldErrorDetail`.

- [x] **T3.3 — Criar utilitários de formatação PT-BR (`src/lib/formatters.ts`):**
  - `formatMinutesToHoursMinutes(minutes: number): string`: ex. `240` $\rightarrow$ `"4h 00min"`, `0` $\rightarrow$ `"0h 00min"`, `-90` $\rightarrow$ `"-1h 30min"`.
  - `formatMinutesToHHMM(minutes: number): string`: ex. `118` $\rightarrow$ `"01:58"`, `42` $\rightarrow$ `"00:42"`.
  - `formatMonthYearPTBR(ano: number, mes: number): string`: ex. `(2026, 12)` $\rightarrow$ `"Dezembro 2026"` (com inicial maiúscula).
  - `formatDatePTBR(dateStr: string): string`: converte `"YYYY-MM-DD"` ou ISO-8601 para `"DD/MM/AAAA"`.
  - `formatDateTimePTBR(isoStr: string): string`: converte ISO-8601 para `"DD/MM HH:MM"` no fuso `America/Sao_Paulo`.

- [x] **T3.4 — Criar cliente HTTP BFF (`src/lib/api-client.ts`):**
  - Ler base URL de `process.env.NEXT_PUBLIC_API_BASE_URL ?? 'http://localhost:8080/api/v1'`.
  - Encapsular `fetch` enviando `Content-Type: application/json` e `X-Requested-With: CuiudoWeb`.
  - Tratar respostas não-`2xx` extraindo `ApiErrorResponse.mensagem` em PT-BR e lançando erro tipado `ApiClientError`.
  - Expor métodos organizados por domínio (`auth`, `dashboard`, `contents`, `studies`, `admin`) chamando os respectivos endpoints mockados do backend.

---

### Bloco B — Navegação Superior Desktop e Layout Autenticado

- [x] **T3.5 — Criar `src/components/layout/AppHeader.tsx` (Desktop Header conforme `layout-details.md` Seção 2.2):**
  - Altura `h-16`, fundo `#FFFFFF`, borda inferior `border-b border-slate-200`, `sticky top-0 z-40`.
  - Container interno `max-w-5xl mx-auto px-4 sm:px-6 h-full flex items-center justify-between gap-4`.
  - **Esquerda:** `logo-gecomp.jpg` (`36x36px` via `next/image`, `rounded-lg`) + `"Desafio Cuiudo"` (`font-bold text-lg text-slate-900`) clicável para `/`.
  - **Centro-Esquerda (Links de navegação — todos visíveis na Sprint 3 para conferência visual):**
    - `Início` (`/`)
    - `Usuários` (`/admin/usuarios`)
    - `Conteúdos` (`/admin/conteudos`)
    - `Gerenciar Horas` (`/admin/horas`)
    - Destacar rota ativa (usando `usePathname()`) com `text-red-700 bg-red-50 font-semibold px-3 py-1.5 rounded-md`.
  - **Direita:**
    - Nome de exibição mockado (ex.: `"Guilherme Ottz"`) + `Badge` discreto (`"Master"` ou `"Ativo"`).
    - Botão `Sair` (`variant="outline"`, `size="sm"`, ícone `LogOut`) que redireciona para `/login`.

- [x] **T3.6 — Criar layout da área autenticada (`src/app/(authenticated)/layout.tsx`):**
  - Renderizar `<AppHeader />` no topo e `<main className="max-w-5xl mx-auto px-4 sm:px-6 py-6">{children}</main>` sobre fundo `bg-slate-50 min-h-[calc(100vh-4rem)]`.
  - Garantir que `/login` e `/cadastro` fiquem **fora** desse grupo `(authenticated)` para não exibirem a barra superior.

---

### Bloco C — Telas Públicas (`/login` e `/cadastro` — `previa1.png` e `previa3.png`)

- [x] **T3.7 — Implementar Tela de Login (`src/app/login/page.tsx`) fiel a `previa1.png` e `layout-details.md` Seção 3.1:**
  - Layout centralizado (`min-h-screen flex items-center justify-center bg-slate-50 p-4`).
  - Card Shadcn (`max-w-md w-full p-6 sm:p-8 bg-white rounded-xl border border-slate-200 shadow-sm`).
  - Cabeçalho centralizado: `logo-gecomp.jpg` (`64x64px`, `priority`), `<h1>` `"Desafio Cuiudo"` (`text-2xl font-bold text-slate-900`), `<p>` `"Entrar na sua conta"` (`text-sm text-slate-600`).
  - Formulário validado com `react-hook-form` + `zod` (mensagens em PT-BR):
    - Campo `"Usuário"` (`placeholder="Digite seu usuário"`).
    - Campo `"Senha"` (`placeholder="••••••••"`) com botão interno `Eye` / `EyeOff` para alternar visibilidade.
    - Alerta de erro inline (`bg-red-50 border border-red-200 text-red-700 text-sm p-3 rounded-md`) exibido caso o endpoint retorne erro.
    - Botão primário largura total (`h-11 bg-red-700 hover:bg-red-800 text-white font-semibold`): **`Entrar`**.
  - Ao submeter: chama `apiClient.auth.login(values)`, exibe toast `"Login realizado (modo protótipo)!"` e redireciona via `router.push('/')`.
  - Rodapé do card: divisor `my-5 border-t border-slate-200` + `"Não tem conta? "` + link vermelho **`Cadastre-se`** (`/cadastro`).

- [x] **T3.8 — Implementar Tela de Cadastro (`src/app/cadastro/page.tsx`) fiel a `previa3.png` e `layout-details.md` Seção 3.2:**
  - Card centralizado (`max-w-md w-full p-6 sm:p-8 bg-white rounded-xl border border-slate-200 shadow-sm`).
  - Cabeçalho: `logo-gecomp.jpg` (`56x56px`), `<h1>` `"Desafio Cuiudo"`, subtítulo `"Criar nova conta"`.
  - Formulário validado com `react-hook-form` + `zod` (mensagens em PT-BR):
    - `"Usuário"` (3–40 chars, dica `"Apenas letras, números, ponto ou underline"`).
    - `"Nome de exibição"` (3–80 chars, placeholder `"Como você aparecerá para os outros alunos"`).
    - `"Senha"` (mínimo 6 caracteres, botão exibir/ocultar).
    - `"Confirmar senha"` (validação `.refine` garantindo igualdade com `Senha`).
  - Caixa informativa: `"Você iniciará com 1 bloqueio de ofensiva. Seu primeiro desconto diário ocorrerá apenas no próximo dia útil."` (`bg-slate-50 border border-slate-200 rounded-md p-3 text-xs text-slate-600`).
  - Botão largura total (`h-11 bg-red-700 hover:bg-red-800 text-white font-semibold`): **`Cadastrar`**.
  - Ao submeter: chama `apiClient.auth.register(...)`, exibe toast `"Cadastro realizado com sucesso! Faça login para começar."` e redireciona para `/login`.
  - Rodapé: `"Já possui conta? "` + link **`Voltar ao login`** (`/login`).

---

### Bloco D — Tela Home (`/`) e Modais (`previa2.png` e `previa4.png`)

- [x] **T3.9 — Criar componentes da Home em `src/components/home/`:**
  - **`StatusBanners.tsx`:**
    - Renderizar condicionalmente:
      - Se `usuario.status === 'ELIMINADO'`: banner escuro (`bg-slate-900 text-white border-l-4 border-red-600 p-4 rounded-lg mb-6`) com ícone `Skull`, título `"Você foi eliminado do desafio"` e mensagem completa em PT-BR.
      - Se `sessaoAtiva !== null`: banner verde suave (`bg-emerald-50 border border-emerald-300 p-4 rounded-lg mb-6`) exibindo indicador pulsante, `"Estudando agora: [conteudoNome]"`, tempo tabular `HH:MM` e botão `"Finalizar estudo"` (`bg-slate-900 text-white`) chamando mock `apiClient.studies.stop()`.
  - **`OffensiveCalendar.tsx`:**
    - Barra de navegação mensal (`<`, `"Dezembro 2026"`, `>`) permitindo avançar/retroceder meses e rebuscar `GET /api/v1/dashboard?ano=...&mes=...`.
    - Grade de 7 colunas (`Dom`, `Seg`, `Ter`, `Qua`, `Qui`, `Sex`, `Sáb`) alinhando corretamente o dia 1 ao dia da semana correspondente do mês/ano.
    - Aplicar fielmente as cores semânticas de `layout-details.md` Seção 1.1 (`VERDE` com `Check`, `AMARELO`, `VERMELHO` com `ShieldAlert`, `CAVEIRA` com `Skull`, `NEUTRO`, `EM_ABERTO` tracejado vermelho) e `Tooltip` Shadcn exibindo data (`DD/MM/AAAA`), descrição do status e minutos estudados.
    - Legenda compacta abaixo da grade (`Verde: ≥ 2h`, `Amarelo: Banco`, `Vermelho: Bloqueio`, `Caveira: Derrota`).
    - Linha inferior (`mt-4 pt-3 border-t border-slate-100 flex items-center gap-2`): ícone `Shield` (`text-red-700`) + **`Bloqueios de Ofensiva: {usuario.bloqueios}`**.
  - **`HourBankAndTopContents.tsx`:**
    - Card `"BANCO DE HORAS"` (`bg-slate-50 border border-slate-200 rounded-lg p-4`), valor grande tabular (`text-3xl font-bold tabular-nums`, ex.: `4h 00min`) e subtexto `"Desconto automático de 2h em dias úteis às 23:59:59."`.
    - Seção `"Conteúdos mais estudados:"` com até 3 itens (`1º Lugar`, `2º Lugar`, `3º Lugar`, medalhas/cores ouro `#D97706`, prata e bronze, tempo formatado `Xh YYmin`) e estado vazio `"Você ainda não registrou horas de estudo."`.
  - **`OnlineStudentsSection.tsx`:**
    - **Regra obrigatória (`layout-details.md` Seção 3.3):** Cabeçalho da seção com título **`Cuiudos estudando`** + badge `{alunosOnline.length} online` à esquerda, e botão primário **`Iniciar estudo`** (`bg-red-700 hover:bg-red-800 text-white h-10 px-5 font-semibold`, ícone `Play`) posicionado **logo acima da tabela** à direita (quando `status === 'ATIVO'` e sem sessão ativa; exibe `"Finalizar estudo"` se já houver sessão ativa; oculto se `ELIMINADO`).
    - Tabela Shadcn (`Aluno`, `Conteúdo`, `Tempo estudando` em `HH:MM` `tabular-nums`) em `>= 640px` e cards compactos em `< 640px`, mais estado vazio `"Nenhum cuiudo estudando no momento. Seja o primeiro a começar!"`.

- [x] **T3.10 — Criar Modal `"Iniciar estudo"` (`src/components/home/StartStudyModal.tsx` — `previa4.png`):**
  - Componente `Dialog` Shadcn aberto ao clicar em `"Iniciar estudo"`.
  - Título `"Iniciar nova sessão de estudo"`, subtítulo `"Selecione o conteúdo que você irá estudar agora."`.
  - Busca conteúdos ativos via `GET /api/v1/contents`, exibe opções selecionáveis com destaque visual ao selecionar, estado vazio caso a lista venha vazia, caixa informativa sobre o limite automático de 2 horas, botão `"Cancelar"` e botão **`Confirmar início`** (`bg-red-700 text-white`).
  - Ao confirmar: chama `apiClient.studies.start({ contentId })`, fecha o modal e exibe toast `"Sessão de estudo iniciada (modo protótipo)!"`.

- [x] **T3.11 — Montar Página Home (`src/app/(authenticated)/page.tsx` — `previa2.png`):**
  - Utilizar `useSWR` para buscar `GET /api/v1/dashboard` (`ano`, `mes`).
  - Renderizar `StatusBanners`, o cartão principal branco (`bg-white rounded-xl border border-slate-200 shadow-sm p-6`) com grid superior de 2 colunas (`OffensiveCalendar` + `HourBankAndTopContents`), o **divisor horizontal tracejado** (`my-6 border-t-2 border-dashed border-slate-300`), `OnlineStudentsSection` e `StartStudyModal`.
  - Incluir skeleton/estado de carregamento limpo enquanto os dados chegam.

---

### Bloco E — Telas Administrativas (`/admin/*` — `previa5.png`)

- [x] **T3.12 — Criar redirecionamento `/admin` (`src/app/(authenticated)/admin/page.tsx`):**
  - Redirecionar (`redirect('/admin/usuarios')`) ao acessar `/admin`.

- [x] **T3.13 — Implementar Gestão de Usuários (`src/app/(authenticated)/admin/usuarios/page.tsx`):**
  - Cabeçalho com título `"Gestão de Usuários"`, subtítulo `"Adicione, remova, reative usuários eliminados e distribua cartas de bloqueio."` e botão **`+ Novo Usuário`** (`bg-red-700 text-white`).
  - Barra de filtros: input `"Buscar por nome ou usuário..."` + botões de filtro (`Todos`, `Ativos`, `Eliminados`).
  - Tabela consumindo `GET /api/v1/admin/users` com colunas `Nome`, `Usuário`, `Status` (badge `Ativo` verde / `Eliminado` escuro com ícone `Skull`), `Banco de Horas` (`Xh YYmin` tabular), `Bloqueios` e `Ações`:
    - Botão **`Distribuir Bloqueios`**: abre `Dialog` com input numérico `Quantidade (+N)` e `Motivo`, chamando `POST /api/v1/admin/users/{id}/blocks`.
    - Botão **`Reativar`** (visível somente para linhas `ELIMINADO`): abre `Dialog` explicando que o saldo negativo será zerado e o próximo desconto ocorrerá no próximo dia útil, com campo `Bloqueios extras` e `Motivo`, chamando `POST /api/v1/admin/users/{id}/reactivate`.
    - Botão **`Remover`** (oculto para `perfil === 'MASTER'`): abre `AlertDialog` de confirmação chamando `DELETE /api/v1/admin/users/{id}`.
  - Modal **`+ Novo Usuário`**: campos `Usuário`, `Nome de exibição`, `Senha`, chamando `POST /api/v1/admin/users`.

- [x] **T3.14 — Implementar Gestão de Conteúdos (`src/app/(authenticated)/admin/conteudos/page.tsx`):**
  - Cabeçalho `"Gestão de Conteúdos"`, subtítulo `"Adicione ou remova conteúdos disponíveis para registro de estudo."`.
  - Card de adição rápida com input `"Nome do novo conteúdo (ex.: Cálculo I)"` e botão **`Adicionar conteúdo`** (`bg-red-700 text-white`) chamando `POST /api/v1/admin/contents`.
  - Tabela consumindo `GET /api/v1/admin/contents` (`Nome`, `Situação` — `Ativo`/`Removido`, `Criado em`, `Ações`) com botão **`Remover`** (apenas para ativos) abrindo `AlertDialog` esclarecendo que o histórico já estudado pelos alunos é preservado, chamando `DELETE /api/v1/admin/contents/{id}`.

- [x] **T3.15 — Implementar Remoção de Horas e Sessões (`src/app/(authenticated)/admin/horas/page.tsx`):**
  - Cabeçalho `"Remoção de Horas e Sessões"`, subtítulo `"Encerre sessões esquecidas abertas ou remova horas creditadas indevidamente."`.
  - Filtro `Select` por usuário (`Todos os usuários` + usuários da lista).
  - Tabela consumindo `GET /api/v1/admin/sessions` (`Aluno`, `Conteúdo`, `Início`, `Status`, `Creditado`, `Removido`, `Disponível`, `Ações`):
    - Se `status === 'EM_ANDAMENTO'`: botão **`Encerrar Sessão`** abrindo `Dialog` com `Minutos válidos a manter (0 a 120)` e `Motivo obrigatório`, chamando `POST /api/v1/admin/sessions/{id}/force-stop`.
    - Se finalizada e `minutosRemoviveis > 0`: botão **`Remover Horas`** abrindo `Dialog` com `Minutos a remover (1 até [disponível])` e `Motivo obrigatório`, chamando `POST /api/v1/admin/sessions/{id}/remove-hours`.
  - Seção inferior `"Histórico de Ajustes Administrativos"` consumindo `GET /api/v1/admin/audit-logs` e exibindo data/hora, administrador, ação, usuário alvo, delta e motivo.

---

### Bloco F — Verificação Estática, Build e Protocolo de Validação Humana

- [ ] **T3.16 — Validar Lint, Build Next.js e Execução Integrada via Docker Compose:**
  - Executar `npm run lint` e `npm run build` em `./codebase/frontend` garantindo zero erros TypeScript ou ESLint.
  - Subir ambos os containers com `docker compose up --build -d` e verificar integração real do frontend (`:3000`) consumindo o backend mockado (`:8080`).

---

> **Situação registrada em 2026-12-13:** T3.1–T3.15 implementadas no código. T3.16 permanece pendente de instalação de dependências, lint, build e validação integrada no ambiente local.

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 4)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Subir o Ambiente Completo:**
   - Executar `docker compose up --build -d` na raiz do projeto e aguardar `backend` (`healthy`) e `frontend` (`Up`).
2. **Conferência Visual Tela a Tela (Comparando com `especification/files/previa1.png` a `previa5.png`):**
   - **Login (`http://localhost:3000/login` vs `previa1.png`):**
     - Verificar logotipo GECOMP nítido, título `"Desafio Cuiudo"`, campos `"Usuário"` e `"Senha"` (com botão olho), botão vermelho `"Entrar"` e link `"Cadastre-se"`.
     - Clicar em `"Entrar"` (preenchendo qualquer usuário/senha) e confirmar redirecionamento para a Home.
   - **Cadastro (`http://localhost:3000/cadastro` vs `previa3.png`):**
     - Verificar os 4 campos (`Usuário`, `Nome de exibição`, `Senha`, `Confirmar senha`), aviso sobre 1 bloqueio inicial e dia útil seguinte, validação de senhas divergentes em PT-BR e link `"Voltar ao login"`.
   - **Home (`http://localhost:3000/` vs `previa2.png`):**
     - Verificar Calendário Mensal à esquerda com navegação `<` / `>`, cores semânticas (`Verde`, `Amarelo`, `Vermelho`, `Em Aberto`), tooltips ao passar o mouse, legenda e contador `"Bloqueios de Ofensiva"` na parte inferior esquerda.
     - Verificar `"BANCO DE HORAS"` (`4h 00min`) e `"Conteúdos mais estudados:"` (`1º Lugar: AOC`, `2º Lugar: ASDL`, `3º Lugar: ALC`) à direita.
     - Verificar divisor horizontal tracejado e o botão **`Iniciar estudo`** posicionado **logo acima da tabela** `"Cuiudos estudando"` (com tempos em `HH:MM`).
   - **Modal `"Iniciar estudo"` (`previa4.png`):**
     - Clicar em `"Iniciar estudo"`, verificar lista de conteúdos carregada do backend mockado, selecionar um item e clicar em `"Confirmar início"`.
   - **Painel Administrativo (`previa5.png`):**
     - Navegar pelo cabeçalho para **`Usuários`** (`/admin/usuarios`), **`Conteúdos`** (`/admin/conteudos`) e **`Gerenciar Horas`** (`/admin/horas`).
     - Testar abertura de cada modal (`+ Novo Usuário`, `Distribuir Bloqueios`, `Reativar`, `Remover`, `Adicionar conteúdo`, `Encerrar Sessão`, `Remover Horas`) e conferir o histórico de ajustes administrativos.
3. **Verificação de Idioma e Identidade:**
   - Confirmar que **100% dos textos visíveis** nas telas, modais, tooltips e mensagens de validação estão em **PT-BR** e que não há nenhuma referência a `PokeAPI` ou `PPTNC Poke Deck`.
   - Solicitar ao usuário eventual feedback visual/UX desejado antes de iniciar a Sprint 4.

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.3`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint3_logs.md`.
3. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-3): telas prototipo completas em PT-BR integradas ao BFF mockado (v0.1.3)"
   git tag -a v0.1.3 -m "Sprint 3 concluída e validada - Mock Frontend"
   git push origin main --follow-tags
   ```