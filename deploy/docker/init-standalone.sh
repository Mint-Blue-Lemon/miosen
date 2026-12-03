#!/bin/sh
set -eu
umask 077

backend=/credentials/backend
app=$backend/credentials

random_secret() {
    file=$1
    owner=$2
    if [ ! -e "$file" ]; then
        head -c 32 /dev/urandom | base64 | tr -d '\n' > "$file.tmp"
        test "$(wc -c < "$file.tmp")" -eq 44
        chown "$owner" "$file.tmp"
        mv "$file.tmp" "$file"
    fi
    test -s "$file"
}

share_secret() {
    if [ ! -e "$2" ]; then
        cp "$1" "$2.tmp"
        mv "$2.tmp" "$2"
    fi
    cmp -s "$1" "$2" || {
        printf 'Credential volumes do not match. Restore them together: %s\n' "$2" >&2
        exit 1
    }
}

case ${1:-init} in
    init)
        install -d -m 0755 "$app"
        random_secret "$app/CORE_DB_PASSWORD" 10001:10001
        random_secret "$app/CORE_REDIS_PASSWORD" 10001:10001
        random_secret "$app/CORE_JWT_SECRET" 10001:10001
        random_secret "$app/CORE_NOTIFY_MASTER_KEY" 10001:10001
        random_secret /credentials/mysql/root-password 0:0
        share_secret "$app/CORE_DB_PASSWORD" /credentials/mysql/password
        share_secret "$app/CORE_REDIS_PASSWORD" /credentials/redis/password
        if [ ! -f "$backend/.admin-issued" ]; then
            random_secret "$app/CORE_ADMIN_PASSWORD" 10001:10001
            touch "$backend/.admin-issued"
        fi
        ;;
    retire-admin)
        test -f "$backend/.admin-issued"
        rm -f "$app/CORE_ADMIN_PASSWORD"
        ;;
    *) printf 'Expected init or retire-admin.\n' >&2; exit 2 ;;
esac
