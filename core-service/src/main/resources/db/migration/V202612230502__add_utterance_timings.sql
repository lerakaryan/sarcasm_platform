ALTER TABLE utterances
    ADD COLUMN start_time DOUBLE PRECISION NOT NULL,
    ADD COLUMN end_time DOUBLE PRECISION NOT NULL;

ALTER TABLE utterances
    ADD CONSTRAINT ck_utterance_timing CHECK (end_time > start_time);
