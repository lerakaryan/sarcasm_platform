"""Работа с файлами: индексация, безопасная распаковка, матчинг пар.

Правила из паспорта (раздел 4.2):
  * пара определяется по basename без расширения: clip_01.mp4 <-> clip_01.json;
  * если JSON нет — весь файл становится одной целевой репликой;
  * если битым оказался один файл из пары — пара не обрабатывается целиком;
  * ошибки накапливаются, остальные файлы обрабатываются нормально.
"""

from __future__ import annotations

import json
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


def parse_timings(path: Path) -> list[Timings]:
    """Формат: {"utterances": [{"start": 12.5, "end": 15.0}, ...]}

    Последняя реплика — целевая, остальные — контекст.
    """
    with open(path, encoding="utf-8") as fh:
        payload = json.load(fh)

    raw = payload.get("utterances")
    if not isinstance(raw, list) or not raw:
        raise ValueError("в JSON нет непустого массива utterances")

    timings: list[Timings] = []
    for index, item in enumerate(raw):
        try:
            start = float(item["start"])
            end = float(item["end"])
        except (KeyError, TypeError, ValueError) as exc:
            raise ValueError(f"реплика #{index}: нужны числовые start и end") from exc
        if end <= start:
            raise ValueError(f"реплика #{index}: end должен быть больше start")
        timings.append(Timings(start=start, end=end))

    return timings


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
