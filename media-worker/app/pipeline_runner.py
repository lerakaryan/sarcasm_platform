"""Обработка одной задачи из очереди.

Сценарий:
  1. скачать исходник из raw-uploads;
  2. если ZIP — распаковать (с защитой от zip-slip) и разложить на пары;
  3. каждую пару нарезать по таймкодам (или целиком, если JSON нет);
  4. выгрузить сегменты в audio-segments;
  5. отправить метаданные в core-service по REST.
"""

from __future__ import annotations

import shutil
import tempfile
from pathlib import Path

import structlog

from app import media, pipeline, storage
from app.callback import notify_fragment_ready
from app.config import settings

log = structlog.get_logger()

MEDIA_SUFFIXES = pipeline.MEDIA_EXTENSIONS


async def process_task(task: dict) -> None:
    task_id: str = task["task_id"]
    object_key: str = task["object_key"]
    source_title: str = task.get("source_title") or Path(object_key).stem
    source_type: str = task.get("source_type") or "UPLOAD"

    log.info("task_started", task_id=task_id, object_key=object_key)

    work = Path(tempfile.mkdtemp(dir=settings.work_dir, prefix=f"{task_id}-"))
    try:
        downloaded = storage.download(object_key, work / Path(object_key).name)

        if downloaded.suffix.lower() == ".zip":
            errors = pipeline.safe_extract(downloaded, work / "unpacked")
            for error in errors:
                log.warning("archive_member_failed", task_id=task_id, file=error.filename, reason=error.reason)
            files = pipeline.collect_files(work / "unpacked")
        else:
            files = [downloaded]

        pairs, errors = pipeline.build_pairs(files)
        for error in errors:
            log.warning("file_skipped", task_id=task_id, file=error.filename, reason=error.reason)

        if not pairs:
            raise RuntimeError(f"в задаче {task_id} нет ни одной пригодной пары файлов")

        produced = 0
        for pair in pairs:
            try:
                await _process_pair(task_id, pair, source_title, source_type, work)
                produced += 1
            except Exception as exc:  # noqa: BLE001 — одна битая пара не должна валить весь архив
                log.warning("pair_failed", task_id=task_id, basename=pair.basename, error=str(exc))

        if produced == 0:
            raise RuntimeError(f"в задаче {task_id} не обработано ни одного файла")

        log.info("task_finished", task_id=task_id, fragments=produced)
    finally:
        shutil.rmtree(work, ignore_errors=True)


async def _process_pair(task_id: str, pair: pipeline.Pair, source_title: str,
                        source_type: str, work: Path) -> None:
    assert pair.media is not None

    if pair.timings is not None:
        metadata = pipeline.parse_metadata(pair.timings)
        timings = metadata.utterances
        source_title = metadata.source_title
        source_type = metadata.source_type or source_type
        season = metadata.season
        episode = metadata.episode
    else:
        # Нет JSON — весь файл становится одной целевой репликой без контекста.
        timings = [pipeline.Timings(start=0.0, end=media.probe_duration(pair.media))]
        season = None
        episode = None

    # Глубина контекста ограничена — клиент всё равно играет не больше двух реплик.
    keep = settings.max_context_depth + 1
    timings = timings[-keep:]
    order_indexes = pipeline.assign_order_indexes(len(timings), settings.max_context_depth)

    segments: list[dict] = []
    for order_index, timing in zip(order_indexes, timings, strict=True):
        local = work / "segments" / pair.basename / f"{order_index}.mp3"
        media.cut_segment(pair.media, timing.start, timing.end, local)

        object_key = f"segments/{task_id}/{pair.basename}/{order_index}.mp3"
        storage.upload(local, object_key)

        segments.append({
            "orderIndex": order_index,
            "objectKey": object_key,
            "start": timing.start,
            "end": timing.end,
            "target": order_index == 0,
        })

    await notify_fragment_ready({
        "sourceTitle": source_title,
        "sourceType": source_type,
        "season": season,
        "episode": episode,
        "segments": segments,
    })
