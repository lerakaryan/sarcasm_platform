"""Консьюмер RabbitMQ.

Грабли: на quorum-очередях (в RabbitMQ 4.x они рекомендуются по умолчанию)
классическая схема «retry-очередь с per-message TTL» не работает. Вместо неё
x-delivery-limit: сообщение переотправляется до N раз, потом уходит в DLX.
"""

from __future__ import annotations

import asyncio
import json

import aio_pika
import structlog
from aio_pika import ExchangeType, Message

from app.config import settings
from app.pipeline_runner import process_task

log = structlog.get_logger()


async def start_consumer() -> None:
    connection = await aio_pika.connect_robust(settings.rabbit_url)
    channel = await connection.channel()
    await channel.set_qos(prefetch_count=1)

    dlx = await channel.declare_exchange("media.dlx", ExchangeType.DIRECT, durable=True)

    dlq = await channel.declare_queue(settings.task_queue_dlq, durable=True)
    await dlq.bind(dlx, routing_key=settings.task_queue_dlq)

    queue = await channel.declare_queue(
        settings.task_queue,
        durable=True,
        arguments={
            "x-queue-type": "quorum",
            "x-delivery-limit": settings.max_attempts,
            "x-dead-letter-exchange": "media.dlx",
            "x-dead-letter-routing-key": settings.task_queue_dlq,
        },
    )

    log.info("consumer_started", queue=settings.task_queue, dlq=settings.task_queue_dlq)

    async with queue.iterator() as iterator:
        async for message in iterator:
            await _handle(message)


async def _handle(message: Message) -> None:
    # requeue=True: при исключении сообщение вернётся в очередь и после
    # x-delivery-limit попыток уйдёт в DLQ — задача не теряется.
    async with message.process(requeue=True):
        try:
            task = json.loads(message.body)
        except json.JSONDecodeError as exc:
            log.error("bad_payload", error=str(exc))
            raise

        log.info("message_received", task_id=task.get("task_id"))
        await process_task(task)


def run() -> None:
    asyncio.run(start_consumer())
