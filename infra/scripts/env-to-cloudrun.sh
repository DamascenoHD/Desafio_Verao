#!/usr/bin/env bash
# Convert a dotenv file into a Cloud Run --env-vars-file YAML, excluding secrets.
set -euo pipefail

usage() {
  echo "Uso: $0 <arquivo.env> <saida.yaml> [CHAVE=VALOR ...]" >&2
  exit 2
}

[[ $# -ge 2 ]] || usage
INPUT_FILE=$1
OUTPUT_FILE=$2
shift 2
[[ -f "$INPUT_FILE" ]] || { echo "Arquivo de entrada não encontrado: $INPUT_FILE" >&2; exit 1; }

is_sensitive() {
  case "$1" in
    JWT_SECRET|ADMIN_DEFAULT_PASSWORD|INTERNAL_SCHEDULER_TOKEN) return 0 ;;
    *) return 1 ;;
  esac
}

trim() {
  local value=$1
  value="${value#"${value%%[![:space:]]*}"}"
  value="${value%"${value##*[![:space:]]}"}"
  printf '%s' "$value"
}

is_overridden() {
  local key=$1 item
  for item in "$@"; do
    [[ "$item" == *=* ]] || continue
    [[ "${item%%=*}" == "$key" ]] && return 0
  done
  return 1
}

write_assignment() {
  local assignment=$1 key value
  [[ "$assignment" == *=* ]] || { echo "Linha inválida (esperado CHAVE=VALOR): $assignment" >&2; return 1; }
  key=$(trim "${assignment%%=*}")
  value=$(trim "${assignment#*=}")
  [[ "$key" =~ ^[A-Za-z_][A-Za-z0-9_]*$ ]] || { echo "Nome de variável inválido: $key" >&2; return 1; }
  if is_sensitive "$key"; then
    return 0
  fi
  if [[ ${#value} -ge 2 ]]; then
    if [[ "$value" == \"*\" ]]; then
      value=${value:1:${#value}-2}
    elif [[ "$value" == \'*\' ]]; then
      value=${value:1:${#value}-2}
    fi
  fi
  # YAML double-quoted scalar escaping.
  value=${value//\\/\\\\}
  value=${value//\"/\\\"}
  value=${value//$'\t'/\\t}
  printf '%s: "%s"\n' "$key" "$value" >> "$TEMP_OUTPUT"
}

OUTPUT_DIR=$(dirname "$OUTPUT_FILE")
mkdir -p "$OUTPUT_DIR"
TEMP_OUTPUT=$(mktemp "$OUTPUT_DIR/.env-cloudrun.XXXXXX")
trap 'rm -f "$TEMP_OUTPUT"' EXIT

while IFS= read -r line || [[ -n "$line" ]]; do
  line=${line%$'\r'}
  line=$(trim "$line")
  [[ -z "$line" || "$line" == \#* ]] && continue
  if [[ "$line" == export\ * ]]; then
    line=${line#export }
  fi
  current_key=$(trim "${line%%=*}")
  if is_overridden "$current_key" "$@"; then
    continue
  fi
  write_assignment "$line"
done < "$INPUT_FILE"

# Optional overrides are used by Cloud Build to inject the URL discovered after deployment.
for override in "$@"; do
  write_assignment "$override"
done

mv "$TEMP_OUTPUT" "$OUTPUT_FILE"
trap - EXIT
