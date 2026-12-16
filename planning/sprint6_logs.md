# Sprint 6 — Logs de Execução (Adicionar Conteúdo)

> **Projeto:** Desafio Cuiudo
> **Versão Alvo:** `0.1.6`
> **Status da Sprint:** `EM_ANDAMENTO` *(implementação realizada; validações de backend/build/Docker e aprovação humana ainda pendentes por limitações do ambiente)*
> **Agente Executor:** Programador

---

## 1. Registro Cronológico de Ações

| Data/Hora (`America/Sao_Paulo`) | Task | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| :--- | :--- | :--- | :--- | :--- |
| 2026-12-16 12:13 | Preparação | Extraído o repositório do pacote enviado, verificada a branch `main` sem alterações pendentes e lidos `project.md`, as especificações do projeto, as tasks da Sprint 6 e os logs da Sprint 5. Conferido o código-base dos repositórios, serviços, controllers, frontend e testes existentes. | `project.md`, `especification/*`, `planning/sprint5_logs.md`, `planning/sprint6_tasks.md`, `codebase/**` | Escopo confirmado; persistência administrativa de conteúdos ainda mockada; nenhuma divergência impeditiva identificada. |
| 2026-12-16 12:15 | T6.1 | Expandido `ContentRepository` com listagem ordenada de ativos/inativos, busca por ID sem filtro de status, verificação de nome ativo sem distinção de caixa, inserção com retorno do ID e soft delete. Métodos anteriores da Sprint 5 foram preservados. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/repository/ContentRepository.java` | Implementado conforme as consultas e sem alteração da migration/schema. |
| 2026-12-16 12:16 | T6.2 | Criado `AdminContentService` com transações de criação/remoção, `trim`, validação de tamanho 2–80, conflito de nome ativo, tratamento da violação de integridade concorrente, auditoria `CREATE_CONTENT`/`DELETE_CONTENT`, logs INFO e respostas especificadas. A validação de tamanho foi mantida no serviço após normalização para que espaços externos não alterem o limite do nome. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/service/AdminContentService.java`, `codebase/backend/src/main/java/br/com/cuiudo/desafio/dto/admin/CreateContentRequest.java` | Implementado. O `@NotBlank` preserva a mensagem exata para nome vazio; tamanho é validado após `trim`. |
| 2026-12-16 12:17 | T6.3 | Substituídos somente os três endpoints administrativos de conteúdos para delegar ao serviço real e usar o `AuthenticatedUser`. Os endpoints administrativos de sessões e auditoria permaneceram mockados. Atualizado o mock de dependência no teste de contrato MVC. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/controller/AdminController.java`, `codebase/backend/src/test/java/br/com/cuiudo/desafio/controller/BffControllersContractTest.java` | Implementado; proteção `ROLE_MASTER` preexistente preservada pela `SecurityConfig`. |
| 2026-12-16 12:18 | T6.4 | Alterada a finalização de sessão para localizar o conteúdo por `findById`, inclusive quando inativo. Revisados `StudySessionRepository.findAllActiveWithUserAndContent()` e `StudySliceRepository.findTop3ContentsByUser()`; ambos mantêm `INNER JOIN` sem filtro de conteúdo ativo. Confirmado que `startStudy` continua usando `findActiveById`. | `codebase/backend/src/main/java/br/com/cuiudo/desafio/service/StudyService.java` | Implementado/revisado; sessões em andamento e ranking histórico continuam referenciando o registro de conteúdo removido. |
| 2026-12-16 12:19 | T6.5 | Conectada a tela de conteúdos ao SWR/API real. Implementados formulário Zod/React Hook Form com `trim`, limites 2–80, estado “Adicionando...”, limpeza, toast e revalidação; mensagens 400/409 em PT-BR (incluindo detalhe de campo da API); tabela responsiva com situação/data e remoção via AlertDialog com o aviso especificado; estado vazio amigável. | `codebase/frontend/src/app/(authenticated)/admin/conteudos/page.tsx` | Implementado. |
| 2026-12-16 12:20 | T6.6 | Adicionada revalidação do catálogo toda vez que o modal de início é aberto, com estado de carregamento durante a atualização. Preservados o aviso exato para lista vazia e o botão de confirmação desabilitado sem conteúdos ativos. | `codebase/frontend/src/components/home/StartStudyModal.tsx` | Implementado. |
| 2026-12-16 12:20 | T6.7 | Criado `AdminContentIntegrationTest` com banco SQLite temporário e sete cenários: autorização STUDENT, criação/auditoria, duplicidade case-insensitive, soft delete/auditoria/404, recriação, bloqueio de início com conteúdo removido e finalização de sessão após remoção com crédito e Top 3 preservados. | `codebase/backend/src/test/java/br/com/cuiudo/desafio/controller/AdminContentIntegrationTest.java` | Suíte criada. Execução não concluída: o Maven Wrapper não conseguiu baixar o Maven por falha de DNS; ver evidências abaixo. |
| 2026-12-16 12:22 | T6.8 | Executados lint, verificação TypeScript, build Next.js e tentativa de subir Docker Compose. Corrigidos apenas links dos binários dentro de `node_modules` (diretório ignorado pelo Git) para executar o lint via script npm. | `codebase/frontend/node_modules/.bin/*` *(ambiente ignorado pelo Git; não faz parte das alterações entregues)* | `npm run lint`, `tsc --noEmit` e `git diff --check` passaram. Build Next.js bloqueado por DNS de `fonts.googleapis.com`. Docker indisponível (`docker: command not found`). |

---

## 2. Evidências de Testes Automatizados e Build

* **Backend — `./mvnw test` (`codebase/backend`):** tentativa realizada. O wrapper tentou baixar Apache Maven 3.9.16, mas `curl` retornou `Could not resolve host: dlcdn.apache.org` (código 6). A suíte, incluindo `AdminContentIntegrationTest`, **não foi executada**; aprovação de testes backend permanece pendente.
* **Frontend — `npm run lint` (`codebase/frontend`):** **PASSOU**, sem avisos. Foi necessário restaurar o link simbólico de `node_modules/.bin/eslint`, que havia sido extraído como arquivo comum no pacote; nenhuma dependência ou arquivo versionado foi alterado por esse ajuste.
* **Frontend — `node node_modules/typescript/bin/tsc --noEmit`:** **PASSOU**, sem erros de TypeScript.
* **Frontend — `npm run build` (`codebase/frontend`):** tentativa realizada. O Next.js iniciou a compilação, mas não conseguiu buscar as fontes `Inter` e `JetBrains Mono` declaradas em `src/app/layout.tsx`; falha de resolução DNS `EAI_AGAIN fonts.googleapis.com`. Build de produção permanece pendente em ambiente com acesso ao host.
* **Docker — `docker compose up --build -d` (raiz):** tentativa realizada; o ambiente não possui o executável Docker (`docker: command not found`). Subida/saúde dos containers não foi verificada.
* **`git diff --check`:** **PASSOU**, sem erros de whitespace.

---

## 3. Divergências, Dúvidas ou Decisões Alinhadas com o Humano

* Nenhuma divergência entre as especificações e o código-base foi identificada. Para respeitar a regra de validar o tamanho do nome já normalizado, a anotação `@Size` no DTO foi retirada; a validação 2–80 ocorre no serviço após `trim`, enquanto `@NotBlank` mantém a mensagem específica de campo vazio. Nenhuma funcionalidade fora do escopo da Sprint 6 foi implementada.

---

## 4. Validação Humana e Fechamento

* **Validação Humana Aprovada em:** `PENDENTE`
* **Commit Hash:** `PENDENTE — não realizado`
* **Tag Criada e Enviada:** `PENDENTE — não realizada`
* **Versão:** permanece na versão anterior; atualização para `0.1.6` deve ocorrer somente após aprovação humana, conforme a seção 4 de `sprint6_tasks.md`.
