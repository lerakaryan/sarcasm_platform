import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { FragmentRow } from '../../models';

@Component({
  selector: 'app-admin',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './admin.component.html',
})
export class AdminComponent {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);

  readonly email = signal('');
  readonly password = signal('');
  readonly rows = signal<FragmentRow[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly notice = signal<string | null>(null);

  readonly authenticated = this.auth.isAuthenticated;

  login(): void {
    this.loading.set(true);
    this.error.set(null);

    this.auth.loginAdmin(this.email().trim(), this.password()).subscribe({
      next: () => {
        this.loading.set(false);
        this.refresh();
      },
      error: () => {
        this.loading.set(false);
        this.error.set('Неверная почта или пароль');
      },
    });
  }

  refresh(): void {
    this.loading.set(true);
    this.api.adminFragments().subscribe({
      next: (rows) => {
        this.rows.set(rows);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.error.set('Не удалось загрузить список фрагментов');
      },
    });
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) {
      return;
    }

    this.loading.set(true);
    this.notice.set(null);

    this.api.upload(file).subscribe({
      next: (text) => {
        this.loading.set(false);
        this.notice.set(text);
        input.value = '';
      },
      error: (err) => {
        this.loading.set(false);
        this.notice.set(
          err?.status === 501
            ? 'Загрузка ещё не подключена (эндпоинт-заглушка, день 6)'
            : 'Не удалось загрузить файл',
        );
        input.value = '';
      },
    });
  }
}
