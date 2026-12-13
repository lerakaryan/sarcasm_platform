# Архитектура

```
+-------------------------------------------------------------+
|                      Angular Web Client                     |
|  - Аудиоплеер реплик (контекст + пауза 1.2 с + цель)        |
|  - Ввод Email -> токен асессора / Админ-панель (JWT)        |
+------------------------------+------------------------------+
                               | HTTP / REST
                               v
+-------------------------------------------------------------+
|               Spring Cloud Gateway (Port: 8080)             |
|  - Маршрутизация на основе Eureka Discovery                 |
|  - JWT Filter для /api/admin/** (ADMIN) и /api/assessment/**|
+------------------------------+------------------------------+
                               |
            +------------------+------------------+
            | (Internal REST)                     | (Internal REST)
            v                                     v
+-------------------------------+   +-----------------------------+
| Core Service (Java 21/Spring) |   | Media Worker (Python/FastAPI)|
| - Управление пользователями   |   | - FFmpeg нарезка            |
| - Батчи задач и валидация     |   | - Распаковка ZIP-архивов    |
| - Расчет рейтинга сарказма    |   | - REST callback в JVM       |
+-------+---------------+-------+   +--------------+--------------+
        |               |                          |
        | SQL           | Cache                    | AMQP
        v               v                          v
+---------------+ +-------------+          +---------------+
|  PostgreSQL   | |    Redis    |          |   RabbitMQ    |
+---------------+ +-------------+          +---------------+
        ^                                          ^
        |                  MinIO S3                |
        +------------------------------------------+
```

## Поток загрузки

1. Админ кладёт файл/ZIP в `raw-uploads` (MinIO) и публикует задачу в `media.cut`.
2. Воркер скачивает объект, распаковывает ZIP (с защитой от zip-slip),
   сопоставляет пары `basename(media) == basename(json)`.
3. FFmpeg режет на mp3 16 кГц моно, выгружает в `audio-segments`.
4. Воркер делает POST `/internal/fragments/ready` в core-service — фрагмент получает статус `READY`.

## Поток разметки

1. Асессор вводит email → `POST /api/auth/assessor-token` (rate-limit 10/мин на IP).
2. `GET /api/assessment/session?size=10` — core собирает батч:
   первая сессия — 2 gold-standard + целевые из пула.
3. Клиент играет цепочку: контекст → пауза 1.2 с → цель.
4. `POST /api/assessment/annotations` — атомарный `UPDATE` пересчитывает `weighted_score` за O(1).

## Ключевые индексы

- `idx_fragments_pool` — partial index по `annotations_count`
  `WHERE status = 'READY' AND is_gold_standard = FALSE`.
- `uq_annotation_user_fragment` — один асессор = одна оценка фрагмента.
- `uq_utterance_order` — уникальный порядок реплик внутри фрагмента.
