import { Injectable, computed, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { tap } from 'rxjs';

import { TokenResponse } from '../models';

const STORAGE_KEY = 'sarcasm.token';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly tokenSignal = signal<string | null>(localStorage.getItem(STORAGE_KEY));

  readonly token = this.tokenSignal.asReadonly();
  readonly isAuthenticated = computed(() => this.tokenSignal() !== null);

  constructor(private readonly http: HttpClient) {}

  loginAssessor(email: string) {
    return this.http
      .post<TokenResponse>('/api/auth/assessor-token', { email })
      .pipe(tap((res) => this.store(res.token)));
  }

  loginAdmin(email: string, password: string) {
    return this.http
      .post<TokenResponse>('/api/auth/admin/login', { email, password })
      .pipe(tap((res) => this.store(res.token)));
  }

  logout(): void {
    localStorage.removeItem(STORAGE_KEY);
    this.tokenSignal.set(null);
  }

  private store(token: string): void {
    localStorage.setItem(STORAGE_KEY, token);
    this.tokenSignal.set(token);
  }
}
