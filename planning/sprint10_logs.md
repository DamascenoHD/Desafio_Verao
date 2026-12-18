# Sprint 10 — Logs de Execução (Produção, Segurança, Mobile Drawer e Deploy Always Free GCP)

> **Projeto:** Desafio Cuiudo
>
> **Versão Alvo:** **`1.0.0`**
>
> **Status da Sprint:** `PENDENTE` *(atualizar para `EM_ANDAMENTO`* $\rightarrow$ *`AGUARDANDO_VALIDACAO_HUMANA`* $\rightarrow$ *`CONCLUIDA`)*
>
> **Agente Executor:** Programador

## 1. Registro Cronológico de Ações

| Data/Hora (`America/Sao_Paulo`) | Task | Ação Realizada | Arquivos Criados / Alterados | Resultado |
| ----- | ----- | ----- | ----- | ----- |
| *A preencher pelo Programador* | — | — | — | — |

## 2. Evidências de Testes Automatizados e Pré-Validação Local

* **Comando `./mvnw test` (`./codebase/backend`):** *(registrar execução de `CookieAuthAndCsrfIntegrationTest`, `VaultSnapshotIntegrationTest` e regressão completa das Sprints 1–10)*

* **Comando `npm run lint && npm run build` (`./codebase/frontend`):** *(registrar saída sem erros)*

* **Validação Local Docker (`COOKIE_HTTPONLY` + Proxy `/api/bff` + Imagem Alpine + Mobile Drawer):** *(registrar resultados)*

## 3. Evidências de Provisionamento e Deploy Always Free GCP (`pptnc-stage` / `us-east1`)

* **Região Confirmada:** `us-east1` (Cloud Run Tier 1 + GCS Always Free + Artifact Registry + Cloud Scheduler)
* **Tamanho Total no Artifact Registry (`cuiudo-repo`):** `___ MB` *(meta: `< 500 MB`)*
* **URL Pública Frontend (`cuiudo-frontend`):** `https://...`
* **URL Pública Backend (`cuiudo-backend`):** `https://...`
* **Budget Alert (`US$ 1,00`) Configurado:** `[ ] Sim`
* **Teste Real `cuiudo-vault-snapshot`:** *(registrar nome do snapshot `.db` + integridade `ok` + `SHA-256`)*
* **Teste Real `cuiudo-daily-closing`:** *(registrar HTTP `200` e logs)*
* **Teste Real de Persistência pós-restart (Litestream):** *(registrar sucesso)*

## 4. Divergências, Dúvidas ou Decisões Alinhadas com o Humano

* **Alinhamento prévio confirmado para Always Free Tier:**
  * Migração de `southamerica-east1` para **`us-east1`** em `especification/infra-devops-details.md`, `gcp-bootstrap.sh` e `cloudbuild.yaml`.
  * Cloud Run em modo `--cpu-throttling`, `min-instances=0` e `512 MiB` RAM (mantendo `max-instances=1` no backend).
  * Imagem backend `eclipse-temurin:21-jre-alpine` + Artifact Registry Cleanup Policy (`keepCount: 1`).
  * Litestream calibrado (`sync-interval: 5s`, `snapshot-interval: 24h`, `retention: 72h`), Vault `1x/dia` (`03:30`, retenção `14d`) e polling SWR de `60s` pausado em abas ocultas.
* *(Registrar eventuais novas observações durante a execução. Se não houver, registrar "Nenhuma divergência adicional.")*

## 5. Validação Humana e Fechamento da Release Oficial

* **Validação Humana em Produção Aprovada em:** `____-__-__ __:__`

* **Commit Hash:** `________`

* **Tag Criada e Enviada:** **`v1.0.0`**