#!/usr/bin/env bash
# Provisionamento idempotente de recursos GCP do Desafio Cuiudo.
# Executar somente após confirmação humana de projeto, billing e orçamento.
set -euo pipefail

PROJECT_ID=${GCP_PROJECT_ID:-pptnc-stage}
REGION=${GCP_REGION:-us-east1}
REPOSITORY=cuiudo-repo
SQLITE_BUCKET=pptnc-stage-cuiudo-sqlite-repl
VAULT_BUCKET=pptnc-stage-cuiudo-vault

require_gcloud() {
  command -v gcloud >/dev/null 2>&1 || { echo "gcloud CLI não encontrado." >&2; exit 1; }
}

ensure_service_account() {
  local account=$1 display_name=$2 email="${1}@${PROJECT_ID}.iam.gserviceaccount.com"
  if gcloud iam service-accounts describe "$email" --project "$PROJECT_ID" >/dev/null 2>&1; then
    echo "Service Account já existe: $email"
  else
    gcloud iam service-accounts create "$account" --display-name "$display_name" --project "$PROJECT_ID"
  fi
}

ensure_secret() {
  local secret=$1
  if gcloud secrets describe "$secret" --project "$PROJECT_ID" >/dev/null 2>&1; then
    echo "Secret já existe: $secret"
  else
    gcloud secrets create "$secret" --replication-policy=automatic --project "$PROJECT_ID"
  fi
}

require_gcloud
printf 'Projeto: %s | Região: %s\n' "$PROJECT_ID" "$REGION"

# 1. APIs necessárias.
gcloud services enable \
  run.googleapis.com cloudbuild.googleapis.com artifactregistry.googleapis.com \
  storage.googleapis.com secretmanager.googleapis.com cloudscheduler.googleapis.com \
  iam.googleapis.com --project "$PROJECT_ID"

# 2. Artifact Registry.
if ! gcloud artifacts repositories describe "$REPOSITORY" --location "$REGION" --project "$PROJECT_ID" >/dev/null 2>&1; then
  gcloud artifacts repositories create "$REPOSITORY" \
    --repository-format=docker --location="$REGION" \
    --description="Imagens Docker do Desafio Cuiudo" --project "$PROJECT_ID"
fi
POLICY_FILE=$(mktemp)
LIFECYCLE_FILE=
cleanup_temp_files() {
  rm -f "$POLICY_FILE"
  if [[ -n "$LIFECYCLE_FILE" ]]; then
    rm -f "$LIFECYCLE_FILE"
  fi
}
trap cleanup_temp_files EXIT
cat > "$POLICY_FILE" <<'POLICY'
[
  {
    "name": "delete-old-artifacts",
    "action": {"type": "Delete"},
    "condition": {"tagState": "ANY"}
  },
  {
    "name": "keep-one-most-recent-per-package",
    "action": {"type": "Keep"},
    "mostRecentVersions": {"keepCount": 1}
  }
]
POLICY
gcloud artifacts repositories set-cleanup-policies "$REPOSITORY" \
  --location "$REGION" --project "$PROJECT_ID" --policy "$POLICY_FILE" --no-dry-run

# 3. Buckets: Litestream sem versionamento; Vault com versionamento/retention/lifecycle.
for bucket in "$SQLITE_BUCKET" "$VAULT_BUCKET"; do
  if ! gcloud storage buckets describe "gs://$bucket" --project "$PROJECT_ID" >/dev/null 2>&1; then
    gcloud storage buckets create "gs://$bucket" --location="$REGION" \
      --uniform-bucket-level-access --public-access-prevention \
      --default-storage-class=STANDARD --project "$PROJECT_ID"
  fi
  gcloud storage buckets update "gs://$bucket" \
    --uniform-bucket-level-access --public-access-prevention \
    --default-storage-class=STANDARD --project "$PROJECT_ID"
done
gcloud storage buckets update "gs://$SQLITE_BUCKET" --no-versioning --project "$PROJECT_ID"
gcloud storage buckets update "gs://$VAULT_BUCKET" --versioning --retention-period=14d --project "$PROJECT_ID"
LIFECYCLE_FILE=$(mktemp)
cat > "$LIFECYCLE_FILE" <<'LIFECYCLE'
{
  "rule": [
    {
      "action": {"type": "Delete"},
      "condition": {"daysSinceNoncurrentTime": 30, "isLive": false}
    }
  ]
}
LIFECYCLE
gcloud storage buckets update "gs://$VAULT_BUCKET" --lifecycle-file="$LIFECYCLE_FILE" --project "$PROJECT_ID"

# 4. Service Accounts dedicadas.
ensure_service_account sa-cuiudo-backend "Desafio Cuiudo Backend"
ensure_service_account sa-cuiudo-frontend "Desafio Cuiudo Frontend"
ensure_service_account sa-cuiudo-cloudbuild "Desafio Cuiudo Cloud Build"
ensure_service_account sa-cuiudo-scheduler "Desafio Cuiudo Cloud Scheduler"
BACKEND_SA="sa-cuiudo-backend@${PROJECT_ID}.iam.gserviceaccount.com"
FRONTEND_SA="sa-cuiudo-frontend@${PROJECT_ID}.iam.gserviceaccount.com"
CLOUDBUILD_SA="sa-cuiudo-cloudbuild@${PROJECT_ID}.iam.gserviceaccount.com"
SCHEDULER_SA="sa-cuiudo-scheduler@${PROJECT_ID}.iam.gserviceaccount.com"

# 5. IAM de menor privilégio.
gcloud storage buckets add-iam-policy-binding "gs://$SQLITE_BUCKET" \
  --member="serviceAccount:${BACKEND_SA}" --role=roles/storage.objectAdmin --project "$PROJECT_ID"
gcloud storage buckets add-iam-policy-binding "gs://$VAULT_BUCKET" \
  --member="serviceAccount:${BACKEND_SA}" --role=roles/storage.objectCreator --project "$PROJECT_ID"
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
  --member="serviceAccount:${BACKEND_SA}" --role=roles/logging.logWriter --quiet
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
  --member="serviceAccount:${FRONTEND_SA}" --role=roles/logging.logWriter --quiet
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
  --member="serviceAccount:${CLOUDBUILD_SA}" --role=roles/run.admin --quiet
gcloud projects add-iam-policy-binding "$PROJECT_ID" \
  --member="serviceAccount:${CLOUDBUILD_SA}" --role=roles/logging.logWriter --quiet
gcloud artifacts repositories add-iam-policy-binding "$REPOSITORY" --location "$REGION" \
  --member="serviceAccount:${CLOUDBUILD_SA}" --role=roles/artifactregistry.writer --project "$PROJECT_ID"
for runtime_sa in "$BACKEND_SA" "$FRONTEND_SA"; do
  gcloud iam service-accounts add-iam-policy-binding "$runtime_sa" \
    --member="serviceAccount:${CLOUDBUILD_SA}" --role=roles/iam.serviceAccountUser --project "$PROJECT_ID"
done

# 6. Secrets e acessos restritos ao backend.
for secret in cuiudo-jwt-secret cuiudo-admin-password cuiudo-scheduler-token; do
  ensure_secret "$secret"
  gcloud secrets add-iam-policy-binding "$secret" \
    --member="serviceAccount:${BACKEND_SA}" --role=roles/secretmanager.secretAccessor --project "$PROJECT_ID"
done

cat <<EOF2

Bootstrap estrutural concluído para ${PROJECT_ID} (${REGION}).
Nenhum valor secreto foi gerado, exibido ou gravado. Antes do deploy, adicione versões aos secrets por canal seguro:
  - cuiudo-jwt-secret (JWT_SECRET aleatório, Base64)
  - cuiudo-admin-password (senha inicial do administrador)
  - cuiudo-scheduler-token (token interno aleatório)

Ajustes pós-deploy: conceder roles/run.invoker à ${SCHEDULER_SA} somente se o serviço Cloud Run exigir IAM;
o endpoint atual usa o cabeçalho X-Internal-Job-Token e é público no Cloud Run.
Os jobs idempotentes abaixo exigem BACKEND_URL HTTPS e secret cuiudo-scheduler-token já populado.

  TOKEN="\$(gcloud secrets versions access latest --secret=cuiudo-scheduler-token --project=${PROJECT_ID})"
  upsert_scheduler_job() {
    local name="\$1" schedule="\$2" uri="\$3" retries="\$4"
    local common=(--location="${REGION}" --schedule="\${schedule}" --uri="\${uri}" --http-method=POST \\
      --time-zone="America/Sao_Paulo" --message-body='{}' --max-retry-attempts="\${retries}" \\
      --max-backoff=3600s --max-doublings=3)
    if gcloud scheduler jobs describe "\${name}" --location="${REGION}" --project="${PROJECT_ID}" >/dev/null 2>&1; then
      gcloud scheduler jobs update http "\${name}" "\${common[@]}" \\
        --update-headers="Content-Type=application/json,X-Internal-Job-Token=\${TOKEN}" --project="${PROJECT_ID}"
    else
      gcloud scheduler jobs create http "\${name}" "\${common[@]}" \\
        --headers="Content-Type=application/json,X-Internal-Job-Token=\${TOKEN}" --project="${PROJECT_ID}"
    fi
  }
  : "\${BACKEND_URL:?Defina BACKEND_URL com a URL HTTPS real do backend}"
  upsert_scheduler_job cuiudo-daily-closing '5 0 * * *' "\${BACKEND_URL}/api/v1/internal/jobs/daily-closing" 3
  upsert_scheduler_job cuiudo-vault-snapshot '30 3 * * *' "\${BACKEND_URL}/api/v1/internal/jobs/vault-snapshot" 2

Nenhum comando de deploy Cloud Run ou criação/execução de jobs foi disparado neste bootstrap.
EOF2
