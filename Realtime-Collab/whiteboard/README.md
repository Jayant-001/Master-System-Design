# Whiteboard: a multiplayer drawing board

A small Excalidraw-style board where several people draw together in real time. Built milestone by milestone: **build → test → add a feature**.

- **Frontend:** the real Excalidraw editor as a React component. We only write the glue that connects it to our server, so there's very little frontend code.
- **Backend (the learning part):** a Go server that handles rooms, live cursors, syncing drawings between users, resolving conflicts, reconnects, persistence, and scale-out.

Concepts are explained just in time. Each milestone links to the matching chapter in [`../docs`](../docs/README.md) if you want more depth.

---

## How we work

1. Pick the next milestone below.
2. I post code and hints in chat; you type it, run it, and break it.
3. Test it (two browser tabs, plus Go tests), then tick it off in [Progress](#progress).

---

## Tech stack

| Part | Choice | Why |
|---|---|---|
| Backend | Go, standard `net/http` | One small binary; goroutines suit WebSockets |
| WebSocket | `github.com/coder/websocket` + `wsjson` | Small API; checks `Origin` by default |
| Logging | `log/slog` (standard library) | Structured logs, nothing to install |
| Tests | `go test -race`, `httptest`, `testify/require` | Real in-process server and clients; short assertions |
| Rate limiting (M7) | `golang.org/x/time/rate` | One line per connection |
| Frontend | React + Vite + TypeScript | You already know it |
| Drawing | `@excalidraw/excalidraw` | Full editor for free (shapes, text, undo, z-order); it exposes `version`, `versionNonce`, and `isDeleted` on every element, which we sync |
| Reconnect (M6) | `partysocket` | WebSocket client with reconnect and backoff built in |
| Database (M9) | Postgres (Neon free tier) + `github.com/jackc/pgx/v5` | Durable storage; Render's free disk is wiped on restart |
| Scale-out (M11) | Redis pub/sub (local, via Docker/Finch) + `github.com/redis/go-redis/v9` | Fan-out between server instances |
| Hosting | Render free web service (Docker) | WebSockets work; auto-deploys from GitHub |
| CI | GitHub Actions: `go test -race ./...` and `npm run build` | Catches breakage before deploy |

Render free tier: the app sleeps after 15 minutes without traffic (about 1 minute to wake up), runs as a single instance, and loses its disk on every restart.

---

## Architecture

```
 Browser tab (React + Excalidraw)                 Go server
 ┌───────────────────────────────┐   WebSocket   ┌──────────────────────────────────┐
 │ Excalidraw editor             │  /ws?room=ID  │ Hub                              │
 │  onChange  → send changed     │ ────────────► │  rooms: map[roomID]*Room         │
 │              elements         │               │  Room:                           │
 │  onPointerUpdate → send cursor│ ◄──────────── │   clients (one goroutine pair    │
 │  updateScene ← merged elements│   broadcast   │     each: reader + writer)       │
 │              ← collaborators  │               │   elements: map[id]Element       │
 └───────────────────────────────┘               │     (merged by LWW per element)  │
                                                 │   presence: cursors, names       │
                                                 └───────────────┬──────────────────┘
                                                                 │ M9: save/load scene
                                                                 ▼
                                                             Postgres
```

**Dev:** Vite serves the frontend on `localhost:5173` and proxies `/ws` to the Go server on `127.0.0.1:8080`.
**Prod:** one Docker image. Go serves the built frontend (embedded with `//go:embed`) and `/ws` on the same port.

---

## Folder layout

```
Realtime-Collab/                    ← Go module root (run go commands from here)
└── whiteboard/
    ├── README.md
    ├── cmd/server/main.go          ← config (HOST, PORT, ...), HTTP routes, start
    ├── internal/
    │   ├── hub/                    ← rooms, clients, broadcast, merge (+ tests)
    │   ├── protocol/               ← message types shared by hub and tests
    │   └── store/                  ← M9: Postgres save/load
    ├── web/                        ← Vite + React + TS app
    │   ├── src/App.tsx             ← Excalidraw + sync glue
    │   └── embed.go                ← M8: embeds web/dist into the Go binary
    └── Dockerfile                  ← M8
```

---

## Message protocol (v1)

All messages are JSON: `{"type": "...", ...}`. The server adds the sender's `id`; it never trusts an ID sent by a client.

| Type | Direction | Fields | Milestone |
|---|---|---|---|
| `welcome` | server → client | `id` (your client ID), `color` | M1 |
| `cursor` | client → server | `x`, `y` (scene coordinates), `button` | M1 |
| `cursor` | server → others | `id`, `x`, `y`, `button`, `name`, `color` | M1 |
| `hello` | client → server | `name` | M2 |
| `join` / `leave` | server → others | `id`, `name`, `color` | M2 |
| `scene` | server → client | `elements` (the full room scene, on join) | M3 |
| `elements` | client → server | `elements` (only the ones that changed) | M3 |
| `elements` | server → others | `elements` (after the server's merge) | M3 |
| `error` | server → client | `code`, `message` | M7 |

---

## Milestones

### M0: Setup
**Goal:** the Go server and the Excalidraw page both run locally.
- Go: `cmd/server` with `GET /healthz` returning `ok`. Config from env: `HOST` (default `127.0.0.1`), `PORT` (default `8080`).
- Web: `npm create vite@latest web -- --template react-ts`, add `@excalidraw/excalidraw`, render it full-screen.
- Vite proxy: `/ws` → `ws://127.0.0.1:8080` (with WebSocket proxying enabled).

**Done when:** `curl 127.0.0.1:8080/healthz` prints `ok`; `npm run dev` shows the Excalidraw editor.

### M1: Rooms and live cursors
**Concepts:** WebSockets, one reader goroutine and one writer goroutine per client, fan-out. ([Ch 4](../docs/04-realtime-transport-scaling.md))
- `GET /ws?room=<id>` upgrades to a WebSocket and adds the client to that room (create the room if it's new).
- On `cursor`, attach the sender's id and send it to everyone else in the room.
- Frontend: `onPointerUpdate` → send `cursor`; incoming `cursor` → Excalidraw `collaborators` (Excalidraw draws the cursors).
- Non-blocking broadcast: a slow client must not block the room.

**Test:** Go test that starts the server with `httptest`, connects two clients to the same room and one to another room, and checks who receives the cursor.
**Done when:** two tabs on the same room see each other's cursors; a tab on a different room sees nothing.

### M2: Presence (names, colors, join/leave, heartbeats)
**Concepts:** presence vs document data, heartbeats, timeouts. ([Ch 9](../docs/09-presence-awareness.md))
- `hello {name}` after connecting; server assigns a color; broadcasts `join`.
- Closing a tab → server broadcasts `leave` → its cursor disappears.
- Ping every 20 s; drop clients silent for 30 s.

**Test:** client disconnects → others receive `leave`.

### M3: Share the drawing
**Concepts:** the server holds an authoritative copy of each room; new joiners get a snapshot. ([Ch 8](../docs/08-sync-storage-offline.md))
- Server keeps `elements map[elementID]Element` per room (Go structs only need `id`, `version`, `versionNonce`, `isDeleted`; keep the rest as raw JSON).
- On join: send `scene` with all elements.
- Frontend: on change, send only elements whose `version` is newer than what you last sent.

**Done when:** draw in tab A, open tab B later, and B shows the drawing.

### M4: Conflicts (two people edit the same shape)
**Concepts:** LWW-Register per element; `versionNonce` as the tie-breaker (like your Lamport `(time, node)`); `isDeleted` tombstones. ([Ch 5](../docs/05-crdt-fundamentals.md), [Ch 10 §5](../docs/10-server-authoritative-real-systems.md))
- Merge rule (server and client): incoming element wins if `version` is higher; if equal, the lower `versionNonce` wins.
- Server merges, then broadcasts only the elements that actually changed.
- Deletes are just elements with `isDeleted: true`.

**Test:** table test of the merge function (higher version wins, tie → lower nonce, older update ignored, delete propagates); random test: apply the same updates in shuffled orders → same final scene.
**Done when:** both tabs drag the same rectangle at once and end up showing the same position.

### M5: Less traffic
**Concepts:** throttling, deltas, batching per tick. ([Ch 3 §11](../docs/03-lerp-interpolation-netcode.md), [Ch 4 §8](../docs/04-realtime-transport-scaling.md))
- Frontend: throttle cursor sends (~25/s) and element sends (~10/s).
- Server: per room, collect updates and flush once per tick (e.g. every 50 ms).
- Log messages/s in and out per room.

**Done when:** dragging a shape for 5 seconds sends tens of messages, not hundreds.

### M6: Survive bad Wi-Fi
**Concepts:** reconnect with backoff and jitter, resync after reconnect. ([Ch 4 §3–5](../docs/04-realtime-transport-scaling.md))
- Frontend: switch to `partysocket` (reconnects automatically).
- On reconnect: server sends `scene`; client merges it and sends back any local elements newer than the server's.

**Done when:** stop the server, draw for a while in both tabs, start it again, and both tabs converge with nothing lost.

### M7: Hardening before going public
**Concepts:** exposure, limits, abuse. ([Ch 4 §10](../docs/04-realtime-transport-scaling.md))
- Room IDs: random and hard to guess (frontend generates one and puts it in the URL hash, like Excalidraw does).
- `conn.SetReadLimit` (for example 1 MB); per-connection rate limit with `x/time/rate`.
- Keep the library's default `Origin` check; `ALLOWED_ORIGINS` env var only for the Vite dev origin.
- Validate incoming messages (types, sizes, element count per room).

### M8: Deploy to Render
- `web/embed.go` embeds `web/dist`; Go serves it at `/`.
- Multi-stage `Dockerfile`: Node builds `web/dist` → Go builds the binary → small runtime image.
- Render: Docker web service from the GitHub repo, `HOST=0.0.0.0` (Render sets `PORT`), health check `/healthz`.
- **Once deployed, anyone with the URL can open the app**; access to a board depends on knowing its room ID. That's the intended model (like excalidraw.com rooms). M7 must be done first.

**Done when:** you and a friend on different networks draw on the same board.

### M9: Boards survive restarts
**Concepts:** snapshot persistence, debounced writes, what happens to in-memory state. ([Ch 8 §7](../docs/08-sync-storage-offline.md))
- Table `rooms(id text primary key, elements jsonb, updated_at timestamptz)`.
- Load on first join; save at most every few seconds while a room has changes, and when the last client leaves.
- `DATABASE_URL` env var (Neon); Postgres in Docker for local dev.

**Done when:** redeploy on Render and the board is still there.

### M10: Testing under bad conditions
**Concepts:** simulated latency, drops, many clients. ([Ch 11](../docs/11-testing-distributed-algorithms.md))
- A Go "bot" command: N fake clients join a room, move cursors, and edit random elements.
- Test with added delay/drops; check every client ends with the same scene.

### M11: Two servers
**Concepts:** room ownership, pub/sub fan-out, consistent hashing. ([Ch 4 §6–7](../docs/04-realtime-transport-scaling.md))
- Run two server instances plus Redis with `docker compose` locally.
- Each instance publishes room updates to Redis and forwards updates from the other instance to its own clients.
- Discuss: which instance owns the room's state? (Simple version: every instance merges; harder version: one owner per room.)

### Stretch ideas
- End-to-end encryption like Excalidraw (encrypt in the browser, the server only relays).
- Images (Excalidraw "files") stored in object storage.
- Version history (snapshots you can restore).
- Smoother remote cursors with interpolation ([Ch 3](../docs/03-lerp-interpolation-netcode.md)).
- Next project: a collaborative text editor with Yjs, where OT/CRDT text sync really matters.

---

## Commands

```bash
# from Realtime-Collab/
go run ./whiteboard/cmd/server          # backend on 127.0.0.1:8080
go test -race ./whiteboard/...          # tests

# from Realtime-Collab/whiteboard/web/
npm install
npm run dev                             # frontend on localhost:5173
npm run build                           # production build into web/dist
```

---

## Progress

- [ ] M0 Setup
- [ ] M1 Rooms and live cursors
- [ ] M2 Presence
- [ ] M3 Share the drawing
- [ ] M4 Conflicts
- [ ] M5 Less traffic
- [ ] M6 Survive bad Wi-Fi
- [ ] M7 Hardening
- [ ] M8 Deploy to Render
- [ ] M9 Persistence
- [ ] M10 Testing under bad conditions
- [ ] M11 Two servers
