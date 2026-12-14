# NzbCast

Streams movies and TV from Usenet without downloading them first. This repo is the server: it finds releases and
streams them, and hosts the frontends that browse and play them as wrappers.

- **Server** (`server`): a Ktor server on port 8700. It searches your Newznab indexers, ranks the releases and streams
  the best one from your Usenet provider. It tries several releases at once and moves on when one is dead. Titles,
  artwork and recommendations come from TMDB (The Movie Database).
- **API** (`api`): what a frontend builds against: the data the server sends, and the wrapper contract. The server
  loads every wrapper it finds when it starts.
- **Wrappers**: frontends that live in their own repos and build against `api`. The first is Jellyfin's API, in the
  nzbcast-jellyfin repo: Swiftfin browses and plays through the server at http://nzbcast.local/jellyfin. A wrapper
  is installed by copying its jar into the server's `wrappers` folder (see below) and restarting the server.
- **Settings page**: a form at http://nzbcast.local/settings for the keys and accounts below.

The TV app and the browser app live in the nzbcast-tv repo. It and nzbcast-jellyfin are checked out beside this
one and take `api` from this checkout. Streaming from Usenet is the
[usenet-kotlin](https://github.com/carterhudson/usenet-kotlin) library.

## Requirements

- A Usenet provider and a Newznab indexer (an API URL and key). More indexers, and block accounts on other
  providers, are optional.
- A TMDB API read access token. An OMDb (Open Movie Database) key is optional and adds Rotten Tomatoes scores.
- A PC running Ubuntu, anywhere on your network. The installer installs everything else.
- To build it yourself: JDK 17 or newer.

## Install

1. Install Ubuntu.
2. Run:

   ```bash
   curl -fsSL https://github.com/carterhudson/nzbcast-server/releases/latest/download/install.sh | sudo bash
   ```

   It installs the server as a system service and names the machine `nzbcast` on your network (set
   `NZBCAST_HOSTNAME` for another name), so the server is at http://nzbcast.local.

   Run it again to update. Settings, watch progress and My List are kept. To remove NzbCast, run `uninstall.sh`
   from the same release; `--purge` also deletes settings and the library.
3. Fill in the settings at http://nzbcast.local/settings.

The settings form writes `/etc/nzbcast/server.env` (`~/.config/nzbcast/server.env` when the server runs as a user,
as on a TV box or a computer). You can also edit it by hand:

```bash
TMDB_READ_TOKEN=...
NEWZNAB_URL=https://indexer.example/api
NEWZNAB_API_KEY=...
NEWZNAB_2_URL=...          # optional, more indexers searched together with the first; also _API_KEY.
                           # Number more of them _3, _4 and so on.
USENET_HOST=news.example.com
USENET_PORT=563            # optional, default 563
USENET_USER=...
USENET_PASS=...
USENET_CONNECTIONS=20      # optional, default 20
USENET_BLOCK_1_HOST=...    # optional block account, asked for articles the provider is missing; also _PORT,
                           # _USER, _PASS and _CONNECTIONS. Number more of them _2, _3 and so on.
OMDB_API_KEY=...           # optional
NZBCAST_LANGUAGE=en        # optional, preferred audio language
```

Watch progress, My List and failed releases are stored in `/var/lib/nzbcast/library.db`
(`~/.local/share/nzbcast/library.db` when the server runs as a user). Wrapper jars go in `wrappers` in the same
folder; restart the server after adding one (`sudo systemctl restart nzbcast`).

## Run on a computer

```bash
./gradlew :server:run      # set the variables above in the environment first
```

## Documentation

The [wiki](https://github.com/carterhudson/nzbcast-server/wiki) covers the architecture, release selection and the
decisions behind them. [AGENTS.md](AGENTS.md) maps the code.

## AI disclosure

Anthropic's Claude was used for various tasks on this project, including writing and reviewing code, tests and
documentation. All changes were directed and reviewed by the author.
