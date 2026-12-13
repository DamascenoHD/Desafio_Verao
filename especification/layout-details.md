# Especificação Detalhada de Layout e UX — Projeto Desafio Cuiudo

> **Documento fonte:** [`layout.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/layout.md)  
> **Documentos relacionados:** [`project.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/project.md), [`business-rules-details.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/business-rules-details.md), [`architecture-details.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/architecture-details.md), [`planning.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/planning/planning.md)  
> **Referências visuais originais:** [`logo_quadrado.jpg`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/logo_quadrado.jpg), [`wireframe1.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/wireframe1.png), [`home.jpg`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/home.jpg)  
> **Escopo:** Design System completo, paleta de cores, tipografia, componentes Shadcn/UI, comportamento responsivo (Desktop + Menu Mobile), especificação textual detalhada de **todas as páginas** em 100% PT-BR e catálogo das prévias de alta resolução (`previa1.png` a `previa6.png`).

---

## 1. Diretrizes Gerais de UX, Idioma e Identidade Visual

1. **Obrigatoriedade 100% PT-BR:**
   - Todos os títulos, rótulos, placeholders, mensagens de erro, tooltips, datas, badges, botões e cabeçalhos de tabela devem estar exclusivamente em **Português do Brasil (PT-BR)**.
   - Os rótulos em inglês observados no wireframe legado [`wireframe1.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/wireframe1.png) (`"PPTNC POKE DECK"`, `"Username"`, `"Password"`, `"ENTER"`) ficam oficialmente substituídos por **`"Desafio Cuiudo"`**, **`"Usuário"`**, **`"Senha"`** e **`"Entrar"`**.
2. **Logotipo e Qualidade de Imagens:**
   - O emblema oficial do Grêmio da Engenharia de Computação (GECOMP/UFMG) em [`logo_quadrado.jpg`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/logo_quadrado.jpg) deve ser copiado para `./codebase/frontend/public/images/logo-gecomp.jpg` e renderizado via `next/image` com proporção `1:1`, bordas suavemente arredondadas (`rounded-lg`), `priority` nas telas iniciais e alta nitidez (`sizes` adequados, sem upscaling borrado).
3. **Estética e Biblioteca Visual:**
   - **Shadcn/UI + Tailwind CSS** em tema claro (`Light Mode`) de alto contraste, respeitando a sobriedade estrutural dos wireframes originais com acabamento moderno, limpo e legível em desktop e mobile.

### 1.1 Paleta de Cores e Tokens Semânticos

| Token / Uso | Cor Hex | Classe Tailwind / HSL | Aplicação |
| :--- | :--- | :--- | :--- |
| **Primária (Vermelho GECOMP)** | `#B91C1C` | `bg-red-700` (`hover:bg-red-800`) | Botões principais (`Entrar`, `Cadastrar`, `Iniciar estudo`, `Confirmar início`), foco ativo e destaques de marca |
| **Texto sobre Primária** | `#FFFFFF` | `text-white` | Rótulos dos botões principais |
| **Secundária / Grafite Escuro** | `#0F172A` | `text-slate-900` / `bg-slate-900` | Títulos, cabeçalhos, ícone de caveira e botões secundários escuros |
| **Fundo Geral (`background`)** | `#F8FAFC` | `bg-slate-50` | Fundo da viewport em todas as páginas |
| **Superfície de Card (`card`)** | `#FFFFFF` | `bg-white` | Cartões principais, modais e tabelas |
| **Superfície Secundária (`muted`)** | `#F1F5F9` | `bg-slate-100` | Bloco de resumo da Home (inspirado em `home.jpg`), cabeçalhos de tabela e estados neutros |
| **Bordas e Divisores (`border`)** | `#E2E8F0` / `#CBD5E1` | `border-slate-200` / `border-slate-300` | Contorno de cards, inputs e divisor tracejado acima de `"Cuiudos estudando"` |
| **Texto Principal** | `#0F172A` | `text-slate-900` | Conteúdo principal e valores numéricos |
| **Texto Secundário** | `#475569` | `text-slate-600` | Subtítulos, legendas e metadados |
| **Acento Dourado (GECOMP)** | `#D97706` | `text-amber-600` | Medalha de 1º lugar no Top 3 e alertas informativos |

#### Cores Semânticas do Calendário de Ofensiva (`layout.md`):

| Estado (`calendar_status`) | Cor de Fundo | Borda | Texto / Ícone | Significado Exibido no Tooltip |
| :--- | :--- | :--- | :--- | :--- |
| **`VERDE`** | `#DCFCE7` (`bg-green-100`) com indicador `#16A34A` (`bg-green-600`) | `#16A34A` (`border-green-600`) | `#14532D` / `#FFFFFF` + ícone `Check` | `"Meta cumprida: Xh YYmin estudados"` |
| **`AMARELO`** | `#FEF9C3` (`bg-yellow-100`) com indicador `#EAB308` (`bg-yellow-500`) | `#CA8A04` (`border-yellow-600`) | `#713F12` | `"Coberto pelo banco de horas (Xh YYmin estudados)"` |
| **`VERMELHO`** | `#FEE2E2` (`bg-red-100`) com indicador `#DC2626` (`bg-red-600`) | `#DC2626` (`border-red-600`) | `#7F1D1D` + ícone `ShieldAlert` | `"Bloqueio de ofensiva gasto (-2h sem saldo)"` |
| **`CAVEIRA`** | `#1E293B` (`bg-slate-800`) | `#0F172A` (`border-slate-900`) | `#F8FAFC` + ícone `Skull` (`lucide-react`) | `"Desafio perdido neste dia (saldo negativo sem bloqueio)"` |
| **`NEUTRO`** | `#F1F5F9` (`bg-slate-100`) | `#E2E8F0` (`border-slate-200`) | `#94A3B8` (`text-slate-400`) | `"Dia sem desconto (fim de semana / pré-início)"` |
| **`EM_ABERTO`** (hoje) | `#FFFFFF` (`bg-white`) | `#B91C1C` tracejada (`border-dashed border-red-700`) | `#0F172A` font-bold | `"Dia atual em andamento (Xh YYmin até agora)"` |

### 1.2 Tipografia e Espaçamentos
- **Família Sans Principal:** `Inter` (`--font-sans`), pesos `400` (corpo), `500` (rótulos), `600` (subtítulos/botões) e `700` (títulos e KPIs).
- **Família Monoespaçada / Tabular:** `JetBrains Mono` (`--font-mono`) ou classe `tabular-nums` aplicada a **todos** os contadores de tempo (`04h 00min`, `01:58`, `00:42`, cronômetro ao vivo), garantindo alinhamento vertical perfeito nas tabelas e ausência de oscilação horizontal a cada tick.
- **Container Máximo:** `max-w-5xl mx-auto px-4 sm:px-6 py-6` para a área autenticada.
- **Touch Targets Mobile:** Botões, links do drawer e células clicáveis do calendário com altura/área mínima de `40px–44px`.

---

## 2. Arquitetura de Navegação e Menu Mobile (`Sprint 10`)

### 2.1 Layout Público (`/login`, `/cadastro`)
- Sem barra de navegação superior.
- Centralização vertical e horizontal (`min-h-screen flex items-center justify-center bg-slate-50 p-4`).

### 2.2 Barra Superior Autenticada — Desktop (`>= 768px` / `md:flex`)
- **Altura:** `h-16` (`64px`), fundo `#FFFFFF`, borda inferior `1px solid #E2E8F0`, `sticky top-0 z-40`.
- **Esquerda:** Logotipo `logo-gecomp.jpg` (`36x36px`) + texto `"Desafio Cuiudo"` em negrito (`18px`), clicável levando para `/`.
- **Centro-Esquerda (Links de Navegação):**
  - Para todos os usuários autenticados: **`Início`** (`/`).
  - Exclusivo para **`role === 'MASTER'`** (oculto no DOM para `STUDENT`):
    - **`Usuários`** (`/admin/usuarios`)
    - **`Conteúdos`** (`/admin/conteudos`)
    - **`Gerenciar Horas`** (`/admin/horas`)
  - O item da rota ativa recebe sublinhado/pill crimson (`text-red-700 bg-red-50 font-semibold`).
- **Direita:**
  - Identificação do usuário: `nomeExibicao` + Badge de perfil (`Master` em azul/grafite se admin; `Eliminado` em vermelho escuro se `ELIMINADO`).
  - Botão discreto (`variant="outline"`): **`Sair`** (com ícone `LogOut`).

### 2.3 Menu Mobile Funcional (`< 768px` / `md:hidden` — `Sprint 10`)
- **Cabeçalho Mobile (`h-14`):** Logotipo `logo-gecomp.jpg` (`32x32px`) + `"Desafio Cuiudo"` à esquerda; botão ícone hambúrguer (`Menu` de `lucide-react`, `44x44px`, `aria-label="Abrir menu de navegação"`) à direita.
- **Drawer Lateral (`Sheet` Shadcn/UI, lado direito):**
  - Cabeçalho do drawer: Nome de exibição do usuário, `@username` e badge de status (`Ativo` / `Eliminado` / `Master`).
  - Lista vertical de navegação (`gap-2`, botões largura total `h-11 justify-start`):
    - `Início` (`/`)
    - *(Se `MASTER`):* divisor `"Administração"` + `Gestão de Usuários` (`/admin/usuarios`), `Gestão de Conteúdos` (`/admin/conteudos`), `Remoção de Horas` (`/admin/horas`).
  - Rodapé do drawer: botão de largura total **`Sair da conta`** (`variant="destructive"` / outline vermelho).
  - Ao clicar em qualquer link, o drawer fecha automaticamente após iniciar a navegação.

---

## 3. Detalhamento Completo de Todas as Páginas e Modais

### 3.1 Tela 1: Login (`/login`)
- **Referência:** [`wireframe1.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/wireframe1.png) $\rightarrow$ **Prévia:** [`previa1.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa1.png)
- **Estrutura Visual:**
  - Card Shadcn (`max-w-md w-full p-6 sm:p-8 bg-white rounded-xl border border-slate-200 shadow-sm`).
  - **Cabeçalho do Card (centralizado):**
    - `logo-gecomp.jpg` (`64x64px`, `mx-auto mb-3`).
    - `<h1>`: `"Desafio Cuiudo"` (`text-2xl font-bold text-slate-900`).
    - `<p>`: `"Entrar na sua conta"` (`text-sm text-slate-600`).
  - **Formulário:**
    - Campo 1: Label `"Usuário"`, input `text`, placeholder `"Digite seu usuário"`, `autoComplete="username"`.
    - Campo 2: Label `"Senha"`, input `password`, placeholder `"••••••••"`, `autoComplete="current-password"`, botão interno com ícone olho (`Eye`/`EyeOff`) para alternar visibilidade.
    - Alerta de erro inline (quando `401` ou erro de validação): caixa vermelha suave (`bg-red-50 border-red-200 text-red-700 text-sm p-3 rounded-md`), ex.: `"Usuário ou senha inválidos."`.
    - Botão primário largura total (`h-11 bg-red-700 hover:bg-red-800 text-white font-semibold`): **`Entrar`** (exibe spinner + `"Entrando..."` durante requisição).
  - **Rodapé do Card:**
    - Linha divisória sutil (`my-5 border-t border-slate-200`).
    - Botão/Link centralizado (`business-rules.md` L8): `"Não tem conta? "` + link em destaque vermelho **`Cadastre-se`** (`/cadastro`).

---

### 3.2 Tela 2: Cadastro (`/cadastro`)
- **Referência:** Derivada de `business-rules.md` L8 $\rightarrow$ **Prévia:** [`previa3.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa3.png)
- **Estrutura Visual:**
  - Card Shadcn (`max-w-md w-full p-6 sm:p-8 bg-white rounded-xl border border-slate-200 shadow-sm`).
  - **Cabeçalho do Card:**
    - `logo-gecomp.jpg` (`56x56px`), `<h1>`: `"Desafio Cuiudo"`, subtítulo: `"Criar nova conta"`.
  - **Formulário (validação Zod em PT-BR):**
    - Campo 1: Label `"Usuário"` (dica: `"Apenas letras, números, ponto ou underline"`, `3–40` caracteres).
    - Campo 2: Label `"Nome de exibição"` (placeholder `"Como você aparecerá para os outros alunos"`, `3–80` caracteres).
    - Campo 3: Label `"Senha"` (mínimo `6` caracteres, botão exibir/ocultar).
    - Campo 4: Label `"Confirmar senha"` (deve coincidir com `Senha`).
    - **Caixa informativa discreta (`bg-slate-50 border border-slate-200 rounded-md p-3 text-xs text-slate-600`):**
      - `"Você iniciará com 1 bloqueio de ofensiva. Seu primeiro desconto diário ocorrerá apenas no próximo dia útil."`
    - Botão primário largura total (`h-11 bg-red-700 hover:bg-red-800 text-white`): **`Cadastrar`**.
    - Após sucesso (`201 Created`): exibe toast `"Cadastro realizado com sucesso! Faça login para começar."` e redireciona para `/login`.
  - **Rodapé:** Link centralizado `"Já possui conta? "` + **`Voltar ao login`** (`/login`).

---

### 3.3 Tela 3: Home (`/`)
- **Referência:** [`home.jpg`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/home.jpg) e `layout.md` $\rightarrow$ **Prévia:** [`previa2.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa2.png)
- **Faixas de Estado no Topo (Condicionais):**
  1. **Banner de Eliminação (`status === 'ELIMINADO'`):**
     - Card escuro/avermelhado (`bg-slate-900 text-white border-l-4 border-red-600 p-4 rounded-lg mb-6`) com ícone `Skull`:
       - Título: `"Você foi eliminado do desafio"`
       - Texto: `"Seu banco de horas ficou negativo sem bloqueios disponíveis em DD/MM/AAAA. Você pode continuar acompanhando seu histórico e os colegas estudando, mas não pode mais iniciar novos estudos."`
  2. **Banner de Sessão Ativa (`sessaoAtiva !== null`):**
     - Card destacado (`bg-emerald-50 border border-emerald-300 p-4 rounded-lg mb-6 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4`):
       - Esquerda: Indicador pulsante verde + `"Estudando agora: "` **`[conteudoNome]`** + cronômetro tabular ao vivo `HH:MM` (e barra de progresso visual de `0%` a `100%` até `02:00`, alertando quando faltar `< 10 min`).
       - Direita: Botão sólido **`Finalizar estudo`** (`bg-slate-900 hover:bg-slate-800 text-white`).
- **Cartão Principal da Home (`bg-white rounded-xl border border-slate-200 shadow-sm p-6`) — Composição fiel a `home.jpg`:**
  - **Metade Superior — Grid de 2 Colunas (`grid-cols-1 md:grid-cols-12 gap-6 items-start`):**
    - **Coluna Esquerda (`md:col-span-6`):**
      - **Calendário Mensal:**
        - Barra de título com botões `<` e `>` para navegar entre meses e título centralizado (ex.: `"Dezembro 2026"`).
        - Grade de 7 colunas (`Dom`, `Seg`, `Ter`, `Qua`, `Qui`, `Sex`, `Sáb`).
        - Cada dia exibe o número do dia e o estilo visual correspondente (`VERDE` com `✓`, `AMARELO`, `VERMELHO` com escudo, `CAVEIRA` com ícone `Skull`, `NEUTRO`, `EM_ABERTO`).
        - Ao passar o mouse (desktop) ou tocar no dia (mobile), exibe tooltip/detalhe com `Data`, `Status` e `Minutos estudados`.
        - **Legenda Compacta** logo abaixo da grade: 4 mini-badges (`Verde: ≥ 2h`, `Amarelo: Banco`, `Vermelho: Bloqueio`, `Caveira: Derrota`).
      - **Indicador de Bloqueios (`mt-4 pt-3 border-t border-slate-100 flex items-center gap-2`):**
        - Ícone `Shield` (`text-red-700`) + **`Bloqueios de Ofensiva: X`** (exatamente posicionado na parte inferior esquerda acima do divisor, conforme `home.jpg`).
    - **Coluna Direita (`md:col-span-6 space-y-5`):**
      - **Bloco Banco de Horas (`bg-slate-50 border border-slate-200 rounded-lg p-4`):**
        - Rótulo em caixa alta: `"BANCO DE HORAS"` (`text-xs font-semibold tracking-wider text-slate-500`).
        - Valor grande em destaque (`text-3xl font-bold tabular-nums`): ex. **`4h 00min`** (verde/escuro se $\ge 0$, vermelho se $< 0$).
        - Subtexto: `"Desconto automático de 2h em dias úteis às 23:59:59."`
      - **Bloco Top 3 Conteúdos Mais Estudados:**
        - Título: **`Conteúdos mais estudados:`** (`text-base font-semibold text-slate-900 mb-3`).
        - Lista ordenada de até 3 itens com badge de posição (`1º Lugar`, `2º Lugar`, `3º Lugar`), nome do conteúdo e total formatado:
          - `1º Lugar: AOC — 22h 00min` (ícone/cor destaque ouro)
          - `2º Lugar: ASDL — 15h 00min` (prata)
          - `3º Lugar: ALC — 9h 00min` (bronze)
        - Estado vazio: `"Você ainda não registrou horas de estudo."`
  - **Divisor Horizontal Tracejado (`my-6 border-t-2 border-dashed border-slate-300`):** Reproduz fielmente a linha pontilhada de `home.jpg`.
  - **Metade Inferior — Seção de Usuários Online e Botão `"Iniciar estudo"`:**
    - **Regra obrigatória de posicionamento (`layout.md` L22):** O botão **`Iniciar estudo`** fica posicionado **logo acima da tabela de usuários online**, na barra de cabeçalho dessa seção (`flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 mb-4`):
      - Esquerda: Título **`Cuiudos estudando`** + badge de contagem (`2 online` com ponto verde pulsante).
      - Direita (bem acima da tabela):
        - Se `status === 'ATIVO'` e `sessaoAtiva === null`: Botão primário **`Iniciar estudo`** (`bg-red-700 hover:bg-red-800 text-white h-10 px-5 font-semibold` com ícone `Play`), que abre o Modal de seleção de conteúdo.
        - Se `sessaoAtiva !== null`: Botão **`Finalizar estudo`** (`variant="outline"` ou escuro com ícone `Square`).
        - Se `status === 'ELIMINADO'`: **botão omitido** (não aparece na tela, conforme decisão do usuário).
    - **Tabela `"Cuiudos estudando"`:**
      - Em telas `>= 640px`: Tabela Shadcn com colunas `Aluno`, `Conteúdo`, `Tempo estudando` (formato `HH:MM` em fonte tabular).
      - Em telas `< 640px` (Mobile): Lista limpa de cards compactos (`Aluno` em negrito, `Conteúdo` em badge e `HH:MM` à direita).
      - Estado vazio: `"Nenhum cuiudo estudando no momento. Seja o primeiro a começar!"`

---

### 3.4 Modais da Home (`Iniciar Estudo` & `Aviso de 2 Horas`)
- **Modal 1 — `"Iniciar estudo"` (`previa4.png`):**
  - Componente `Dialog` (Shadcn/UI), aberto ao clicar no botão `"Iniciar estudo"`.
  - Título: `"Iniciar nova sessão de estudo"`.
  - Subtítulo: `"Selecione o conteúdo que você irá estudar agora."`.
  - Lista selecionável / `RadioGroup` ou `Select` estilizado com os conteúdos ativos retornados por `GET /api/v1/contents`.
  - Caso não haja nenhum conteúdo cadastrado: aviso `"Nenhum conteúdo cadastrado ainda. Solicite ao administrador."` com botão `"Confirmar início"` desabilitado.
  - Caixa de aviso informativo: `"Sessões são encerradas automaticamente após 2 horas contínuas com aviso visual e sonoro."`.
  - Rodapé: botão `"Cancelar"` (`variant="outline"`) e botão **`Confirmar início`** (`bg-red-700 text-white`).
- **Modal 2 — Alerta de Desligamento Automático após 2 Horas (`Sprint 7`):**
  - Disparado automaticamente ao atingir `02:00` no cronômetro local ou quando `GET /api/v1/dashboard` retornar `alertaTimeoutPendente !== null`.
  - **Aviso Sonoro:** Aciona `AudioContext` (Web Audio API gerando sequência de 3 bipes limpos e audíveis, complementada por fallback `<audio>` caso necessário) respeitando desbloqueio de áudio quando o usuário iniciou a sessão na mesma aba; além de alterar o `document.title` para `"[TEMPO ESGOTADO] Desafio Cuiudo"`.
  - **Aviso Visual (Modal de Alta Prioridade):**
    - Título com ícone `BellRing`: `"Sessão encerrada automaticamente (2 horas)"`
    - Mensagem: `"Você atingiu o limite contínuo de 2 horas estudando [Conteúdo]. Suas 2h foram registradas no banco de horas. Caso deseje continuar estudando, inicie uma nova sessão."`
    - Botão de confirmação: **`Entendi`** (dispara `POST /api/v1/studies/{sessionId}/ack-timeout` e fecha o alerta).

---

### 3.5 Telas Administrativas — Exclusivas `MASTER` (`previa5.png`)
*(Todas compartilham o mesmo layout base, proteção de rota para `perfil === 'MASTER'` e sub-navegação rápida entre as 3 páginas admin; redirecionam para `/` caso um `STUDENT` tente acessar via URL direta).*

#### Tela 4: Gestão de Usuários (`/admin/usuarios`)
- **Cabeçalho:** Título `"Gestão de Usuários"`, subtítulo `"Adicione, remova, reative usuários eliminados e distribua cartas de bloqueio."`, botão primário à direita **`+ Novo Usuário`**.
- **Barra de Filtros:** Input de busca `"Buscar por nome ou usuário..."` + abas/pills de filtro (`Todos`, `Ativos`, `Eliminados`).
- **Tabela Responsiva (cards em mobile):**
  - Colunas: `Nome`, `Usuário`, `Status` (`Ativo` verde / `Eliminado` escuro com caveira), `Banco de Horas` (`Xh YYmin`), `Bloqueios`, `Ações`.
  - **Botões de Ação por Linha:**
    - **`Distribuir Bloqueios`**: abre Modal com campo numérico `Quantidade (+N)` e campo obrigatório `Motivo`, botão `Conceder bloqueios`.
    - **`Reativar`** *(exibido apenas se `status === 'ELIMINADO'`)*: abre Modal informando que o saldo negativo será zerado para `0h 00min` e o desconto recomeçará no próximo dia útil, com campo opcional `Bloqueios extras (0 ou mais)` e campo obrigatório `Motivo`.
    - **`Remover`** *(oculto na linha do próprio Master logado)*: abre `AlertDialog` de confirmação (`"Tem certeza que deseja remover este usuário? Ele perderá o acesso ao sistema."`).
- **Modal `+ Novo Usuário`:** Campos `Usuário`, `Nome de exibição`, `Senha`, botão `Criar usuário`.

#### Tela 5: Gestão de Conteúdos (`/admin/conteudos`)
- **Cabeçalho:** Título `"Gestão de Conteúdos"`, subtítulo `"Adicione ou remova conteúdos disponíveis para registro de estudo."`.
- **Card de Adição Rápida:** Formulário inline com input `"Nome do novo conteúdo (ex.: Cálculo I)"` e botão primário **`Adicionar conteúdo`**.
- **Tabela de Conteúdos:**
  - Colunas: `Nome`, `Situação` (`Ativo` verde / `Removido` cinza), `Criado em` (`DD/MM/AAAA`), `Ações`.
  - Para itens ativos: botão **`Remover`** abrindo `AlertDialog` esclarecendo que o conteúdo sairá da lista de novos estudos, mas preservará as horas históricas já estudadas pelos alunos.

#### Tela 6: Remoção de Horas e Sessões Esquecidas (`/admin/horas`)
- **Cabeçalho:** Título `"Remoção de Horas e Sessões"`, subtítulo `"Encerre sessões esquecidas abertas ou remova horas creditadas indevidamente."`.
- **Filtro:** Seletor por usuário (`Todos os usuários` ou aluno específico) e destaque visual para sessões ainda **`Em andamento`**.
- **Tabela de Sessões:**
  - Colunas: `Aluno`, `Conteúdo`, `Início (DD/MM HH:MM)`, `Status` (`Em andamento`, `Manual`, `Timeout 2h`, `Ajustada`), `Creditado`, `Removido`, `Disponível`, `Ações`.
  - **Botões de Ação:**
    - Se `status === 'EM_ANDAMENTO'`: botão **`Encerrar Sessão`** $\rightarrow$ abre Modal solicitando `Minutos válidos a manter (0 a 120)` e `Motivo obrigatório`.
    - Se sessão finalizada e `disponível > 0`: botão **`Remover Horas`** $\rightarrow$ abre Modal informando `Minutos a remover (1 até [disponível])` e `Motivo obrigatório`.
- **Seção Inferior (Retrátil/Aba):** `"Histórico de Ajustes Administrativos"` listando ações de `admin_adjustments` (Data/Hora, Administrador, Ação, Usuário Alvo, Minutos/Bloqueios, Motivo).

---

## 4. Prévias Visuais de Alta Resolução (`especification/files/previa{n}.png`)

| Arquivo | Tela / Cenário Representado | Wireframe de Origem |
| :--- | :--- | :--- |
| [`previa1.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa1.png) | Tela de **Login** (`/login`) 100% PT-BR com logo GECOMP e link para Cadastro | [`wireframe1.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/wireframe1.png) |
| [`previa2.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa2.png) | Tela **Home** (`/`) com calendário colorido, bloqueios, banco de horas, Top 3 e botão `"Iniciar estudo"` acima de `"Cuiudos estudando"` | [`home.jpg`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/home.jpg) |
| [`previa3.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa3.png) | Tela de **Cadastro** (`/cadastro`) com aviso de 1 bloqueio inicial e dia útil seguinte | `business-rules.md` |
| [`previa4.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa4.png) | **Modal `"Iniciar estudo"`** aberto sobre a Home com seleção de conteúdo e aviso de 2h | `layout.md` + `planning.md` |
| [`previa5.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa5.png) | **Painel Administrativo** (`/admin/usuarios`, `/admin/conteudos`, `/admin/horas`) | `business-rules.md` + `layout.md` |
| [`previa6.png`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/previa6.png) | **Versão Mobile + Menu Mobile Drawer** (`Sprint 10`) | `archicterure.md` + `planning.md` |

---

## 5. Riscos, Conflitos e Observações de UX

1. **Inconsistência corrigida de `home.jpg` (`03:26`) vs Limite de 2 horas (`Sprint 7`):**
   - O rascunho original [`home.jpg`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/files/home.jpg) ilustrava `"Gabriel Vaz - ASDL - 03:26"`. Pela regra da Sprint 7 (desligamento automático após `02:00`), nenhuma sessão contínua ultrapassa `02:00`, portanto valores reais exibidos ficam entre `00:00` e `02:00` (conforme atualizado na `previa2.png`).
2. **Inconsistência corrigida de `wireframe1.png` (Inglês + `"PPTNC POKE DECK"`):**
   - Substituído integralmente por PT-BR e identidade `"Desafio Cuiudo"` em `previa1.png` e especificações textuais.
3. **Bloqueio de Autoplay Sonoro nos Navegadores (`Sprint 7`):**
   - Navegadores modernos (Chrome, Safari, Firefox) podem bloquear áudio disparado em segundo plano sem interação recente. **Mitigação:** Ao usuário clicar em `"Confirmar início"` no modal `"Iniciar estudo"`, o frontend inicializa/desbloqueia o `AudioContext` naquela interação do usuário e também exibe um botão opcional `"Testar som do alerta"` ou alerta visual destacado + alteração de título da aba caso o som seja silenciado pelo sistema operacional.
4. **Menu Mobile adiado até Sprint 10 vs Responsividade desde Sprint 3:**
   - Embora o entregável explícito `"Menu Mobile funcional"` conste na Sprint 10 de `planning.md`, construir os layouts desde a Sprint 3 com classes responsivas Tailwind (`grid-cols-1 md:grid-cols-12`) evita retrabalho estrutural no CSS, deixando a implementação dedicada do Drawer/Sheet mobile e refinamentos de viewport para o escopo correto.
