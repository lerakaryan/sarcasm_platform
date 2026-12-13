"""Нарезка через FFmpeg.

Используется обычный subprocess, а не ffmpeg-python: библиотека заброшена
с 2019 года, не имеет типов и падает на новых версиях FFmpeg. Обёртка на
тридцать строк даёт то же самое без лишней зависимости.
"""

from __future__ import annotations

import subprocess
from pathlib import Path


class MediaError(RuntimeError):
    pass


def probe_duration(source: Path) -> float:
    """Длительность в секундах через ffprobe."""
    cmd = [
        "ffprobe", "-v", "error",
        "-show_entries", "format=duration",
        "-of", "default=noprint_wrappers=1:nokey=1",
        str(source),
    ]
    try:
        result = subprocess.run(cmd, check=True, capture_output=True, text=True, timeout=60)
    except subprocess.CalledProcessError as exc:
        raise MediaError(f"ffprobe не смог прочитать {source.name}: {exc.stderr.strip()[:200]}") from exc

    try:
        return float(result.stdout.strip())
    except ValueError as exc:
        raise MediaError(f"ffprobe не вернул длительность для {source.name}") from exc


def cut_segment(source: Path, start: float, end: float, target: Path) -> None:
    """Вырезает отрезок и кодирует в моно mp3 16 кГц.

    16 кГц моно — стандарт для речевых датасетов (тот же MUStARD): меньше
    размер в MinIO и без потерь для будущего ASR.
    """
    duration = end - start
    if duration <= 0:
        raise MediaError(f"некорректный отрезок: start={start}, end={end}")

    target.parent.mkdir(parents=True, exist_ok=True)

    cmd = [
        "ffmpeg", "-y", "-loglevel", "error",
        "-ss", f"{start:.3f}",
        "-i", str(source),
        "-t", f"{duration:.3f}",
        "-vn",
        "-ac", "1",
        "-ar", "16000",
        "-c:a", "libmp3lame",
        "-q:a", "4",
        str(target),
    ]

    try:
        subprocess.run(cmd, check=True, capture_output=True, text=True, timeout=300)
    except subprocess.CalledProcessError as exc:
        raise MediaError(f"ffmpeg не смог нарезать {source.name}: {exc.stderr.strip()[:200]}") from exc

    if not target.exists() or target.stat().st_size == 0:
        raise MediaError(f"ffmpeg создал пустой файл для {source.name}")


def extract_audio_track(source: Path, target: Path) -> None:
    """Файл без JSON — целиком одна целевая реплика."""
    cut_segment(source, 0.0, probe_duration(source), target)
