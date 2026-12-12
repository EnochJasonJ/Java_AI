#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OUTPUT_DIR="${1:-$ROOT_DIR/deploy/aws/artifacts}"
mkdir -p "$OUTPUT_DIR"
OUTPUT_DIR="$(cd "$OUTPUT_DIR" && pwd)"
rm -f \
  "$OUTPUT_DIR/spring-boot-backend.zip" \
  "$OUTPUT_DIR/fastapi-genai-service.zip" \
  "$OUTPUT_DIR/frontend.zip"
WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

if ! command -v zip >/dev/null 2>&1; then
  echo "The zip utility is required to create Elastic Beanstalk source bundles." >&2
  exit 1
fi

mvn -B -Dnet.bytebuddy.experimental=true -f "$ROOT_DIR/spring-boot-backend/pom.xml" clean package
JAR_FILE="$(find "$ROOT_DIR/spring-boot-backend/target" -maxdepth 1 -type f -name '*.jar' ! -name '*.original' -print -quit)"
if [[ -z "$JAR_FILE" ]]; then
  echo "Maven did not produce the Spring Boot application JAR." >&2
  exit 1
fi

mkdir -p "$WORK_DIR/backend/.ebextensions"
cp "$JAR_FILE" "$WORK_DIR/backend/app.jar"
cp "$ROOT_DIR/spring-boot-backend/Procfile" "$WORK_DIR/backend/Procfile"
cp "$ROOT_DIR/spring-boot-backend/.ebextensions/health.config" "$WORK_DIR/backend/.ebextensions/health.config"
cp "$ROOT_DIR/spring-boot-backend/.ebextensions/aws.config" "$WORK_DIR/backend/.ebextensions/aws.config"
(cd "$WORK_DIR/backend" && zip -qr "$OUTPUT_DIR/spring-boot-backend.zip" .)

mkdir -p "$WORK_DIR/genai/.ebextensions"
cp "$ROOT_DIR/fastapi-genai-service/main.py" "$WORK_DIR/genai/main.py"
cp "$ROOT_DIR/fastapi-genai-service/guardrails.py" "$WORK_DIR/genai/guardrails.py"
cp "$ROOT_DIR/fastapi-genai-service/requirements.txt" "$WORK_DIR/genai/requirements.txt"
cp "$ROOT_DIR/fastapi-genai-service/Procfile" "$WORK_DIR/genai/Procfile"
cp "$ROOT_DIR/fastapi-genai-service/.ebextensions/health.config" "$WORK_DIR/genai/.ebextensions/health.config"
(cd "$WORK_DIR/genai" && zip -qr "$OUTPUT_DIR/fastapi-genai-service.zip" .)

(cd "$ROOT_DIR/frontend" && npm ci && npm run build)
mkdir -p "$WORK_DIR/frontend"
cp -R "$ROOT_DIR/frontend/dist/." "$WORK_DIR/frontend/"
(cd "$WORK_DIR/frontend" && zip -qr "$OUTPUT_DIR/frontend.zip" .)

printf 'Created deployment bundles in %s\n' "$OUTPUT_DIR"
