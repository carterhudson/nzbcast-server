# NzbCast

A self-hosted living-room streamer. This repo is the server: a Ktor server that finds and streams Usenet releases,
and hosts frontends as wrappers. `api` is the contract a frontend compiles against. Wrappers live in their own
repos: Jellyfin's API, for Jellyfin apps, is the first, in the nzbcast-jellyfin repo. The TV app and the browser app
live in the nzbcast-tv repo. Both are checked out beside this one and take `api` (as `nzbcast:api`) from this
checkout.

The GitHub wiki (https://github.com/carterhudson/nzbcast-server/wiki, cloned from
`https://github.com/carterhudson/nzbcast-server.wiki.git`) explains how each part works and records every significant
decision in its Decision Log. Read it before changing a design, and add to its Decision Log when you make one.

## Modules

| Module | What it is | Entry point |
|---|---|---|
| `api` | The contract for frontends: models (`nzbcast.shared`) and wrapper types (`nzbcast.api`) | none |
| `server` | Ktor CIO server on port 8700, Koin DI, Exposed + SQLite; hosts the wrappers | `nzbcast.server.MainKt` |

Streaming lives in `usenet-kotlin`, its own repo, from Maven Central. A checkout of it beside this repo replaces the
published version (`settings.gradle.kts` includes it as a composite build when present). Releases build it from
source this way: the release workflow clones it at the `v` tag of its version in `libs.versions.toml`, so a release
never waits on Maven Central.

Kotlin 2.5, JVM toolchain 17. Versions live in `gradle/libs.versions.toml`.

### server (`server/src/main/kotlin/nzbcast/server`)

- `Main.kt`: Koin module and routing. `/health` returns `unconfigured` when required settings are missing. `/` opens
  the settings page. At startup it mounts every `NzbWrapper` that `java.util.ServiceLoader` finds on the classpath
  or in a jar in the `wrappers` folder beside the library (`Wrappers.kt`), handing each a `ServerCore`, which
  implements `NzbCore` over the services below.
- `Settings.kt`: all configuration comes from environment variables, read once at startup. The systemd unit loads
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
- `jvmMain`: `NzbWrapper` (a name and `Route.install(core)`), `NzbCore` (what the server does for a frontend:
  trending, search, details, episodes, progress, My List, play, probe, stream paths) and `ProbedMedia`. A wrapper lists
  its class in `META-INF/services/nzbcast.api.NzbWrapper`. The server installs JSON content negotiation and
  WebSockets before it mounts wrappers.

### deploy

- `deploy/nzbcast-server.service`: user unit for the server, as on the TV box, where `deploy.sh` installs it.
- `deploy/nzbcast-port80.service`: an nftables redirect from port 80 to the server, so the browser address needs no
  port.
- `install.sh` (repo root, attached to each release): installs or updates the server from the latest release's
  archives, as root: system user `nzbcast`, `/opt/nzbcast`, `deploy/nzbcast.service`, settings in `/etc/nzbcast`,
  the library in `/var/lib/nzbcast`, and the `nzbcast` host name with Avahi, so the server is at
  http://nzbcast.local. `--server-only` is still accepted and does nothing. It refuses a TV box (user `kiosk`).
- `uninstall.sh` (repo root, attached to each release): undoes `install.sh`, keeping settings and the library unless
  given `--purge`. Packages and the host name stay.
- `deploy.sh`: development builds of the server to the TV box, as user `kiosk`'s user unit.

## Commands

```bash
./gradlew :server:test                  # server tests (sources, catalog, library)
./gradlew :server:run                   # run the server locally; set the env vars from Settings.kt first
./gradlew :api:compileKotlinWasmJs      # check that the models still compile for the browser app
./gradlew deploy [-Phost=user@host]     # build, then deploy.sh: copy to the box (default kiosk@192.168.4.141)
./deploy.sh [user@host]                 # the same without Gradle in front
git tag vX.Y.Z && git push origin vX.Y.Z  # GitHub release: archives and install.sh (.github/workflows/release.yml)
```

## Gotchas

- `api` keeps its wasm target although nothing here uses it: the browser app in the nzbcast-tv repo compiles it.
- A wrapper is installed by copying its jar into the `wrappers` folder beside the library
  (`~/.local/share/nzbcast/wrappers`, or `/var/lib/nzbcast/wrappers` with `install.sh`) and restarting the server.
  The jar holds only the wrapper's own classes: the server provides `api`, Ktor (with WebSockets) and
  kotlinx.serialization, so it keeps those dependencies even where it does not use them itself.
- A missing wrapper, or a missing folder, is simply not mounted; nothing fails. The log says
  `Mounting wrapper <name>` for each one found.
- Secrets (`TMDB_READ_TOKEN`, indexer and Usenet credentials) live only in `server.env` on the box.
  Never commit them.

## Conventions

- Commit messages are one plain sentence describing the user-visible effect ("Skip releases tagged FR when another
  language is wanted"). One topic per commit.
- One top-level type per file.
