#!/usr/bin/env bash
# Installs or updates Lock-in on the homelab, the /opt/hl way:
#   /opt/hl/lockin/docker-compose.yml   generated once (port 8475 on 127.0.0.1, own 172.30.x subnet)
#   /opt/hl/lockin/.env                 LOCKIN_TOKEN, generated once
#   /opt/hl/lockin/data/                SQLite database (back this up)
#   /opt/hl/lockin/files/lock-in.apk    served at https://study.aezdek.xyz/lock-in.apk
#   /opt/hl/lockin/src/                 git checkout this builds from
# Also adds the PORTS.md row and the cloudflared ingress + DNS route for study.aezdek.xyz.
# Safe to re-run: that is how you update (pulls, rebuilds, refreshes the APK).
set -euo pipefail

HL_ROOT=${HL_ROOT:-/opt/hl}
DIR=$HL_ROOT/lockin
REPO=${LOCKIN_REPO:-https://github.com/Aezdek/Randomness.git}
BRANCH=${LOCKIN_BRANCH:-claude/quirky-allen-vqwqov}
PORT=8475
HOST=study.aezdek.xyz
CF=${LOCKIN_CF_CONFIG:-/etc/cloudflared/config.yml}

say() { printf '\n\033[1m==> %s\033[0m\n' "$*"; }

say "Source ($BRANCH)"
if ! mkdir -p "$DIR" 2>/dev/null; then sudo install -d -o "$(id -u)" -g "$(id -g)" "$DIR"; fi
mkdir -p "$DIR"/data "$DIR"/files
if [ -d "$DIR/src/.git" ]; then
  git -C "$DIR/src" fetch -q origin "$BRANCH"
  git -C "$DIR/src" checkout -q -B "$BRANCH" FETCH_HEAD
else
  git clone -q --depth 1 -b "$BRANCH" "$REPO" "$DIR/src"
fi
git -C "$DIR/src" log -1 --format='%h %s'

if [ ! -f "$DIR/.env" ]; then
  say "Token"
  umask 077
  echo "LOCKIN_TOKEN=$(openssl rand -hex 24)" > "$DIR/.env"
  umask 022
fi

if [ ! -f "$DIR/docker-compose.yml" ]; then
  say "Compose file"
  if ss -ltn | grep -qE "[:.]$PORT\s"; then
    echo "Port $PORT is already in use. Check PORTS.md / ss -ltnp." >&2; exit 1
  fi
  used=$(docker network inspect $(docker network ls -q) --format '{{range .IPAM.Config}}{{.Subnet}} {{end}}' 2>/dev/null; cat "$HL_ROOT"/*/docker-compose.y*ml 2>/dev/null | grep -oE '172\.30\.[0-9]+\.0/24' || true)
  n=6; while echo "$used" | grep -q "172\.30\.$n\.0/24"; do n=$((n + 1)); done
  cat > "$DIR/docker-compose.yml" <<YML
services:
  lockin:
    container_name: lockin
    build:
      context: ./src
      dockerfile: server/Dockerfile
    image: lockin-server:local
    restart: unless-stopped
    user: "1000:1000"
    environment:
      LOCKIN_TOKEN: \${LOCKIN_TOKEN}
    ports:
      - "127.0.0.1:$PORT:8080"
    volumes:
      - ./data:/data
      - ./files:/files:ro
    mem_limit: 128m

networks:
  default:
    ipam:
      config:
        - subnet: 172.30.$n.0/24
YML
  echo "Subnet 172.30.$n.0/24"
fi

say "APK"
cp "$DIR/src/dist/lock-in.apk" "$DIR/files/lock-in.apk"
ls -lh "$DIR/files/lock-in.apk" | awk '{print $5, $9}'

say "Build and start"
(cd "$DIR" && docker compose up -d --build)
for i in $(seq 1 20); do
  curl -fsS "http://127.0.0.1:$PORT/api/health" >/dev/null 2>&1 && break
  sleep 1
done
curl -fsS "http://127.0.0.1:$PORT/api/health" && echo

if [ -f "$HL_ROOT/PORTS.md" ] && ! grep -q "| $PORT |" "$HL_ROOT/PORTS.md"; then
  say "PORTS.md"
  sed -i "/^| 8470 | lo | Hush/a | $PORT | lo | Lock-in (sync API + web app + APK) | lockin | $HOST |" "$HL_ROOT/PORTS.md"
  grep -q "| $PORT |" "$HL_ROOT/PORTS.md" || echo "| $PORT | lo | Lock-in (sync API + web app + APK) | lockin | $HOST |" >> "$HL_ROOT/PORTS.md"
  grep "| $PORT |" "$HL_ROOT/PORTS.md"
fi

if ! sudo grep -q "hostname: $HOST" "$CF"; then
  say "cloudflared ingress"
  sudo cp "$CF" "$CF.bak-$(date +%Y%m%d-%H%M%S)"
  tmp=$(mktemp)
  sudo awk -v host="$HOST" -v port="$PORT" '
    !done && /^[[:space:]]*-[[:space:]]*service:[[:space:]]*http_status:/ {
      match($0, /^[[:space:]]*/); ind = substr($0, 1, RLENGTH)
      print ind "- hostname: " host
      print ind "  service: http://localhost:" port
      done = 1
    }
    { print }
    END { if (!done) exit 3 }' "$CF" > "$tmp" || { echo "No catch-all 'service: http_status:404' rule found in $CF; add the $HOST rule by hand." >&2; exit 1; }
  sudo install -m 644 "$tmp" "$CF"; rm -f "$tmp"
  sudo cloudflared tunnel --config "$CF" ingress validate
  sudo systemctl restart cloudflared
fi

say "DNS"
tunnel=$(sudo awk '/^tunnel:/ {print $2}' "$CF")
cloudflared tunnel route dns "$tunnel" "$HOST" 2>&1 | tail -1 || true

say "Done"
echo "Web app:   https://$HOST"
echo "APK:       https://$HOST/lock-in.apk"
echo "Token:     $(cut -d= -f2 "$DIR/.env")"
echo "Put the token in the app: Today -> Sync settings (and once at https://$HOST/#sync in a browser)."
