#!/bin/sh
# ==============================================================
# Initialisation du KV Consul — ms-simulateur-credit
# Appelé une seule fois via le service consul-init (docker-compose).
# Idempotent : ne ré-écrase pas une clé déjà présente.
# Pour forcer la mise à jour : make consul-push
# ==============================================================
set -e

CONSUL_ADDR="${CONSUL_HTTP_ADDR:-http://consul:8500}"
INIT_DIR="/consul/init"

echo "▶ Initialisation de la configuration Consul ($CONSUL_ADDR)..."

# Attend que Consul soit prêt (healthcheck docker-compose normalement suffisant)
until curl -sf "$CONSUL_ADDR/v1/status/leader" > /dev/null 2>&1; do
  echo "  Consul pas encore prêt — nouvelle tentative dans 2s..."
  sleep 2
done

# ─────────────────────────────────────────────────────────────
# Fonction : pousse un fichier dans le KV si la clé n'existe pas
# ─────────────────────────────────────────────────────────────
push_if_absent() {
  KEY="$1"
  FILE="$2"

  EXISTING=$(curl -sf "$CONSUL_ADDR/v1/kv/$KEY" 2>/dev/null || true)
  if [ -n "$EXISTING" ]; then
    echo "  ↳ Clé déjà présente, ignorée : $KEY"
  else
    curl -sf -X PUT --data-binary @"$FILE" "$CONSUL_ADDR/v1/kv/$KEY" > /dev/null
    echo "  ✔ Initialisée : $KEY"
  fi
}

# ─────────────────────────────────────────────────────────────
# Config commune — chargée par tous les profils
# ─────────────────────────────────────────────────────────────
push_if_absent \
  "config/ms-simulateur-credit/data" \
  "$INIT_DIR/ms-simulateur-credit.yml"

# ─────────────────────────────────────────────────────────────
# Config profil DEV — DB, Redis, logging dev
# ─────────────────────────────────────────────────────────────
push_if_absent \
  "config/ms-simulateur-credit,dev/data" \
  "$INIT_DIR/ms-simulateur-credit-dev.yml"

# ─────────────────────────────────────────────────────────────
# Config profil PROD — DB, Redis, logging prod (env vars)
# ─────────────────────────────────────────────────────────────
push_if_absent \
  "config/ms-simulateur-credit,prod/data" \
  "$INIT_DIR/ms-simulateur-credit-prod.yml"

echo ""
echo "✔ Configuration Consul prête"
echo "  UI → http://localhost:8500/ui/dc1/kv/config"
