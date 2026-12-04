#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
destination=$(mktemp -d "$HOME/faculty-backup-$(date +%F)-XXXXXXXX")
dc=(docker compose -f compose.yaml -f compose.live.yaml)
# Pause registrations to keep the database dump and photo archive in sync.
trap '"${dc[@]}" start web >&2' EXIT
"${dc[@]}" stop web
"${dc[@]}" exec -T db pg_dump -U faculty -d faculty -Fc > "$destination/faculty.dump"
"${dc[@]}" run --rm --no-deps -T --entrypoint tar web -C /var/data/photos -czf - . > "$destination/photos.tar.gz"
"${dc[@]}" exec -T db pg_restore --list < "$destination/faculty.dump" >/dev/null
tar -tzf "$destination/photos.tar.gz" >/dev/null
printf 'Backup complete. Copy this private folder off the VM: %s\n' "$destination"
