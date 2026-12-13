import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { SessionItem } from '../../models';
import { ChainPlayerComponent } from '../../shared/chain-player/chain-player.component';

@Component({
  selector: 'app-assess',
  standalone: true,
  imports: [FormsModule, ChainPlayerComponent],
  templateUrl: './assess.component.html',
})
export class AssessComponent {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);

  readonly email = signal('');
  readonly batchSize = signal(10);
  readonly confidence = signal(3);
  readonly items = signal<SessionItem[]>([]);
  readonly index = signal(0);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly status = signal<string | null>(null);

  readonly authenticated = this.auth.isAuthenticated;
  readonly current = computed(() => this.items()[this.index()] ?? null);
  readonly progress = computed(() => {
    const total = this.items().length;
    return total === 0 ? '' : `${Math.min(this.index() + 1, total)} / ${total}`;
  });

  login(): void {
    const email = this.email().trim();
    if (!email) {
      this.error.set('Введите email');
      return;
    }

    this.loading.set(true);
    this.error.set(null);

    this.auth.loginAssessor(email).subscribe({
      next: () => {
        this.loading.set(false);
        this.startSession();
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(this.message(err, 'Не удалось получить токен'));
      },
    });
  }

  startSession(): void {
    this.loading.set(true);
    this.error.set(null);
    this.status.set(null);
    this.items.set([]);
    this.index.set(0);

    this.api.session(this.batchSize()).subscribe({
      next: (items) => {
        this.items.set(items);
        this.loading.set(false);
        if (items.length === 0) {
          this.status.set('Пул пуст — загрузите и нарежьте медиа в админ-панели');
        }
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(this.message(err, 'Не удалось получить батч'));
      },
    });
  }

  answer(sarcasm: boolean): void {
    const item = this.current();
    if (!item) {
      return;
    }

    this.loading.set(true);
    this.error.set(null);

    this.api.submit(item.fragmentId, sarcasm, this.confidence()).subscribe({
      next: (result) => {
        this.loading.set(false);
        this.status.set(
          result.countedInScore
            ? 'Оценка учтена в рейтинге'
            : 'Оценка сохранена, но пока не учитывается (проверочный режим)',
        );
        this.index.update((i) => i + 1);
      },
      error: (err) => {
        this.loading.set(false);
        this.error.set(this.message(err, 'Не удалось сохранить оценку'));
      },
    });
  }

  private message(err: unknown, fallback: string): string {
    const body = (err as { error?: { detail?: string; message?: string; error?: string } })?.error;
    return body?.detail ?? body?.message ?? body?.error ?? fallback;
  }
}
