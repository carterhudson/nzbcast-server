#!/bin/bash
# Build the server and copy it to the box. Usage: ./deploy.sh [user@host]
set -euo pipefail
HOST=${1:-kiosk@192.168.4.141}
cd "$(dirname "$0")"
# `./gradlew deploy` builds first and sets SKIP_BUILD, so Gradle is not started again from inside itself.
[ -n "${SKIP_BUILD:-}" ] || ./gradlew -q :server:installDist
# One-time move from the project's old name, SlothStream: keeps settings, watch progress and My List. Delete this
# block once no box has a ~/slothstream folder.
ssh "$HOST" 'bash -s' <<'MIGRATE'
set -e
[ -d slothstream ] || exit 0
tar czf "slothstream-backup-$(date +%s).tgz" .config/slothstream .local/share/slothstream
systemctl --user disable --now slothstream-server 2>/dev/null || true
rm -f .config/systemd/user/slothstream-server.service
[ -e nzbcast ] || mv slothstream nzbcast
[ -e .config/nzbcast ] || mv .config/slothstream .config/nzbcast
[ -e .local/share/nzbcast ] || mv .local/share/slothstream .local/share/nzbcast
sed -i 's/^SLOTHSTREAM_/NZBCAST_/' .config/nzbcast/server.env
MIGRATE
ssh "$HOST" 'mkdir -p nzbcast'
rsync -a --delete server/build/install/server/ "$HOST:nzbcast/server/"
rsync -a deploy/nzbcast-server.service "$HOST:.config/systemd/user/"
ssh "$HOST" 'systemctl --user daemon-reload && systemctl --user enable -q nzbcast-server && systemctl --user restart nzbcast-server'
