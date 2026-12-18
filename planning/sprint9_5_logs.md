# Sprint 9.5 — Logs de Execução (Rankings e Tabelas da Home)

> **Projeto:** Desafio Cuiudo
>
> **Versão Alvo:** `0.1.10`
>
> **Status da Sprint:** `EM_ANDAMENTO` *(implementação de código concluída nas Tasks T9.5.1–T9.5.6; T9.5.7–T9.5.8 aguardam validação automatizada bloqueada pelo ambiente)*
>
> **Agente Executor:** Programador

## 1. Registro Cronológico de Ações

| Data/Hora (`America/Sao_Paulo`) | Task | Ação Realizada | Arquivos Criados / Alterados | Resultado | 
| ----- | ----- | ----- | ----- | ----- | 
| 2026-12-18 12:12 | Preparação | Extraídos os fontes, especificações, histórico e arquivos de planejamento do ZIP para uma cópia de trabalho. Inspecionados `project.md`, `especification/business-rules-details.md` (1, 2.3, 3.4, 4 e 6.2), `architecture-details.md` (5 e 7.2), `layout-details.md` (1.1, 1.2 e 3.3), `sprint9_logs.md` e `sprint9_5_tasks.md`. | Nenhum arquivo de produto | Escopo restrito às três tabelas da Home e à extensão do `GET /api/v1/dashboard`. Identificadas três alterações pré-existentes em `infra/`; preservadas sem edição. |
| 2026-12-18 12:13 | T9.5.1 | Criados os três DTOs `record` com descrições `@Schema` em PT-BR e adicionados os novos arrays ao `DashboardResponse`, mantendo os campos existentes. | `DailyGoalAchieverResponse.java`, `HourBankRankingResponse.java`, `EliminatedStudentResponse.java`, `DashboardResponse.java` | Contrato Java estendido; Swagger usa a introspecção dos `record` existentes. |
| 2026-12-18 12:14 | T9.5.2 | Criadas projeções mínimas de alunos e consultas JDBC para ranking de alunos ativos, lista de eliminados e soma líquida de fatias do dia; adicionada consulta de sessões abertas de alunos ativos elegíveis. | `ChallengeStudentRanking.java`, `EliminatedChallengeStudent.java`, `UserRepository.java`, `StudySliceRepository.java`, `StudySessionRepository.java` | Filtros `STUDENT`, `is_challenge_exempt = 0`, status requerido e `deleted_at IS NULL` aplicados às consultas correspondentes. |
| 2026-12-18 12:15 | T9.5.3 | Integradas as listas no `DashboardService.getDashboard(...)` após o catch-up já existente. A meta diária combina minutos líquidos já fatiados com fatias pendentes calculadas por `StudySliceCalculator` usando `America/Sao_Paulo`, teto de sessão e data de referência; listas recebem filtros, ordenação, flags e formatação requeridos. | `DashboardService.java` | Implementado sem modificar regras de fechamento diário, timeout ou remoção de horas. |
| 2026-12-18 12:16 | T9.5.4 | Adicionadas interfaces TypeScript para as três respostas e os campos correspondentes em `DashboardData`. | `codebase/frontend/src/types/api.ts` | Contratos alinhados aos nomes dos campos JSON dos DTOs. |
| 2026-12-18 12:17 | T9.5.5 | Criados três cards independentes em PT-BR, com tabelas para telas a partir de 640 px, linhas compactas em telas menores, estados vazios, badges, destaque do usuário logado, indicação de sessão em andamento, pódio, bloqueios, caveira e data formatada. | `codebase/frontend/src/components/home/CommunityTablesSection.tsx` | Implementação visual estática concluída; inspeção em navegador aguarda ambiente Docker. |
| 2026-12-18 12:18 | T9.5.6 | Integrado o componente logo abaixo do card principal da Home e expandido o skeleton para representar também os três novos cards. Preservados `refreshInterval: 15000` e os `mutate()` já acionados após iniciar/finalizar sessões. | `codebase/frontend/src/app/(authenticated)/page.tsx` | Integração concluída; todas as funções de atualização existentes foram mantidas. |
| 2026-12-18 12:19 | T9.5.7 | Criada suíte `HomeCommunityTablesIntegrationTest` com sete cenários: exclusão do MASTER, soma de sessões finalizadas/ativas, virada da meia-noite, ranking e filtros, reativação, visibilidade de aluno eliminado e remoção administrativa de horas. | `codebase/backend/src/test/java/br/com/cuiudo/desafio/dashboard/HomeCommunityTablesIntegrationTest.java` | Os sete cenários foram escritos, mas **não executados**: `./mvnw test` foi interrompido antes da inicialização por falha de DNS ao obter Maven 3.9.16 (`Could not resolve host: dlcdn.apache.org`). |
| 2026-12-18 12:21 | T9.5.8 | Executados `npm run lint`, `node node_modules/typescript/bin/tsc --noEmit --incremental false` e `git diff --check`. Tentados `npm run build` e `docker compose up --build -d`. | Nenhum arquivo funcional adicional | ESLint, TypeScript e `git diff --check` passaram. O build Next.js foi bloqueado por DNS ao buscar Inter e JetBrains Mono (`fonts.googleapis.com`, `EAI_AGAIN`). Docker Compose não pôde ser iniciado porque `docker` não está instalado. |
| 2026-12-18 12:23 | Fechamento desta execução | Conferidos os diffs, removido o artefato temporário `tsconfig.tsbuildinfo` e mantida a versão `0.1.6`. Nenhuma alteração de escopo da Sprint 10, commit, tag ou push foi realizada. | `planning/sprint9_5_logs.md` | Implementação pronta para continuar validação, mas a sprint permanece `EM_ANDAMENTO` até passar a suíte Maven, build e Compose; aprovação humana ainda pendente. | 

## 2. Evidências de Testes Automatizados e Build

* **`./mvnw test` (`codebase/backend`):** não executou os testes. O Maven Wrapper tentou baixar Maven 3.9.16, mas falhou com `curl: (6) Could not resolve host: dlcdn.apache.org`. Portanto, os 7 cenários novos e a regressão completa das Sprints 1–9.5 continuam sem evidência de aprovação.

* **`npm run lint` (`codebase/frontend`):** concluído com código de saída `0`, sem erros ou warnings.

* **`node node_modules/typescript/bin/tsc --noEmit --incremental false` (`codebase/frontend`):** concluído com código de saída `0`, sem erros de tipagem.

* **`git diff --check` (raiz):** concluído com código de saída `0`, sem erros de whitespace.

* **`npm run build` (`codebase/frontend`):** o Next.js iniciou o build, mas não conseguiu buscar `Inter` e `JetBrains Mono` de `fonts.googleapis.com` (`getaddrinfo EAI_AGAIN`). Build de produção pendente de repetição em ambiente com acesso às fontes ou cache local.

* **`docker compose up --build -d` (raiz):** não executado porque `docker` não está instalado neste ambiente. Healthchecks, logs e verificação visual permanecem pendentes.

## 3. Divergências, Dúvidas ou Decisões Alinhadas com o Humano

* **Alinhamento prévio confirmado antes da sprint:**
  1. Usuário `MASTER` excluído das 3 tabelas.
  2. `"Cuiudos que já bateram a meta de hoje"` soma sessões finalizadas + sessão `EM_ANDAMENTO` de hoje (`>= 120` min), ordenado do maior tempo para o menor.
  3. `"Banco de horas por cuiudo"` lista apenas alunos `ATIVO` ordenados do maior para o menor saldo, exibindo também a coluna `Bloqueios`.
  4. `"Cuiudos fracotes"` lista alunos `ELIMINADO` (com ícone de caveira, data da eliminação e saldo final), saindo da lista ao serem reativados pelo `MASTER`.
  5. Os 3 cards ficam visíveis para todos os usuários logados abaixo do card principal da Home.
  6. Versão `0.1.10` para a Sprint 9.5 e `1.0.0` para a Sprint 10.
* A suíte de integração usa SQLite temporário e relógio fixo às `00:45` em `America/Sao_Paulo` para exercitar o caso de sessão que atravessa a meia-noite sem depender do horário real da execução.
* A execução automatizada ficou parcialmente bloqueada por indisponibilidade de DNS e ausência do Docker, conforme a Seção 2. Não foi inferida aprovação dos testes/build/containers.
* Nenhuma divergência funcional nova exigiu alterar o escopo; nenhuma regra de negócio das Sprints 7–9 foi modificada.

## 4. Validação Humana e Fechamento

* **Validação Humana Aprovada em:** `PENDENTE`.

* **Commit Hash:** `NÃO REALIZADO — aguarda testes, validação humana e aprovação`.

* **Tag Criada e Enviada:** `NÃO REALIZADO — aguarda aprovação humana`.

* **Versão:** permanece `0.1.6`. Atualizar para `0.1.10` apenas depois de concluir as validações e receber a aprovação humana, conforme a Seção 5 deste planejamento.

### Próximo passo obrigatório

1. Em ambiente com Maven disponível/rede funcional, executar `./mvnw test` em `codebase/backend` e confirmar todos os testes, inclusive os sete cenários desta sprint.
2. Em ambiente com acesso às fontes Google Fonts (ou cache já disponível), executar `npm run lint && npm run build` em `codebase/frontend`.
3. Instalar/iniciar Docker e executar `docker compose up --build -d` na raiz; confirmar que os serviços ficam saudáveis e inspecionar os logs.
4. Após os passos automatizados, executar integralmente o **Protocolo de Validação Humana** da Seção 4 deste arquivo de tasks: ordem e responsividade dos três cards; PT-BR; visibilidade para MASTER, ATIVO e ELIMINADO com exclusão do MASTER das linhas; ordenação do banco de horas e bloqueios; meta diária incluindo sessão ativa; lista de eliminados e saída/retorno após reativação.
5. Registrar os resultados e a aprovação humana neste log. **Somente então** atualizar `0.1.6` para `0.1.10` nos três arquivos previstos e executar o commit/tag/push descrito na Seção 5 das tasks.