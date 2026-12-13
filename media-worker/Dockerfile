FROM python:3.13-slim

# FFmpeg — бинарник, а не pip-пакет: ffmpeg-python заброшен с 2019 года.
RUN apt-get update \
    && apt-get install -y --no-install-recommends ffmpeg curl \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY pyproject.toml ./
RUN pip install --no-cache-dir .

COPY app ./app

ENV PYTHONUNBUFFERED=1 \
    WORK_DIR=/tmp/media-worker

EXPOSE 8090

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8090"]
