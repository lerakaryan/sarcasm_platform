from app import pipeline


def test_pairs_media_with_json_by_basename():
    files = [pipeline.Path("clip_01.mp4"), pipeline.Path("clip_01.json"), pipeline.Path("clip_02.mp3")]
    pairs, errors = pipeline.build_pairs(files)

    assert errors == []
    assert [p.basename for p in pairs] == ["clip_01", "clip_02"]
    assert pairs[0].timings is not None
    assert pairs[1].timings is None  # без JSON — одна целевая реплика


def test_json_without_media_is_reported_and_skipped():
    files = [pipeline.Path("orphan.json")]
    pairs, errors = pipeline.build_pairs(files)

    assert pairs == []
    assert len(errors) == 1
    assert "нет медиафайла" in errors[0].reason


def test_unsupported_extension_is_reported():
    files = [pipeline.Path("notes.txt")]
    pairs, errors = pipeline.build_pairs(files)

    assert pairs == []
    assert "неподдерживаемый тип" in errors[0].reason


def test_order_indexes_last_utterance_is_target():
    assert pipeline.assign_order_indexes(3, 2) == [-2, -1, 0]
    assert pipeline.assign_order_indexes(1, 2) == [0]
