# Решения по версиям и известные грабли

Зафиксировано в декабре 2026. Пересматривать при каждом обновлении мажора.

## Матрица версий

| Слой | Версия | Почему именно так |
|---|---|---|
| JDK | 21 (Temurin) | Boot 4.2 держит 17–27; 21 — без переучивания |
| Spring Boot | 4.2.0 | 3.5 EOL с июня 2026, 4.0 умирает 31.12.2026 |
| Spring Cloud | 2026.0.0 (Paddington) | единственный трейн под Boot 4.2 |
| Python | 3.13 | wheels для minio/aio-pika стабильнее, чем на 3.14 |
| Node | 24 LTS | Node 20 EOL с апреля 2026 |
| Angular | 22 | текущий мажор, zoneless по умолчанию |
| PostgreSQL | 18 | текущая мажорная |
| Redis | 8 | |
| RabbitMQ | 4 | |

## Грабли

### 1. RabbitMQ-стартер переименован в Boot 4

`spring-boot-starter-amqp` — это теперь **AMQP 1.0** (Qpid ProtonJ2).
Классический AMQP 0.9.1 переехал в `spring-boot-starter-rabbitmq`.
Python-воркер на `aio-pika` умеет только 0.9.1 — значит на Java строго
`starter-rabbitmq`, иначе воркер просто не увидит очередь (без внятной ошибки).

### 2. `spring-boot-starter-web` → `spring-boot-starter-webmvc`

Старое имя deprecated. Половина туториалов ещё на старом.

### 3. Flyway без `flyway-database-postgresql`

Падает с `Unsupported Database: PostgreSQL 18`. Одна строка в pom, но ищется долго.

### 4. Presigned URL и MinIO в Docker

SDK подписывает ссылку под тот host, который видит сам. В контейнере это
`http://minio:9000` — браузер такой адрес не резолвит, ссылки «мертвые».
Лечится `MINIO_SERVER_URL=http://localhost:9000` в compose.

### 5. Инкрементальный скоринг нельзя делать read-modify-write

`entity.setTotalWeight(entity.getTotalWeight() + w)` под нагрузкой теряет обновления.
Нужен один атомарный `UPDATE` — см. `DialogueFragmentRepository.applyWeightedScore`.
В PostgreSQL все выражения в `SET` видят старые значения строки, поэтому
`weighted_score` корректно пересчитывается от прежнего `total_weight`.

### 6. Retry/DLQ на RabbitMQ 4

Классическая схема «retry-очередь с per-message TTL» на quorum-очередях
(в 4.x рекомендуются по умолчанию) не работает. Вместо неё `x-delivery-limit` + DLX —
см. `media-worker/app/consumer.py`.

### 7. ZIP: zip-slip и парность файлов

Распаковка обязана проверять, что итоговый путь не вылезает за корень
(`Path.resolve().is_relative_to()`), иначе это дырка, которую заметят на защите.
Правило «битый файл из пары → пара не обрабатывается целиком» реализовано
двухфазным проходом: сначала индексация по `basename`, потом обработка только полных пар.

### 8. Angular zoneless и аудиоплеер

В 22 новые проекты создаются без zone.js. События `audio.onended` и `setTimeout`
не вызовут change detection — состояние плеера держится на `signal()`,
иначе индикатор перед целевой репликой не переключится.

### 9. Spring Cloud Gateway: свойства переехали

`spring.cloud.gateway.routes` → `spring.cloud.gateway.server.webflux.routes`,
стартер — `spring-cloud-starter-gateway-server-webflux`.
Старый путь молча игнорируется: Gateway стартует, но маршрутов нет.

### 10. postgres:18 сменил PGDATA

В 18-м официальном образе `PGDATA=/var/lib/postgresql/18/docker`, поэтому
том монтируется в `/var/lib/postgresql`, а не в `/var/lib/postgresql/data`.
Со старым путём данные не сохраняются между перезапусками.

## Что сознательно не взято

- **Lombok** — с record-ами и MapStruct не нужен.
- **Kafka** — в задании RabbitMQ.
- **Config Server, Sleuth/Zipkin, Kubernetes** — каждая лишняя сущность минус день из семи.
- **springdoc** — единственный «необязательный», который взят: Swagger-UI закрывает половину вопросов на защите.
