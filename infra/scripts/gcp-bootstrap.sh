#!/usr/bin/env bash
# Idempotent provisioning of the Desafio Cuiudo GCP resources. This script is NOT run by Sprint 1.
set -euo pipefail

PROJECT_ID=${GCP_PROJECT_ID:-pptnc-stage}
REGION=${GCP_REGION:-southamerica-east1}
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
    gcloud iam service-accounts create "$account" \
      --display-name "$display_name" \
      --project "$PROJECT_ID"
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
  run.googleapis.com \
  cloudbuild.googleapis.com \
  artifactregistry.googleapis.com \
  storage.googleapis.com \
  secretmanager.googleapis.com \
  cloudscheduler.googleapis.com \
  iam.googleapis.com \
  --project "$PROJECT_ID"

# 2. Artifact Registry.
if gcloud artifacts repositories describe "$REPOSITORY" --location "$REGION" --project "$PROJECT_ID" >/dev/null 2>&1; then
  echo "Artifact Registry já existe: $REPOSITORY"
else
  gcloud artifacts repositories create "$REPOSITORY" \
    --repository-format=docker \
    --location="$REGION" \
    --description="Imagens Docker do Desafio Cuiudo" \
    --project "$PROJECT_ID"
fi

# 3. Buckets. Ambos têm versionamento, acesso uniforme e prevenção de acesso público.
for bucket in "$SQLITE_BUCKET" "$VAULT_BUCKET"; do
  if gcloud storage buckets describe "gs://$bucket" --project "$PROJECT_ID" >/dev/null 2>&1; then
    echo "Bucket já existe: gs://$bucket"
  else
    gcloud storage buckets create "gs://$bucket" \
      --location="$REGION" \
      --uniform-bucket-level-access \
      --public-access-prevention \
      --project "$PROJECT_ID"
  fi
  gcloud storage buckets update "gs://$bucket" --versioning --project "$PROJECT_ID"
done

# A retenção de 30 dias é aplicada somente ao Vault. O bucket Litestream não recebe
# retenção rígida: o Litestream precisa eliminar segmentos WAL expirados conforme retention=168h.
gcloud storage buckets update "gs://$VAULT_BUCKET" --retention-period=30d --project "$PROJECT_ID"

# 4. Service Accounts dedicadas.
ensure_service_account sa-cuiudo-backend "Desafio Cuiudo Backend"
ensure_service_account sa-cuiudo-frontend "Desafio Cuiudo Frontend"
ensure_service_account sa-cuiudo-cloudbuild "Desafio Cuiudo Cloud Build"
ensure_service_account sa-cuiudo-scheduler "Desafio Cuiudo Cloud Scheduler"
BACKEND_SA="sa-cuiudo-backend@${PROJECT_ID}.iam.gserviceaccount.com"
FRONTEND_SA="sa-cuiudo-frontend@${PROJECT_ID}.iam.gserviceaccount.com"
CLOUDBUILD_SA="sa-cuiudo-cloudbuild@${PROJECT_ID}.iam.gserviceaccount.com"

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

gcloud artifacts repositories add-iam-policy-binding "$REPOSITORY" \
  --location="$REGION" --member="serviceAccount:${CLOUDBUILD_SA}" \
  --role=roles/artifactregistry.writer --project "$PROJECT_ID"
for runtime_sa in "$BACKEND_SA" "$FRONTEND_SA"; do
  gcloud iam service-accounts add-iam-policy-binding "$runtime_sa" \
    --member="serviceAccount:${CLOUDBUILD_SA}" \
    --role=roles/iam.serviceAccountUser --project "$PROJECT_ID"
done

# 6. Secrets: cria os recursos, mas não grava valores secretos neste script.
for secret in cuiudo-jwt-secret cuiudo-admin-password cuiudo-scheduler-token; do
  ensure_secret "$secret"
  gcloud secrets add-iam-policy-binding "$secret" \
    --member="serviceAccount:${BACKEND_SA}" \
    --role=roles/secretmanager.secretAccessor --project "$PROJECT_ID"
done

cat <<EOF

Bootstrap concluído para ${PROJECT_ID}.
Próximas ações manuais obrigatórias (fora deste script):
  - Adicionar versões aos secrets no Secret Manager por canal seguro:
      printf '%s' '\$JWT_SECRET' | gcloud secrets versions add cuiudo-jwt-secret --data-file=- --project ${PROJECT_ID}
      printf '%s' '\$ADMIN_DEFAULT_PASSWORD' | gcloud secrets versions add cuiudo-admin-password --data-file=- --project ${PROJECT_ID}
      printf '%s' '\$INTERNAL_SCHEDULER_TOKEN' | gcloud secrets versions add cuiudo-scheduler-token --data-file=- --project ${PROJECT_ID}
  - Conferir se a SA ${BACKEND_SA} mantém acesso secretAccessor aos três secrets após o bootstrap.
  - Configurar a SA ${CLOUDBUILD_SA} como identidade do trigger/Cloud Build.
  - Confirmar que a retention policy de 30 dias no Vault atende à política de compliance antes de bloqueá-la.
Nenhum comando de deploy Cloud Run foi executado por este script.
EOF
