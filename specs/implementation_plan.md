# Plano de Especificação e Planejamento — Projeto Desafio Cuiudo

## Goal Description

Após a leitura de [`project.md`](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/project.md) e de todos os documentos em `especification/` e `planning/`, este plano consolida as decisões alinhadas com o usuário e orienta o trabalho do papel **Planejador** (zero código-fonte nesta fase; revisão humana obrigatória após cada arquivo criado).

---

## Decisões Consolidadas (Alinhamento Final)

1. **Domínio e Identidade:** Remover integralmente `PokeAPI` e referências a `"PPTNC Poke Deck"`. Padronizar tudo para **Desafio Cuiudo**.
2. **Bloqueios de Ofensiva:**
   - Usuário inicia com **1 carta de bloqueio** e ganha **+1 carta a cada 30 dias** (acumulável).
   - O **Admin** também pode distribuir bloqueios manualmente aos usuários.
3. **Consumo de Bloqueio e Granularidade de Tempo:**
   - O bloqueio é acionado automaticamente no fechamento diário quando o saldo atinge **valor negativo (`< 0`)**.
   - Ao gastar 1 bloqueio, o saldo é **zerado (`00:00`)**.
   - Contabilização em **horas e minutos** (segundos não são necessários).
4. **Calendário, Fim de Semana e Virada do Dia:**
   - **Verde:** exige **`>= 2 horas`** (`>= 120` min) estudadas naquele dia (inclusive fins de semana com estudo `>= 2 horas`).
   - **Amarelo:** dia útil com `< 2 horas` estudadas, coberto pelo saldo prévio do banco sem negativar.
   - **Vermelho:** dia útil que negativou no fechamento e consumiu 1 bloqueio (saldo zerado).
   - **Caveira:** dia útil que negativou sem bloqueio disponível (usuário `ELIMINADO`).
   - **Neutro:** fins de semana sem estudo (ou `< 2h`) e dia do cadastro/reativação antes do próximo dia útil.
   - **Sessões cruzando `00:00`:** os minutos são **divididos na virada do dia** (`America/Sao_Paulo`).
5. **Pós-Derrota, Master e Auto-Cadastro:**
   - Usuário eliminado (`ELIMINADO`) consegue fazer login em modo **somente leitura** (não aparece o botão **"Iniciar estudo"**).
   - O **Admin** pode **reativar** usuários eliminados e gerenciar usuários, conteúdos, remoção de horas e distribuição de bloqueios.
   - Usuário **Master (`admin`)** é **isento** do desafio diário.
   - Usuários recém-cadastrados recebem o primeiro desconto apenas no **dia útil seguinte**.
6. **Idioma, Telas, Segurança e Infraestrutura:**
   - **100% PT-BR** em toda a interface e API; detalhar todas as páginas.
   - Senhas armazenadas com **BCrypt**.
   - Arquivo de arquitetura nomeado **`especification/architecture-details.md`**.
   - **GCP & Cloud Run:** Projeto **`pptnc-stage`**, região **`southamerica-east1`**, `max-instances=1`, **Litestream + GCS** (sem GCS FUSE) com SQLite em modo **WAL** e checkpoint no `SIGTERM`.
   - **Vault de Integridade & Segredos:** Snapshots periódicos do SQLite em bucket GCS isolado com versionamento e Retention Policy, validados via `PRAGMA integrity_check` e checksum `SHA-256`, usando Service Account sem permissão de exclusão; chaves de assinatura dos cookies `HttpOnly` isoladas no **GCP Secret Manager**.

---

## Proposed Changes

Execução estritamente sequencial, solicitando revisão humana ao final de cada arquivo antes de iniciar o próximo:

### Etapa 1 — Regras de Negócio Detalhadas
#### [NEW] [business-rules-details.md](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/business-rules-details.md)
- Modelagem completa SQLite (em minutos inteiros e datas `YYYY-MM-DD` no fuso `America/Sao_Paulo`), máquina de estados, regras de fatiamento na meia-noite, timeout de 2h, fechamento diário idempotente (com catch-up), bloqueios, reativação/distribuição pelo Admin, remoção de horas e queries SQL exatas.

---

### Etapa 2 — Arquitetura Detalhada
#### [NEW] [architecture-details.md](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/architecture-details.md)
- Stack e versões mínimas (`Java` + `Spring Boot` + `Spring Security (BCrypt + JWT -> Cookies HttpOnly)` + `SQLite WAL` + `Springdoc OpenAPI`, `Next.js` + `React` + `Tailwind` + `Shadcn/UI`).
- Contratos REST completos em PT-BR (sem PokeAPI), páginas e estratégias SSR/CSR/SWR, logging em arquivo append, integração com Secret Manager e pipeline lógico do Vault.

---

### Etapa 3 — Layout, UX e Prévias Visuais
#### [NEW] [layout-details.md](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/layout-details.md)
#### [NEW] `especification/files/previa{n}.png`
- Design system 100% PT-BR baseado no logo GECOMP (`logo_quadrado.jpg`) e wireframes, especificação completa de todas as telas e menu mobile, mais prévias de alta resolução `previa{n}.png`.

---

### Etapa 4 — Infraestrutura e DevOps
#### [NEW] [infra-devops-details.md](file:///home/vinicius/Documentos/Programação/Desafio%20Cuiudo/Desafio_Verao/especification/infra-devops-details.md)
- Dockerfiles, `docker-compose.yml` local, `.env.example`/`.gitignore`, Cloud Run (`pptnc-stage`, `southamerica-east1`, `max-instances=1`, Litestream + GCS + WAL + SIGTERM), bucket GCS de Vault com Retention Policy, Service Accounts, Secret Manager, `cloudbuild.yaml` e versionamento semântico `0.1.0`.

---

### Etapa 5 — Planejamento Iterativo das Sprints (1 a 10)
#### [NEW] `planning/sprint{1..10}_tasks.md` e `planning/sprint{1..10}_logs.md`
- Alinhamento da visão de cada sprint com o usuário antes da criação de cada arquivo, detalhando tasks técnicas e protocolo de validação humana.

---

## Verification Plan

### Automated Tests
- Sem geração de código ou testes nesta fase (`project.md` regra 4).

### Manual Verification
- Revisão e aprovação explícita após cada documento gerado, garantindo rastreabilidade e ausência de lacunas para o agente Programador.
