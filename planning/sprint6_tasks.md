# Sprint 6 — Adicionar Conteúdo / Gestão do Catálogo (Tasks de Implementação)

> **Projeto:** Desafio Cuiudo  
> **Versão Alvo ao Concluir a Sprint:** `0.1.6` (anterior `0.1.5` $\rightarrow$ tag `v0.1.6`)  
> **Documentos de Referência Obrigatórios:**  
> - `project.md` (regras 5, 6, 8, 9 e 10)  
> - `especification/business-rules-details.md` (Seções 3.1, 5.2 e 6.2 — regras de catálogo, soft delete, preservação de histórico e DDL de `contents` e `admin_adjustments`)  
> - `especification/architecture-details.md` (Seções 5 e 7.4 — endpoints administrativos de conteúdos)  
> - `especification/layout-details.md` (Seções 3.4 e 3.5 — Modal `"Iniciar estudo"` e Tela 5 Gestão de Conteúdos)  
> - `planning/sprint5_logs.md` (estado atual do `ContentRepository`, `StudyService` e `DashboardService`)

---

## 1. Objetivo e Limites de Escopo da Sprint

* **Objetivo:** Substituir os endpoints mockados de gestão de conteúdos (`/api/v1/admin/contents/*`) por **persistência real em SQLite**, tornando a tela **`/admin/conteudos`** 100% funcional para o usuário `MASTER` adicionar e remover conteúdos do catálogo, com reflexo imediato no modal `"Iniciar estudo"` da Home e garantia de integridade sobre históricos e sessões em andamento.
* **Entregável:**
  * Adição e remoção (soft delete) de conteúdos de estudo 100% funcionais e restritas ao perfil `MASTER`.
  * Preservação íntegra do ranking Top 3 e de sessões `EM_ANDAMENTO` quando um conteúdo é removido.
* **Estritamente FORA de escopo nesta sprint (Regra 6 do `project.md`):**
  * **NÃO** implementar desligamento automático após 2 horas nem aviso visual/sonoro — pertencem à **Sprint 7**.
  * **NÃO** implementar fechamento diário automático (`23:59:59`), desconto de `-2h` nem concessão/consumo automático de bloqueios — pertencem à **Sprint 8**.
  * **NÃO** implementar remoção de horas/encerramento forçado de sessões pelo admin (`/api/v1/admin/sessions/*`) nem listagem real da auditoria (`/api/v1/admin/audit-logs`) — pertencem à **Sprint 9** (os registros já serão gravados em `admin_adjustments`, mas a tela de leitura real da auditoria e remoção de horas ficam para a Sprint 9).
  * **NÃO** implementar Cookies `HttpOnly`, GCS Vault nem Menu Mobile Drawer — pertencem à **Sprint 10**.

---

## 2. Lista Detalhada de Tasks (Para o Agente Programador)

### Bloco A — Repositório JDBC e Serviço Real de Gestão de Conteúdos

- [ ] **T6.1 — Expandir `repository/ContentRepository.java` para suportar CRUD completo e soft delete:**
  - Adicionar os métodos JDBC abaixo mantendo `findAllActive()`, `findActiveById(Long id)`, `countAll()` e `insert(...)` da Sprint 5:
    - `findAllOrdered()`:  
      `SELECT id, name, is_active, created_at FROM contents ORDER BY is_active DESC, name COLLATE NOCASE ASC`  
      *(ativos primeiro em ordem alfabética, removidos depois).*
    - `findById(Long id)`: busca conteúdo **independentemente de `is_active`** (necessário para encerrar sessões já `EM_ANDAMENTO` cujo conteúdo acabou de ser removido).
    - `existsActiveByNameIgnoreCase(String normalizedName)`:  
      `SELECT COUNT(*) FROM contents WHERE is_active = 1 AND name = ? COLLATE NOCASE`.
    - `insertReturningId(String name, Long createdByUserId, String createdAtIso)`: insere novo registro com `is_active = 1` e retorna o `id` gerado.
    - `softDelete(Long id, String deletedAtIso)`:  
      `UPDATE contents SET is_active = 0, deleted_at = ? WHERE id = ? AND is_active = 1` (retornando o número de linhas afetadas).

- [ ] **T6.2 — Implementar `service/AdminContentService.java`:**
  - **`listAllContents()`:** retorna `List<ContentResponse>` a partir de `contentRepository.findAllOrdered()`.
  - **`createContent(CreateContentRequest request, Long adminUserId)` (`@Transactional`):**
    1. Normalizar o nome com `request.nome().trim()`. Validar que permanece entre `2` e `80` caracteres (se vazio após `trim`, lançar `DomainBadRequestException("O nome do conteúdo é obrigatório.")`).
    2. Verificar duplicidade ativa via `contentRepository.existsActiveByNameIgnoreCase(normalizedName)` (também tratar `DataIntegrityViolationException` do índice `ux_contents_name_active`). Se existir, lançar `DomainConflictException("Já existe um conteúdo ativo com este nome.")` (HTTP `409`).
    3. Inserir via `contentRepository.insertReturningId(normalizedName, adminUserId, nowUtc)`.
    4. Registrar auditoria em `admin_adjustments` via `AuditRepository.insertAdminAdjustment(...)`:
       - `admin_user_id = adminUserId`
       - `target_user_id = adminUserId` *(respeitando a constraint `NOT NULL REFERENCES users(id)` da tabela `admin_adjustments` em ações de catálogo)*
       - `action_type = 'CREATE_CONTENT'`
       - `content_id = newContentId`
       - `reason = "Conteúdo adicionado ao catálogo: " + normalizedName`
    5. Logar `INFO` (`adminUserId`, `contentId`, `name`) e retornar `ContentResponse` (HTTP `201 Created`).
  - **`deleteContent(Long contentId, Long adminUserId)` (`@Transactional`):**
    1. Buscar conteúdo ativo via `contentRepository.findActiveById(contentId)`; se ausente (não existe ou já está com `is_active = 0`), lançar `DomainNotFoundException("Conteúdo não encontrado ou já removido.")` (HTTP `404`).
    2. Executar `contentRepository.softDelete(contentId, nowUtc)`.
    3. Registrar auditoria em `admin_adjustments`:
       - `admin_user_id = adminUserId`, `target_user_id = adminUserId`, `action_type = 'DELETE_CONTENT'`, `content_id = contentId`, `reason = "Conteúdo removido do catálogo: " + content.name()`.
    4. Logar `INFO` (`adminUserId`, `contentId`) e retornar `MessageResponse("Conteúdo removido com sucesso. O histórico de horas já estudadas foi preservado.")`.

- [ ] **T6.3 — Conectar endpoints de conteúdos em `AdminController.java`:**
  - Substituir as implementações mockadas dos 3 endpoints abaixo delegando para `AdminContentService` (mantendo o `AuthenticatedUser` injetado via Spring Security e proteção estrita `ROLE_MASTER`):
    - `GET /api/v1/admin/contents` $\rightarrow$ `200 OK` (`List<ContentResponse>`).
    - `POST /api/v1/admin/contents` $\rightarrow$ `201 Created` (`ContentResponse`).
    - `DELETE /api/v1/admin/contents/{contentId}` $\rightarrow$ `200 OK` (`MessageResponse`).
  - *(Nota: manter os endpoints de `/api/v1/admin/sessions/*` e `/api/v1/admin/audit-logs` intactos até a Sprint 9).*

- [ ] **T6.4 — Garantir resiliência de sessões em andamento e histórico quando um conteúdo é removido:**
  - Revisar `StudyService.stopStudy(Long userId)`: certificar-se de que a busca pelo nome do conteúdo da sessão utiliza `contentRepository.findById(session.contentId())` (e **não** `findActiveById`), garantindo que uma sessão iniciada antes da remoção do conteúdo seja finalizada normalmente e credite as horas sem erro `404`.
  - Revisar `StudySliceRepository.findTop3ContentsByUser(Long userId)` e `StudySessionRepository.findAllActiveWithUserAndContent()`: confirmar que o `INNER JOIN contents c` **não** filtra `c.is_active = 1`, preservando tanto a exibição da sessão em andamento quanto o ranking Top 3 histórico.
  - Revisar `StudyService.startStudy(Long userId, StartStudyRequest)`: confirmar que utiliza `contentRepository.findActiveById(...)`, bloqueando novos estudos com conteúdos removidos (`404`).

---

### Bloco B — Integração Real da Tela `/admin/conteudos` e Sincronização com a Home

- [ ] **T6.5 — Conectar a tela `src/app/(authenticated)/admin/conteudos/page.tsx` aos endpoints reais:**
  - Buscar a listagem real via `useSWR('/admin/contents', () => apiClient.admin.listContents())`.
  - **Formulário de Adição Rápida:**
    - Validar no cliente com Zod/React Hook Form (`trim`, `min(2)`, `max(80)` em PT-BR).
    - Ao clicar em **`Adicionar conteúdo`**: desabilitar o botão (`"Adicionando..."`), chamar `POST /api/v1/admin/contents`, limpar o input, exibir toast `"Conteúdo adicionado com sucesso!"` e revalidar imediatamente via `mutate()`.
    - Tratar erro `409` (`"Já existe um conteúdo ativo com este nome."`) e `400` exibindo feedback claro em PT-BR (mensagem inline abaixo do input ou toast de erro).
  - **Tabela de Conteúdos e Remoção (`AlertDialog`):**
    - Exibir `Nome`, `Situação` (`Badge` verde `"Ativo"` ou cinza `"Removido"`), `Criado em` (`DD/MM/AAAA` via `formatDatePTBR`) e coluna `Ações`.
    - Para itens com `ativo === true`, exibir botão **`Remover`** abrindo `AlertDialog` com aviso explícito: `"Este conteúdo deixará de aparecer para novos estudos, mas todas as horas já registradas pelos alunos no histórico e no ranking serão preservadas."`.
    - Ao confirmar: chamar `DELETE /api/v1/admin/contents/{id}`, exibir toast com `response.mensagem` e executar `mutate()`.
    - Para itens com `ativo === false`, não exibir botão de remoção (exibir traço `—` ou texto discreto `"Removido"`).
    - Exibir estado vazio amigável caso todos os conteúdos sejam removidos.

- [ ] **T6.6 — Garantir lista sempre atualizada e estado vazio no `StartStudyModal.tsx`:**
  - Garantir que `StartStudyModal` revalide `GET /api/v1/contents` toda vez que o modal for aberto (evitando exibir conteúdo recém-removido em cache ou ocultar conteúdo recém-criado).
  - Se a lista de conteúdos ativos retornar vazia (`[]`), exibir o aviso definido em `layout-details.md` Seção 3.4: `"Nenhum conteúdo cadastrado ainda. Solicite ao administrador."` e manter o botão **`Confirmar início`** desabilitado.

---

### Bloco C — Testes Automatizados e Build Integrado

- [ ] **T6.7 — Criar suíte de testes de integração (`AdminContentIntegrationTest` com `@SpringBootTest` + `MockMvc`):**
  - Cobrir obrigatoriamente os 7 cenários abaixo em banco SQLite temporário:
    1. **Controle de Acesso (`403`):** Token `STUDENT` chamando `GET`, `POST` e `DELETE /api/v1/admin/contents` recebe `403 Forbidden`.
    2. **Criação + Auditoria (`201`):** `MASTER` cria `"Estruturas de Dados"`; validar que aparece em `GET /api/v1/admin/contents` (`ativo: true`), em `GET /api/v1/contents` e gera registro `CREATE_CONTENT` em `admin_adjustments`.
    3. **Unicidade Case-Insensitive (`409`):** `MASTER` tenta criar `"  estruturas de dados  "` enquanto ativo $\rightarrow$ recebe `409 Conflict` com mensagem em PT-BR.
    4. **Soft Delete + Auditoria (`200`):** `MASTER` remove o conteúdo $\rightarrow$ desaparece de `GET /api/v1/contents`, aparece com `ativo: false` em `GET /api/v1/admin/contents` e gera registro `DELETE_CONTENT` em `admin_adjustments`. Segunda remoção do mesmo ID retorna `404`.
    5. **Recriação de Nome Removido (`201`):** `MASTER` cria novamente `"Estruturas de Dados"` após a remoção lógica $\rightarrow$ operação permitida (`201 Created`), validando o índice parcial `ux_contents_name_active`.
    6. **Bloqueio de Novo Estudo com Conteúdo Removido (`404`):** Aluno tenta `POST /api/v1/studies/start` com `contentId` já removido $\rightarrow$ recebe `404 Not Found`.
    7. **Sessão em Andamento + Preservação de Histórico:** Aluno inicia sessão com conteúdo `X` $\rightarrow$ `MASTER` remove conteúdo `X` enquanto sessão está `EM_ANDAMENTO` $\rightarrow$ aluno finaliza sessão (`POST /api/v1/studies/stop` após tempo simulado) recebendo `200 OK`, crédito somado ao banco de horas e conteúdo `X` preservado em `topConteudos` no `GET /api/v1/dashboard`.
  - Executar `./mvnw test` em `./codebase/backend` e confirmar 100% de aprovação (incluindo regressão das sprints anteriores).

- [ ] **T6.8 — Validar lint, build do Frontend e execução integrada via `docker compose up --build -d`:**
  - Executar `npm run lint` e `npm run build` em `./codebase/frontend` sem erros.
  - Subir ambos os containers com `docker compose up --build -d` e verificar saúde nos logs.

---

## 3. Protocolo de Validação Humana (Obrigatório Antes da Sprint 7)

Ao concluir todas as tasks acima, o agente Programador deve instruir o humano a executar **todos** os passos de verificação abaixo:

1. **Subir o Ambiente Atualizado:**
   - Executar `docker compose up --build -d` na raiz do repositório.
2. **Validar Restrição de Acesso (Aluno vs. Master):**
   - Logar como aluno (`STUDENT`) e tentar acessar `http://localhost:3000/admin/conteudos` pela barra de endereço.
   - Confirmar redirecionamento imediato para `/` com aviso de acesso restrito.
3. **Validar Adição de Conteúdo pelo Master:**
   - Fazer login como `admin` (`MASTER`) e acessar **`Conteúdos`** (`/admin/conteudos`).
   - Adicionar um novo conteúdo (ex.: `"Compiladores"`).
   - Confirmar toast de sucesso e aparição imediata na tabela como `Ativo` com a data de hoje.
   - Tentar adicionar `"compiladores"` (em minúsculas) novamente e confirmar bloqueio com mensagem clara de duplicidade em PT-BR.
4. **Validar Reflexo Imediato na Home (`Iniciar estudo`):**
   - Acessar `/` (ou abrir janela anônima logado como aluno), clicar em **`Iniciar estudo`** e confirmar que `"Compiladores"` aparece na lista de seleção.
   - Iniciar uma sessão com `"Compiladores"`, aguardar `>= 1 minuto` e finalizar o estudo para registrar `0h 01min` no ranking Top 3 (ou manter a sessão aberta para testar o passo seguinte).
5. **Validar Remoção (Soft Delete) e Preservação de Histórico:**
   - Voltar em `/admin/conteudos` como `admin` e clicar em **`Remover`** em `"Compiladores"`.
   - Conferir o texto do modal de confirmação, confirmar a remoção e verificar que a situação na tabela muda para **`Removido`** (sem botão `Remover`).
   - Recarregar a Home (`/`):
     - Clicar em **`Iniciar estudo`** e confirmar que `"Compiladores"` **não aparece mais** nas opções disponíveis.
     - Confirmar que no bloco **`Conteúdos mais estudados:`** as horas previamente estudadas de `"Compiladores"` **permanecem intactas**.
   - *(Opcional recomendado)* Testar recriar `"Compiladores"` em `/admin/conteudos` e confirmar que o sistema permite recadastrar um conteúdo anteriormente removido.

---

## 4. Fechamento da Sprint (Somente Após Aprovação Humana)

1. Atualizar versão para **`0.1.6`** em `codebase/backend/pom.xml`, `codebase/frontend/package.json` e `cloudbuild.yaml` (`_APP_VERSION`).
2. Finalizar o registro completo em `planning/sprint6_logs.md`.
3. Executar commit, tag anotada e push conforme `planning.md`:
   ```bash
   git add .
   git commit -m "feat(sprint-6): gestao real de conteudos pelo admin com soft delete e preservacao de historico (v0.1.6)"
   git tag -a v0.1.6 -m "Sprint 6 concluída e validada - Adicionar Conteúdo"
   git push origin main --follow-tags
   ```