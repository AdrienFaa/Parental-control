#!/bin/sh
# Lancé à chaque démarrage de l'instance (service relais) : relit la configuration, récupère la
# dernière version du serveur et le (re)lance. Redéployer = pousser une image puis redémarrer l'instance.
set -eu
cd /opt/relais

# Configuration (adresse, image, codes e-mail) déposée par GitHub Actions dans les « user data » Scaleway.
# L'API des métadonnées n'accepte que les ports source privilégiés (< 1024).
if curl -sf --local-port 1-1023 http://169.254.42.42/user_data/relais-env -o .env.new; then
  mv .env.new .env
fi
chmod 600 .env
set -a
. ./.env
set +a
grep -E '^(SMTP_|RELAY_)' .env > relay.env || true
chmod 600 relay.env

echo "$REGISTRY_PASSWORD" | docker login rg.fr-par.scw.cloud -u nologin --password-stdin
docker compose pull
docker compose up -d --remove-orphans
docker image prune -f
