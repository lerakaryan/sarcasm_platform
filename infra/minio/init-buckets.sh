#!/bin/sh
# Инициализация бакетов MinIO. Запускается один раз контейнером minio-init.
set -eu

ALIAS=local
URL=http://minio:9000

until mc alias set "$ALIAS" "$URL" "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null 2>&1; do
  echo "Ждём MinIO..."
  sleep 2
done

echo "MinIO доступен, создаём бакеты"
mc mb --ignore-existing "$ALIAS/raw-uploads"
mc mb --ignore-existing "$ALIAS/audio-segments"

# Бакеты приватные: аудио раздаётся только через presigned URL,
# сгенерированные core-service. Публичный доступ не нужен.
mc anonymous set none "$ALIAS/raw-uploads" || true
mc anonymous set none "$ALIAS/audio-segments" || true

echo "Готово:"
mc ls "$ALIAS"
