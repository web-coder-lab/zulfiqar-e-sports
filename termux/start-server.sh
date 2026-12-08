#!/data/data/com.termux/files/usr/bin/bash
# ZULFIQAR E SPORTS FastAPI server for Termux.
# Listens on 0.0.0.0:8080. App on the same phone uses http://127.0.0.1:8080
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/backend"

if ! command -v python >/dev/null 2>&1; then
  echo "Python missing. Termux mein: pkg install python"
  exit 1
fi

if [ ! -d .venv ]; then
  python -m venv .venv
fi
# shellcheck disable=SC1091
source .venv/bin/activate
python -m pip install --upgrade pip

# Termux Rust cannot build pydantic-core. Download the matching Android wheel.
ARCH="$(uname -m)"
case "$ARCH" in
  aarch64) WHL="pydantic_core-2.50.0-cp314-cp314-android_24_arm64_v8a.whl" ;;
  arm|armv7l|armv8l) WHL="pydantic_core-2.50.0-cp314-cp314-android_24_armeabi_v7a.whl" ;;
  x86_64) WHL="pydantic_core-2.50.0-cp314-cp314-android_24_x86_64.whl" ;;
  i686|i386) WHL="pydantic_core-2.50.0-cp314-cp314-android_24_x86.whl" ;;
  *) echo "Unsupported CPU: $ARCH"; exit 1 ;;
esac
WHEEL_URL="https://github.com/Eutalix/android-pydantic-core/releases/download/v2.50.0/${WHL}"
echo "Downloading ${WHL}"
curl -fL --retry 3 -o "$ROOT/${WHL}" "$WHEEL_URL"
python -m pip install "$ROOT/${WHL}"
rm -f "$ROOT/${WHL}"
python -m pip install -r requirements-termux.txt

mkdir -p data
ENV_FILE="$ROOT/backend/.env"
if [ ! -f "$ENV_FILE" ]; then
  SETUP=$(python - << 'PY'
import secrets
print(secrets.token_urlsafe(32))
PY
)
  JWT=$(python - << 'PY'
import secrets
print(secrets.token_urlsafe(48))
PY
)
  ADMIN=$(python - << 'PY'
import secrets
print(secrets.token_urlsafe(32))
PY
)
  cat > "$ENV_FILE" << ENV
PORT=8080
REQUIRE_HTTPS=false
ALLOWED_HOSTS=localhost,127.0.0.1
SYNC_GATEWAY_DB=./data/sync_gateway.sqlite3
ADMIN_SECURITY_DB=./data/admin_security.sqlite3
SYNC_PAGE_MAX=500
ZULFIQAR_ADMIN_TOKEN=${ADMIN}
ZULFIQAR_SETUP_TOKEN=${SETUP}
SECURITY_JWT_SECRET=${JWT}
OWNER_USERNAME=hussain
OWNER_PASSWORD=ZulfiqarOwner#2026
FIREBASE_PROJECT_ID=
GOOGLE_APPLICATION_CREDENTIALS=
MONGODB_URI=
MONGODB_DATABASE=zulfiqar_sync
POSTGRES_DSN=
ENV
  echo "===== FIRST RUN SECRETS ====="
  echo "One-time Owner setup token (app mein yeh daalo, phir server se hata do):"
  echo "$SETUP"
  echo "=============================="
else
  if ! grep -q '^OWNER_USERNAME=' "$ENV_FILE"; then
    printf '\nOWNER_USERNAME=hussain\nOWNER_PASSWORD=ZulfiqarOwner#2026\n' >> "$ENV_FILE"
  fi
fi

set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a
export PORT="${PORT:-8080}"
export REQUIRE_HTTPS="${REQUIRE_HTTPS:-false}"

echo "Permanent login — username: hussain"
echo "Permanent login — password: ZulfiqarOwner#2026"
echo "Starting ZULFIQAR server on http://127.0.0.1:${PORT}"
echo "App Settings mein yahi URL save karo: http://127.0.0.1:${PORT}"
echo "Firebase / MongoDB / PostgreSQL is Termux install mein nahi hain. Local SQLite chalega."
exec python run.py
