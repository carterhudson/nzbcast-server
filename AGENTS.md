# NzbCast

A self-hosted living-room streamer. This repo is the server, as a library: it finds and streams Usenet releases.
It knows nothing of any frontend. A frontend is its own app that depends on the server (`nzbcast:server`) and runs it
with `runNzbcast`, adding its own routes, which reach the server through `NzbCore`. Jellyfin's API, for Jellyfin
apps, is the first, in the nzbcast-jellyfin repo, which is also what gets installed. The TV app and the browser app
live in the nzbcast-tv repo. Both are checked out beside this one and take the server from this checkout.

The GitHub wiki (https://github.com/carterhudson/nzbcast-server/wiki, cloned from
`https://github.com/carterhudson/nzbcast-server.wiki.git`) explains how each part works and records every significant
decision in its Decision Log. Read it before changing a design, and add to its Decision Log when you make one.

## Modules

| Module | What it is | Entry point |
|---|---|---|
| `api` | The contract for frontends: models (`nzbcast.shared`) and `NzbCore` (`nzbcast.api`) | none |
| `server` | Ktor CIO server on port 8700, Koin DI, Exposed + SQLite, as a library | `runNzbcast(frontend)` |

Streaming lives in `usenet-kotlin`, its own repo, from Maven Central. A checkout of it beside this repo replaces the
published version (`settings.gradle.kts` includes it as a composite build when present).

Kotlin 2.5, JVM toolchain 17. Versions live in `gradle/libs.versions.toml`.

### server (`server/src/main/kotlin/nzbcast/server`)

- `Main.kt`: `runNzbcast(frontend)`, which a frontend's `main` calls, plus the Koin module and routing. `/health`
  returns `unconfigured` when required settings are missing. `/` opens the settings page. The frontend's routes get
  a `ServerCore`, which implements `NzbCore` over the services below.
- `Settings.kt`: all configuration comes from environment variables, read once at startup. A frontend's systemd unit loads
  them from `~/.config/nzbcast/server.env`. Missing values do not stop the server; `settings/` serves a web form
  that writes that file.
- `catalog/`: TMDB (metadata, recommendations) and optional OMDb (Rotten Tomatoes) lookups.
- `sources/`: Newznab search across every configured indexer, merged into one list, release parsing and ranking,
  language preferences.
- `playback/`: `PlaybackService` picks a release and streams it straight from Usenet. It races several releases at
  once and lets a better-ranked one catch up. A release packed so it cannot stream counts as dead. `MediaProbe` reads
  a stream's tracks with ffprobe.
- Streaming lives in the `usenet-kotlin` library (`io.github.carterhudson.usenet`). `usenet-core`: NZB parsing,
  yEnc, the NNTP connection pool and RAR volume reading behind `UsenetClient.open(nzb)` and `bytes(file, range)`.
  `usenet-ktor`: `StreamRegistry` and `streamRoutes`, which serve `/stream/{id}` with HTTP ranges. Change and test it
  in that repo.
- `library/`: SQLite stores for watch progress, My List, and failed releases (`~/.local/share/nzbcast/library.db`).
- `logs/`, `settings/`: the server's own pages, `/logs` and `/settings`, and the settings API the form uses.

### api (`api/src`)

- `commonMain`: the models (`nzbcast.shared`) and `Outcome`, which compile for wasm too, for the browser app.
- `jvmMain`: `NzbCore` (what the server does for a frontend: trending, search, details, episodes, progress,
  My List, play, probe, stream paths) and `ProbedMedia`. The server installs JSON content negotiation and WebSockets
  for the whole app, so a frontend must not install them again.

## Commands

```bash
./gradlew :server:test                  # server tests (sources, catalog, library)
./gradlew :api:compileKotlinWasmJs      # check that the models still compile for the browser app
```

## Gotchas

- `api` keeps its wasm target although nothing here uses it: the browser app in the nzbcast-tv repo compiles it.
- Secrets (`TMDB_READ_TOKEN`, indexer and Usenet credentials) live only in `server.env` where the server runs.
  Never commit them.

## Conventions

- Commit messages are one plain sentence describing the user-visible effect ("Skip releases tagged FR when another
  language is wanted"). One topic per commit.
- One top-level type per file.
