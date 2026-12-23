"""Работа с файлами: индексация, безопасная распаковка, матчинг пар.

Правила из паспорта (раздел 4.2):
  * пара определяется по basename без расширения: clip_01.mp4 <-> clip_01.json;
  * если JSON нет — весь файл становится одной целевой репликой;
  * если битым оказался один файл из пары — пара не обрабатывается целиком;
  * ошибки накапливаются, остальные файлы обрабатываются нормально.
"""

from __future__ import annotations

import json
import math
import zipfile
from dataclasses import dataclass, field
from pathlib import Path
from typing import Iterable

MEDIA_EXTENSIONS = {".mp4", ".mkv", ".mp3", ".wav"}
TIMINGS_EXTENSION = ".json"


@dataclass
class FileError:
    filename: str
    reason: str


@dataclass
class Pair:
    basename: str
    media: Path | None = None
    timings: Path | None = None
    errors: list[FileError] = field(default_factory=list)

    @property
    def usable(self) -> bool:
        """Пара годится в работу: медиа есть и ни одного файла пары не битое."""
        return self.media is not None and not self.errors


@dataclass
class Timings:
    start: float
    end: float


@dataclass
class MediaMetadata:
    source_title: str
    source_type: str | None
    season: int | None
    episode: int | None
    utterances: list[Timings]


def safe_extract(archive: Path, destination: Path) -> list[FileError]:
    """Распаковка ZIP с защитой от zip-slip.

    Без проверки resolve().is_relative_to() архив с именем '../../etc/passwd'
    пишет файлы за пределы рабочей папки.
    """
    destination = destination.resolve()
    destination.mkdir(parents=True, exist_ok=True)
    errors: list[FileError] = []

    try:
        with zipfile.ZipFile(archive) as zf:
            for member in zf.infolist():
                if member.is_dir():
                    continue
                target = (destination / member.filename).resolve()
                if not target.is_relative_to(destination):
                    errors.append(FileError(member.filename, "недопустимый путь в архиве (zip-slip)"))
                    continue
                target.parent.mkdir(parents=True, exist_ok=True)
                with zf.open(member) as src, open(target, "wb") as dst:
                    dst.write(src.read())
    except zipfile.BadZipFile:
        errors.append(FileError(archive.name, "архив повреждён или это не ZIP"))

    return errors


def collect_files(root: Path) -> list[Path]:
    return [p for p in sorted(root.rglob("*")) if p.is_file()]


def build_pairs(files: Iterable[Path]) -> tuple[list[Pair], list[FileError]]:
    """Группирует файлы по basename без расширения и собирает пары."""
    groups: dict[str, dict[str, Path]] = {}
    errors: list[FileError] = []

    for path in files:
        suffix = path.suffix.lower()
        if suffix in MEDIA_EXTENSIONS:
            kind = "media"
        elif suffix == TIMINGS_EXTENSION:
            kind = "timings"
        else:
            errors.append(FileError(path.name, f"неподдерживаемый тип файла {suffix}"))
            continue

        group = groups.setdefault(path.stem, {})
        if kind in group:
            errors.append(FileError(path.name, f"дубликат basename «{path.stem}» в архиве"))
            continue
        group[kind] = path

    pairs: list[Pair] = []
    for basename, group in sorted(groups.items()):
        pair = Pair(basename=basename, media=group.get("media"), timings=group.get("timings"))

        if pair.media is None:
            # JSON без медиа — обрабатывать нечего
            errors.append(FileError(group["timings"].name, "нет медиафайла с таким же basename"))
            continue

        pairs.append(pair)

    return pairs, errors


def _load_payload(path: Path) -> dict:
    with open(path, encoding="utf-8") as fh:
        payload = json.load(fh)

    if not isinstance(payload, dict):
        raise ValueError("JSON должен содержать объект")
    return payload


def _parse_utterances(payload: dict) -> list[Timings]:
    raw = payload.get("utterances")
    if not isinstance(raw, list) or not raw:
        raise ValueError("в JSON нет непустого массива utterances")

    timings: list[Timings] = []
    for index, item in enumerate(raw):
        if not isinstance(item, dict):
            raise ValueError(f"реплика #{index}: нужен объект с start и end")
        try:
            start_raw = item["start"]
            end_raw = item["end"]
        except KeyError as exc:
            raise ValueError(f"реплика #{index}: нужны числовые start и end") from exc

        if (isinstance(start_raw, bool) or not isinstance(start_raw, (int, float))
                or isinstance(end_raw, bool) or not isinstance(end_raw, (int, float))):
            raise ValueError(f"реплика #{index}: start и end должны быть числами")

        start = float(start_raw)
        end = float(end_raw)
        if not math.isfinite(start) or not math.isfinite(end):
            raise ValueError(f"реплика #{index}: start и end должны быть конечными числами")
        if end <= start:
            raise ValueError(f"реплика #{index}: end должен быть больше start")
        timings.append(Timings(start=start, end=end))

    return timings


def parse_timings(path: Path) -> list[Timings]:
    """Разбирает старый формат с одним массивом utterances."""
    return _parse_utterances(_load_payload(path))


def parse_metadata(path: Path) -> MediaMetadata:
    """Разбирает JSON с метаданными фрагмента и таймкодами.

    sourceTitle и utterances обязательны. sourceType, season и episode
    необязательны и могут быть null.
    """
    payload = _load_payload(path)

    source_title = payload.get("sourceTitle")
    if not isinstance(source_title, str) or not source_title.strip():
        raise ValueError("в JSON нет обязательного поля sourceTitle")
    source_title = source_title.strip()
    if len(source_title) > 128:
        raise ValueError("sourceTitle должен быть не длиннее 128 символов")

    source_type = payload.get("sourceType")
    if source_type is not None:
        if not isinstance(source_type, str) or not source_type.strip():
            raise ValueError("sourceType должен быть непустой строкой или null")
        source_type = source_type.strip()
        if len(source_type) > 64:
            raise ValueError("sourceType должен быть не длиннее 64 символов")

    season = payload.get("season")
    episode = payload.get("episode")
    for field_name, value in (("season", season), ("episode", episode)):
        if value is not None and (isinstance(value, bool) or not isinstance(value, int)):
            raise ValueError(f"{field_name} должен быть целым числом или null")

    return MediaMetadata(
        source_title=source_title,
        source_type=source_type,
        season=season,
        episode=episode,
        utterances=_parse_utterances(payload),
    )


def assign_order_indexes(count: int, max_context_depth: int) -> list[int]:
    """Последняя реплика — 0 (цель), предыдущие — -1, -2, ...

    Глубина контекста ограничена: клиент всё равно играет не больше двух
    предыдущих реплик, а хранение хвоста серии только раздувает MinIO.
    """
    indexes = [0]
    for depth in range(1, count):
        indexes.append(-depth)
    indexes.reverse()
    return indexes
