-- V1: ER-схема по разделу 2 паспорта.
-- Владелец схемы — Flyway; Hibernate настроен на ddl-auto=validate.

CREATE TABLE content_sources (
    id          BIGSERIAL PRIMARY KEY,
    title       VARCHAR(128) NOT NULL UNIQUE,
    source_type VARCHAR(64),
    description TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(128) NOT NULL UNIQUE,
    password_hash VARCHAR(255),                 -- NULL у асессоров
    role          VARCHAR(32)  NOT NULL DEFAULT 'ASSESSOR',
    is_trusted    BOOLEAN      NOT NULL DEFAULT FALSE,
    is_onboarded  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'ASSESSOR'))
);

CREATE TABLE dialogue_fragments (
    id                BIGSERIAL PRIMARY KEY,
    source_id         BIGINT NOT NULL REFERENCES content_sources (id) ON DELETE CASCADE,
    season            INTEGER,
    episode           INTEGER,
    status            VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    is_gold_standard  BOOLEAN     NOT NULL DEFAULT FALSE,
    gold_label        BOOLEAN,
    annotations_count INTEGER     NOT NULL DEFAULT 0,
    weighted_score    NUMERIC(5, 4) NOT NULL DEFAULT 0,   -- [-1.0000; +1.0000]
    total_weight      NUMERIC(8, 4) NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_fragments_status CHECK (status IN ('PENDING', 'READY', 'FAILED')),
    CONSTRAINT ck_fragments_score  CHECK (weighted_score BETWEEN -1 AND 1)
);

-- Partial index под выборку пула: только то, что реально выдаётся асессорам.
-- RANDOM() индекс не использует, поэтому сортировка идёт по annotations_count ASC,
-- а перемешивание — на стороне приложения (SessionService).
CREATE INDEX idx_fragments_pool
    ON dialogue_fragments (annotations_count)
    WHERE status = 'READY' AND is_gold_standard = FALSE;

CREATE INDEX idx_fragments_gold ON dialogue_fragments (id) WHERE is_gold_standard = TRUE;

CREATE TABLE utterances (
    id              BIGSERIAL PRIMARY KEY,
    fragment_id     BIGINT NOT NULL REFERENCES dialogue_fragments (id) ON DELETE CASCADE,
    order_index     INTEGER NOT NULL,           -- 0 — цель, -1, -2 — контекст
    audio_minio_url VARCHAR(512) NOT NULL,      -- ключ объекта в бакете audio-segments
    is_target       BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_utterance_order UNIQUE (fragment_id, order_index)
);

CREATE INDEX idx_utterances_fragment ON utterances (fragment_id);

CREATE TABLE annotations (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    fragment_id BIGINT NOT NULL REFERENCES dialogue_fragments (id) ON DELETE CASCADE,
    is_sarcasm  BOOLEAN NOT NULL,
    confidence  INTEGER,
    is_valid    BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_annotation_user_fragment UNIQUE (user_id, fragment_id),
    CONSTRAINT ck_confidence CHECK (confidence IS NULL OR confidence BETWEEN 1 AND 5)
);

CREATE INDEX idx_annotations_fragment ON annotations (fragment_id);
CREATE INDEX idx_annotations_user ON annotations (user_id);
