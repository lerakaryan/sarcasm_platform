"""MinIO: скачивание исходников и выгрузка нарезанных сегментов."""

from __future__ import annotations

from pathlib import Path

from minio import Minio

from app.config import settings

_client = Minio(
    settings.minio_endpoint,
    access_key=settings.minio_access_key,
    secret_key=settings.minio_secret_key,
    secure=settings.minio_secure,
)


def ensure_buckets() -> None:
    for bucket in (settings.raw_bucket, settings.segments_bucket):
        if not _client.bucket_exists(bucket):
            _client.make_bucket(bucket)


def download(object_key: str, destination: Path) -> Path:
    destination.parent.mkdir(parents=True, exist_ok=True)
    _client.fget_object(settings.raw_bucket, object_key, str(destination))
    return destination


def upload(local_path: Path, object_key: str) -> str:
    _client.fput_object(
        settings.segments_bucket,
        object_key,
        str(local_path),
        content_type="audio/mpeg",
    )
    return object_key
