import json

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


def test_parse_metadata_reads_required_and_optional_fields(tmp_path):
    path = tmp_path / "clip.json"
    path.write_text(json.dumps({
        "sourceTitle": "My Show",
        "sourceType": "SERIES",
        "season": 2,
        "episode": 7,
        "utterances": [
            {"start": 12.5, "end": 15},
            {"start": 16, "end": 18.25},
        ],
    }), encoding="utf-8")

    metadata = pipeline.parse_metadata(path)

    assert metadata.source_title == "My Show"
    assert metadata.source_type == "SERIES"
    assert metadata.season == 2
    assert metadata.episode == 7
    assert [(t.start, t.end) for t in metadata.utterances] == [(12.5, 15), (16, 18.25)]


def test_parse_metadata_allows_optional_fields_to_be_omitted(tmp_path):
    path = tmp_path / "clip.json"
    path.write_text(json.dumps({
        "sourceTitle": "Standalone",
        "utterances": [{"start": 0, "end": 4}],
    }), encoding="utf-8")

    metadata = pipeline.parse_metadata(path)

    assert metadata.source_type is None
    assert metadata.season is None
    assert metadata.episode is None


def test_parse_metadata_requires_source_title(tmp_path):
    path = tmp_path / "clip.json"
    path.write_text(json.dumps({
        "utterances": [{"start": 0, "end": 4}],
    }), encoding="utf-8")

    try:
        pipeline.parse_metadata(path)
    except ValueError as exc:
        assert "sourceTitle" in str(exc)
    else:
        raise AssertionError("JSON без sourceTitle должен быть отклонён")
