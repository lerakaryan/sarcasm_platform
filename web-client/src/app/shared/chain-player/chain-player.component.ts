import { Component, effect, input, signal } from '@angular/core';

import { UtteranceDto } from '../../models';

/**
 * Последовательное воспроизведение цепочки: контекст -> пауза 1.2 с -> целевая реплика.
 *
 * ВАЖНО (zoneless): состояние держится на signal(), иначе смена индикатора
 * не вызовет change detection — audio.onended и setTimeout не триггерят его без zone.js.
 */
@Component({
  selector: 'app-chain-player',
  standalone: true,
  template: `
    <div class="row" style="margin: 12px 0">
      <button type="button" class="primary" (click)="play()" [disabled]="playing()">
        {{ playing() ? 'Проигрывание…' : '▶ Прослушать цепочку' }}
      </button>
      <button type="button" (click)="stop()" [disabled]="!playing()">■ Стоп</button>
      <span class="muted">{{ status() }}</span>
    </div>
  `,
})
export class ChainPlayerComponent {
  readonly utterances = input.required<UtteranceDto[]>();
  readonly gapMs = input(1200);

  readonly playing = signal(false);
  readonly status = signal('');

  private readonly audio = new Audio();
  private cancelled = false;

  constructor() {
    // Новая цепочка — новое воспроизведение. effect() реагирует на смену input.
    effect(() => {
      const list = this.utterances();
      if (list.length > 0) {
        void this.play();
      }
    });
  }

  async play(): Promise<void> {
    this.stop();
    this.cancelled = false;
    this.playing.set(true);

    const list = [...this.utterances()].sort((a, b) => a.orderIndex - b.orderIndex);

    for (const utterance of list) {
      if (this.cancelled) {
        break;
      }

      if (utterance.target) {
        this.status.set('Пауза перед целевой репликой…');
        await this.sleep(this.gapMs());
        if (this.cancelled) {
          break;
        }
        this.status.set('Целевая реплика');
      } else {
        this.status.set(`Контекст (${utterance.orderIndex})`);
      }

      await this.playOne(utterance.audioUrl);
    }

    this.playing.set(false);
    if (!this.cancelled) {
      this.status.set('Цепочка проиграна');
    }
  }

  stop(): void {
    this.cancelled = true;
    this.audio.pause();
    this.audio.removeAttribute('src');
    this.playing.set(false);
  }

  private playOne(url: string): Promise<void> {
    return new Promise((resolve) => {
      this.audio.src = url;
      this.audio.onended = () => resolve();
      // Ошибка загрузки не должна вешать очередь — идём дальше.
      this.audio.onerror = () => resolve();
      this.audio.play().catch(() => resolve());
    });
  }

  private sleep(ms: number): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, ms));
  }
}
