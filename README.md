# Lock-in

Study planner for the Dec 2026 mids: the day-by-day plan, a live "now" card with focus mode, to-dos, topic
tracking (with the full AS 9618 Comp Sci tracker), and reminders ten minutes before every block.

> This lives on its own branch of [Aezdek/Randomness](https://github.com/Aezdek/Randomness)
> ("every project that is too small to get a repo gets a branch").

Three parts, one data model:

| Part | What it is |
| --- | --- |
| `app`, `core/*`, `feature/*` | Native Android app: Kotlin + Jetpack Compose, no WebView |
| `server/` | Sync server (Go + SQLite), also serves the web app. Runs on the homelab at `study.aezdek.xyz` |
| `web/` | The original HTML/CSS/JS app, now with the same offline-first sync |

```mermaid
flowchart LR
    subgraph Phone["Android app"]
        UI[Compose screens] -->|edit| Repo[StudyRepository]
        Repo -->|atomic write| Doc[(study.json<br/>records + outbox)]
        Repo -->|queue| WM[WorkManager<br/>SyncWorker]
        WM --> Engine[SyncEngine]
        Engine <--> Doc
    end
    subgraph Browser["Web app"]
        Views[views.js] --> Store[store.js] --> LS[(localStorage<br/>records + outbox)]
        Store --> SyncJs[sync.js]
    end
    Engine <-->|POST /api/sync<br/>Bearer token| Server
    SyncJs <-->|POST /api/sync| Server
    Server[lockin-server] --> DB[(SQLite<br/>latest version + rev)]
```

## Offline first, sync later

Every edit is saved on the device before anything touches the network, so the app works the same with no
connection. Each edit is a new version of one small record (a block tick, a topic status, a to-do, one tracker
field), stamped with a time and the device's id, and its key goes into an **outbox**.

```mermaid
sequenceDiagram
    participant A as Phone (offline)
    participant S as Server
    participant B as Browser
    A->>A: tick block, add to-do (saved + queued)
    Note over A: no network: WorkManager waits for a connection
    A->>S: sync {since: 12, changes: [2 records]}
    S->>S: keep each record only if newer (updatedAt, origin)
    S-->>A: {rev: 14, changes: [everything after 12]}
    A->>A: drop acknowledged records from outbox, merge the rest
    B->>S: sync {since: 9, changes: []}
    S-->>B: {rev: 14, changes: [...]}
```

- **Conflicts:** last writer wins per record, decided by `(updatedAt, origin)`, so every device ends up with the
  same value whatever order changes arrive in. Records are small on purpose: concepts, topicals and notes for a
  subtopic are separate records, so editing notes on the laptop and ticking concepts on the phone never clash.
  Deleted to-dos are kept as tombstones so they can't come back.
- **Clocks:** each device stamps edits later than anything it has seen, and the server clamps stamps more than
  five minutes in the future, so one wrong clock can't win forever.
- **Retries are safe:** a request lost halfway is just sent again; the server ignores versions it already has.
- **When the phone syncs:** two seconds after an edit (as soon as there is a network, even if the app was closed),
  whenever the app comes to the front, and every 30 minutes in the background. The browser syncs after edits,
  when the tab regains focus or the network returns, and every minute while open.
- **Status:** the bottom of Today shows "Synced 3 min ago" or how many changes are waiting; **Sync settings**
  has the details and a Sync now button.

## The Android app

| Module | Contents |
| --- | --- |
| `core:model` | Pure Kotlin: plan data, schedule logic, 9618 tracker data, the synced document and its merge rules |
| `core:data` | DataStore storage, Keystore-encrypted sync token, OkHttp sync client, `SyncEngine`, WorkManager, reminders |
| `core:designsystem` | Colours, Archivo (variable width) + Figtree type, and the web app's components in Compose |
| `feature:today` | Now card with time left, today's blocks, to-dos, catch-up, exam countdowns, focus mode |
| `feature:plan` | The whole plan, opening on today |
| `feature:todo` | To-dos with subject chips |
| `feature:topics` | Maths/Physics/Stats topics and the AS 9618 tracker |
| `feature:sync` | Server address, token, status, Sync now |
| `app` | Activity, bottom pill navigation, splash, notification permission |

Native touches the web wrapper didn't have:

- **Reminders.** An exact alarm ten minutes before each block and exam, re-set after reboot, time change and
  app update.
- **Focus mode.** Keeps the screen on and hides the system bars; back leaves.
- **Sync token at rest.** Stored only as AES-256-GCM ciphertext under a non-exportable Android Keystore key,
  and kept out of backups. The app talks to the server over HTTPS only.
- **Size.** The signed release APK is about 2 MB.

### AS 9618 tracker

Comp Sci on the Topics tab is the AS 9618 topic tracker: 12 chapters (Paper 1 and 2), 82 subtopics, each with
**Concepts** (not started, revising, clear), **Topicals** (not started, in progress, done) and notes, plus the gold
revision checkpoint after every three subtopics and each chapter's exam weight. The old Comp Sci topic ticks carry
over as each chapter's starting Concepts status (for example, Hardware and Logic gates "done" become Chapter 3
"clear", except the monitoring and control subtopic, which was "not started").

## Building

Requirements: JDK 17+ and the Android SDK (compileSdk 37). The Gradle wrapper downloads Gradle itself.

```bash
./gradlew :core:model:test testDebugUnitTest   # unit, sync and Robolectric UI tests
./gradlew :app:assembleDebug                   # debug APK (xyz.aezdek.lockin.debug)
```

`ScreenshotTest` writes every screen to `app/build/screenshots/` (add `-Pscreens.dark` for dark mode).
`LiveServerTest` runs two simulated phones against a real server when `LOCKIN_E2E_URL` and `LOCKIN_E2E_TOKEN`
are set.

### Signing

Every release APK is signed with the same key (`lockin-release.jks`, alias `lockin`), so new builds install as
updates. Keep the `.jks` and its password safe: without them, the next APK can't be installed over the old one.

- **CI:** `.github/workflows/lockin.yml` tests and builds a signed APK on every push, and attaches it to a GitHub
  release for tags `lockin-v*`. Store the key once:
  ```bash
  scripts/set-signing-secrets.sh lockin-release.jks
  ```
  This sets `LOCKIN_KEYSTORE_BASE64`, `LOCKIN_KEYSTORE_PASSWORD`, `LOCKIN_KEY_ALIAS` and `LOCKIN_KEY_PASSWORD`.
- **Local:** export `LOCKIN_KEYSTORE_PATH`, `LOCKIN_KEYSTORE_PASSWORD`, `LOCKIN_KEY_ALIAS`, `LOCKIN_KEY_PASSWORD`
  (or set `lockin.keystore`, `lockin.storePassword`, `lockin.keyAlias`, `lockin.keyPassword` in
  `~/.gradle/gradle.properties`), then `./gradlew :app:assembleRelease`.

The earlier Capacitor build was signed with a throwaway debug key, so uninstall it before installing this one.

## Server (homelab)

`hl/install.sh` installs it the `/opt/hl` way and is also how you update:

```bash
git clone -b claude/quirky-allen-vqwqov https://github.com/Aezdek/Randomness.git /tmp/lockin-src && bash /tmp/lockin-src/hl/install.sh
```

It creates `/opt/hl/lockin` (`docker-compose.yml`, `.env` with a generated `LOCKIN_TOKEN`, `data/`, `files/`, `src/`),
binds `127.0.0.1:8475`, picks a free `172.30.x.0/24` subnet, adds the row to `PORTS.md`, adds the
`study.aezdek.xyz` ingress rule to `/etc/cloudflared/config.yml` (backing it up first), routes DNS through the tunnel,
and prints the token. After that, update with `bash /opt/hl/lockin/src/hl/install.sh`.

- Web app: `https://study.aezdek.xyz` (enter the token once at `/#sync`)
- Latest APK: `https://study.aezdek.xyz/lock-in.apk` (copied from `dist/lock-in.apk` on each run)
- Back up `/opt/hl/lockin/data`

| Env | Default | |
| --- | --- | --- |
| `LOCKIN_TOKEN` | (required) | Shared secret, 24+ characters |
| `LOCKIN_DB` | `/data/lockin.db` | SQLite file |
| `LOCKIN_WEB` | `/app/web` | Web app directory, empty to serve the API only |
| `LOCKIN_FILES` | `/files` | Folder holding `lock-in.apk` |
| `LOCKIN_ADDR` | `:8080` | Listen address |

### API

`POST /api/sync` with `Authorization: Bearer <token>`:

```json
{ "deviceId": "android-1a2b3c4d", "since": 12,
  "changes": [{ "kind": "block", "id": "2026-11-28-0", "data": {"done": true},
                "updatedAt": 1795876543210, "origin": "android-1a2b3c4d", "deleted": false }] }
```

Returns `{ "rev": 14, "changes": [...], "more": false }`: every record changed after `since`. When `more` is true,
call again with `since = rev`. `kind` is one of `block`, `topic`, `todo`, `cs`. `GET /api/health` returns
`{"ok": true}`.
