from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    # RabbitMQ
    rabbit_url: str = "amqp://sarcasm:sarcasm@localhost:5672/"
    task_queue: str = "media.cut"
    task_queue_dlq: str = "media.cut.dlq"
    max_attempts: int = 3

    # MinIO
    minio_endpoint: str = "localhost:9000"
    minio_access_key: str = "minioadmin"
    minio_secret_key: str = "minioadmin"
    minio_secure: bool = False
    raw_bucket: str = "raw-uploads"
    segments_bucket: str = "audio-segments"

    # Core service
    core_base_url: str = "http://localhost:8081"
    callback_path: str = "/internal/fragments/ready"

    # Прочее
    work_dir: str = "/tmp/media-worker"
    # Сколько последних реплик контекста сохранять (паспорт: клиент играет до 2)
    max_context_depth: int = 2


settings = Settings()
