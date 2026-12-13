#!/usr/bin/env bash
# Kotler: запуск демо одной командой.
# Поднимает Postgres + API в Docker и открывает публичную ссылку через Cloudflare Tunnel.
# Ссылка работает, пока открыт этот терминал и компьютер не спит. Остановить: Ctrl+C.
set -euo pipefail
cd "$(dirname "$0")"

PORT="${SERVER_PORT:-8080}"

need() {
  command -v "$1" >/dev/null 2>&1 || { echo "Не найден $1. $2"; exit 1; }
}

need docker "Установите Docker Desktop: https://www.docker.com/products/docker-desktop/"
docker info >/dev/null 2>&1 || { echo "Docker не запущен — откройте Docker Desktop и повторите."; exit 1; }
if ! command -v cloudflared >/dev/null 2>&1; then
  if command -v brew >/dev/null 2>&1; then
    echo "Ставлю cloudflared через Homebrew..."
    brew install cloudflared
  else
    echo "Не найден cloudflared: https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/"
    exit 1
  fi
fi

# .env: создаём, если нет; заглушки и пустые секреты всегда заменяем случайными
# (иначе публичная ссылка будет с известным ключом подписи JWT)
umask 077
[[ -f .env ]] || { cp .env.example .env; echo "Создан .env."; }

set_env() { # set_env KEY VALUE — без sed, значение не попадает в аргументы процессов
  KEY="$1" VAL="$2" python3 - <<'PY'
import os
k, v = os.environ["KEY"], os.environ["VAL"]
lines = open(".env").read().splitlines()
out, done = [], False
for l in lines:
    if l.startswith(k + "="):
        out.append(f"{k}={v}"); done = True
    else:
        out.append(l)
if not done:
    out.append(f"{k}={v}")
open(".env", "w").write("\n".join(out) + "\n")
PY
}
get_env() { grep -E "^$1=" .env | head -1 | cut -d= -f2- || true; }

for k in POSTGRES_PASSWORD TOKEN_SIGNING_KEY JWT_SECRET; do
  v="$(get_env "$k")"
  if [[ -z "$v" || "$v" == change-me* ]]; then
    if [[ "$k" == TOKEN_SIGNING_KEY ]]; then set_env "$k" "$(openssl rand -base64 32)"; else set_env "$k" "$(openssl rand -hex 16)"; fi
    echo "Сгенерирован $k."
  fi
done

# Ключ DeepSeek — без него сайт работает, но AI-чат не отвечает
if [[ -z "$(get_env DEEPSEEK_API_KEY)" ]]; then
  echo
  echo "Нужен ключ DeepSeek (https://platform.deepseek.com → API keys)."
  read -r -s -p "Вставьте ключ и нажмите Enter (или просто Enter, чтобы пропустить): " key || key=""
  echo
  if [[ -n "$key" ]]; then
    set_env DEEPSEEK_API_KEY "$key"
    echo "Ключ сохранён в .env."
  else
    echo "Без ключа: регистрация и интерфейс работают, ответы AI — нет."
  fi
fi

echo
echo "Собираю и запускаю Postgres + API (первый раз — несколько минут)..."
docker compose up -d --build

printf "Жду, пока API поднимется"
for _ in $(seq 1 120); do
  if [[ "$(curl -s --max-time 3 -o /dev/null -w '%{http_code}' "http://localhost:${PORT}/")" == "200" ]]; then
    echo " — готово: http://localhost:${PORT}"
    break
  fi
  printf "."; sleep 2
done
if [[ "$(curl -s --max-time 3 -o /dev/null -w '%{http_code}' "http://localhost:${PORT}/")" != "200" ]]; then
  echo; echo "API не поднялся. Логи: docker compose logs kotler-app"; exit 1
fi

echo
echo "Открываю публичную ссылку. Ищите строку https://....trycloudflare.com ниже."
echo "Не закрывайте это окно во время показа. Остановить: Ctrl+C (Docker останется работать;"
echo "полностью выключить: docker compose down)."
echo
exec cloudflared tunnel --url "http://localhost:${PORT}"
