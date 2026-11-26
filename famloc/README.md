# FamLoc

Self-hosted, end-to-end encrypted family location. Phones stay idle until an admin asks
"where is everyone?"; then each phone takes one GPS fix, encrypts it with the family key,
and sends it back through your homelab. The server only ever relays ciphertext.

```mermaid
sequenceDiagram
    autonumber
    participant A as Admin phone
    participant S as Homelab server
    participant M as Member phone (foreground service)

    M->>S: WebSocket /ws (bearer token), idle, ping every 50 s
    A->>S: POST /api/locate (admin token)
    S->>M: {"t":"locate","req":"r1"}
    Note over M: wake lock, one fused GPS fix,<br/>AES-256-GCM(family key, AAD = device id + r1)
    M->>S: {"t":"loc","req":"r1","blob":"…"}
    S->>A: [{id, req:"r1", blob, fresh:true}]
    Note over A: decrypt with family key,<br/>show on map
```

```mermaid
flowchart LR
    subgraph phones[Phones: hold the family key]
        A[Admin app]
        M[Member app]
    end
    subgraph lab[Homelab: never sees the key]
        S[famloc-server<br/>devices.json = token hashes<br/>last blob per device, RAM only]
    end
    TLS{{TLS: Caddy / Cloudflare Tunnel / tailscale serve}}
    A -- HTTPS --> TLS
    M -- WSS --> TLS
    TLS -- HTTP :8080 --> S
```

## Why not device admin

Device admin doesn't exempt an app from battery optimisation; it only grants policy powers
(lock, wipe, password rules), which is exactly the risk you were worried about. Samsung kills
apps that are optimised, not apps that lack admin. What actually keeps it alive:

| Mechanism | What it does |
|---|---|
| Foreground service, type `location` | Android won't kill it for being in the background, and it may read location while running |
| Battery optimisation exemption | Network access in Doze, so the socket survives the screen being off |
| Samsung App info → Battery → **Unrestricted**, and not in **Sleeping apps** | Stops One UI's own killer |
| Boot + update receivers | Restarts after reboot or app update |
| Idle socket, no polling | GPS is off between requests; the only steady cost is a tiny ping every 50 s |

The app's home screen has a checklist with buttons for each of these.

## Security model

- **End-to-end**: the 32-byte family key is created on the first admin's phone and travels
  only inside an admin-shown QR code. AES-256-GCM, with the device id and request id as
  associated data, so the server can't read fixes, forge them, or swap one person's location
  for another's. The fix timestamp is inside the ciphertext, so a replayed old blob shows as old.
- **Auth**: one random 256-bit token per phone. The server stores SHA-256 hashes only.
- **Roles**: only `admin` phones can locate or add people; members can only answer.
- **Revocation**: removing a phone kills its socket and token immediately.
  A removed phone still knows the family key; that only matters if someone also gets the
  ciphertext from your server. To fully rotate, everyone leaves and re-joins under a new first admin.
- **On the phone**: credentials are encrypted with a non-exportable Android Keystore key, kept
  out of backups, and the app blocks screenshots (`FLAG_SECURE`).
- **Transport**: the app refuses `http://`. Put TLS in front of the server.

Map tiles come from OpenStreetMap, so OSM sees which map area an admin views (not the
coordinates). The "Open in maps" button hands a point to your maps app.

## Server

```bash
cd famloc/server
mkdir -p data && sudo chown 65532:65532 data   # distroless nonroot user
```

Set `FAMLOC_URL` in `docker-compose.yml` to your public https address, then:

```bash
docker compose up -d --build
```

Enroll the first admin (prints a QR in the terminal):

```bash
docker compose exec famloc /famloc-server add -name Dad -role admin
```

Everyone else is added from the admin app (Family → add person icon → QR). Other commands:

```bash
docker compose exec famloc /famloc-server list
```

```bash
docker compose exec famloc /famloc-server revoke -id <id>
```

TLS options, any one:

- **Cloudflare Tunnel**: point a hostname at `http://famloc:8080`. WebSockets work out of the box; the 50 s ping stays under Cloudflare's 100 s idle cutoff. Don't put Cloudflare Access in front of it: the app authenticates with its own tokens.
- **Caddy**: `loc.example.com { reverse_proxy 127.0.0.1:8080 }`.
- **Tailscale**: `tailscale serve --bg 8080`, use the `https://<host>.<tailnet>.ts.net` URL. Every phone then needs Tailscale on.

Without Docker: `go build ./cmd/famloc-server && ./famloc-server serve -data ./data`.

## App

CI (`.github/workflows/famloc.yml`) runs tests and uploads an APK on every push touching `famloc/`.
For APKs that update over each other, add `FAMLOC_KEYSTORE_BASE64`, `FAMLOC_KEYSTORE_PASSWORD`,
`FAMLOC_KEY_ALIAS` and `FAMLOC_KEY_PASSWORD` repository secrets; without them CI builds a debug APK.

Local build:

```bash
cd famloc/android && ./gradlew :app:assembleDebug
```

Joining:

1. First admin: scan the server's terminal QR → **Create family**.
2. Everyone else: admin taps the add-person icon, enters a name and role, and the new phone scans the QR.
3. On each phone, finish the checklist (location "Allow all the time", notifications, battery unrestricted, and the Samsung steps).

## API

| Method | Path | Who | |
|---|---|---|---|
| GET | `/ws` | any device | socket; server sends `locate`, phone replies `loc` |
| GET | `/api/me` | any device | own id, name, role |
| GET | `/api/devices` | admin | list with online and last-seen |
| POST | `/api/devices` | admin | `{name, role}` → `{id, token}` |
| DELETE | `/api/devices/{id}` | admin | revoke |
| POST | `/api/locate` | admin | `{ids?}` → per device `{fresh, req, blob, at}`; waits up to 20 s; falls back to the last blob if a phone is offline |

Locates are rate limited to one per 3 s per admin.
