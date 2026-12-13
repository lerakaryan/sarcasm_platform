-- V2: эталонные фрагменты для онбординга (20–30 штук в проде).
-- Аудио должно лежать в бакете audio-segments по префиксу gold-standard/.
-- TODO: заменить заглушки реальными mp3 и расширить набор до 20–30.

DO $$
DECLARE
    src_id BIGINT;
    frag_id BIGINT;
BEGIN
    INSERT INTO content_sources (title, source_type, description)
    VALUES ('Gold Standard', 'GOLD', 'Эталонные фрагменты для валидации асессоров')
    ON CONFLICT (title) DO UPDATE SET description = EXCLUDED.description
    RETURNING id INTO src_id;

    -- 1) сарказм присутствует (gold_label = true)
    INSERT INTO dialogue_fragments (source_id, status, is_gold_standard, gold_label)
    VALUES (src_id, 'READY', TRUE, TRUE)
    RETURNING id INTO frag_id;

    INSERT INTO utterances (fragment_id, order_index, audio_minio_url, is_target)
    VALUES (frag_id, -1, 'gold-standard/gold-01-ctx.mp3', FALSE),
           (frag_id,  0, 'gold-standard/gold-01-target.mp3', TRUE);

    -- 2) сарказма нет (gold_label = false)
    INSERT INTO dialogue_fragments (source_id, status, is_gold_standard, gold_label)
    VALUES (src_id, 'READY', TRUE, FALSE)
    RETURNING id INTO frag_id;

    INSERT INTO utterances (fragment_id, order_index, audio_minio_url, is_target)
    VALUES (frag_id, -1, 'gold-standard/gold-02-ctx.mp3', FALSE),
           (frag_id,  0, 'gold-standard/gold-02-target.mp3', TRUE);

    -- 3) сарказм присутствует, контекст из двух реплик
    INSERT INTO dialogue_fragments (source_id, status, is_gold_standard, gold_label)
    VALUES (src_id, 'READY', TRUE, TRUE)
    RETURNING id INTO frag_id;

    INSERT INTO utterances (fragment_id, order_index, audio_minio_url, is_target)
    VALUES (frag_id, -2, 'gold-standard/gold-03-ctx2.mp3', FALSE),
           (frag_id, -1, 'gold-standard/gold-03-ctx1.mp3', FALSE),
           (frag_id,  0, 'gold-standard/gold-03-target.mp3', TRUE);
END $$;
