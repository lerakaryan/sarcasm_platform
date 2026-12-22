# sarcasm-platform

Скелет распределённой платформы краудсорсинговой верификации саркастических реплик.
Курсовая по дисциплине «Разработка высоконагруженных приложений» (РВП).

## Состав

| Модуль | Стек | Порт | Где открывать |
|---|---|---|---|
| `discovery/` | Spring Cloud Netflix Eureka Server | 8761 | IntelliJ |
| `gateway/` | Spring Cloud Gateway (WebFlux) | 8080 | IntelliJ |
| `core-service/` | Spring Boot + JPA + Security + Redis + AMQP | 8081 | IntelliJ |
| `media-worker/` | Python 3.13 + FastAPI + aio-pika + FFmpeg | 8090 | VS Code |
| `web-client/` | Angular 22 (standalone, zoneless) | 4200 | VS Code |
| `infra/` | docker-compose: PG, Redis, RabbitMQ, MinIO | — | VS Code |

## Версии (зафиксированы в декабре 2026)

- JDK **21** (Temurin), Spring Boot **4.2.0**, Spring Cloud **2026.0.0**
- Python **3.13**, Node **24 LTS**, Angular **22**
- PostgreSQL **18**, Redis **8**, RabbitMQ **4**, MinIO latest

Обоснование выбора и список грабель — `docs/decisions.md`.

## Быстрый старт

### 1. Инфраструктура

```bash
cd infra
cp .env.example .env
docker compose up -d
docker compose ps          # все healthy, minio-init завершился с exit 0
```
minio-init закомментировала, далее в коде будут созданы бакеты, а блок init удален. 

Поднимаются: `postgres:18-alpine` (5432), `redis:8-alpine` (6379),
`rabbitmq:4-management` (5672 + UI 15672), `minio` (9000 API / 9001 консоль),
~~`minio-init` (создаёт бакеты `raw-uploads`, `audio-segments`)~~, `eureka` (8761).

### 2. Java-сервисы (IntelliJ)

Импортировать корневой `pom.xml` как Maven-проект — IntelliJ подхватит три модуля.
Запускать по порядку:

~~1. `DiscoveryApplication`~~ → http://localhost:8761 уже запущен на докере. 
Если понадобится менять код или дебажить сам discovery: Остановить контейнер (docker compose stop eureka) и запустить DiscoveryApplication из IntelliJ.
2. `CoreServiceApplication` → Flyway накатит `202612151700__init.sql`
3. `GatewayApplication` → http://localhost:8080

### 3. Python-воркер (VS Code)

```bash
cd media-worker
python -m venv .venv && source .venv/bin/activate # команда для линукса, для винды следующая строка
python -m venv .venv 
.\.venv\Scripts\Activate.ps1
pip install -e ".[dev]"
cp .env.example .env
uvicorn app.main:app --reload --port 8090
```

FFmpeg должен быть в `PATH` (локально) — в Docker он ставится в образ.

### 4. Веб-клиент (VS Code)

```bash
cd web-client
npm install
npm start          # ng serve с proxy.conf.json на gateway :8080
```

http://localhost:4200 — `/assess` (асессор) и `/admin` (админ).

## Проверка, что всё живо

```bash
curl http://localhost:8761/eureka/apps          # реестр
curl http://localhost:8080/actuator/health      # gateway
curl http://localhost:8081/actuator/health      # core
curl http://localhost:8090/health               # worker
curl -X POST http://localhost:8080/api/auth/assessor-token \
     -H 'Content-Type: application/json' -d '{"email":"test@example.com"}'
```

## Что уже реализовано в скелете

- ER-схема миграциями Flyway (включая partial index под выборку пула)
- JPA-сущности и репозитории по всем пяти таблицам
- Атомарный инкрементальный скоринг `O(1)` одним `UPDATE` (без read-modify-write)
- Выдача JWT асессору по email с rate-limit 10/мин на IP (Redis)
- Сборщик сессии: подмешивание 2 gold-standard при первой сессии, пул по `annotations_count ASC`
- Presigned URL MinIO для аудиореплик
- Gateway с маршрутизацией через Eureka и проверкой ролей
- Python-воркер: распаковка ZIP с защитой от zip-slip, матчинг `basename(media) == basename(json)`,
  нарезка FFmpeg, выгрузка в MinIO, REST-callback в core
- Angular: страницы `/assess` и `/admin`, плеер цепочки с паузой 1.2 с перед целевой репликой

## Что осталось на дни 6–7

- Реальная загрузка файлов из админки (сейчас в `AdminController` — заглушка с TODO)
- Заполнение `gold-standard/` реальными mp3 (сейчас сиды ссылаются на несуществующие ключи)
- Тесты Testcontainers на скоринг и на пайплайн нарезки. При первичном запуске тестовые зависимости были закомментированы, чтобы запуск успешно отработал. Будут раскомментированы по мере надобности 
- Dockerfile'ы gateway/core в профиле `app` compose-файла
