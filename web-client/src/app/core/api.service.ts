import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';

import { AnnotationResult, FragmentRow, SessionItem } from '../models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  constructor(private readonly http: HttpClient) {}

  session(size: number) {
    const params = new HttpParams().set('size', size);
    return this.http.get<SessionItem[]>('/api/assessment/session', { params });
  }

  submit(fragmentId: number, sarcasm: boolean, confidence: number | null) {
    return this.http.post<AnnotationResult>('/api/assessment/annotations', {
      fragmentId,
      sarcasm,
      confidence,
    });
  }

  adminFragments() {
    return this.http.get<FragmentRow[]>('/api/admin/fragments');
  }

  upload(file: File) {
    const form = new FormData();
    form.append('file', file);
    return this.http.post('/api/admin/uploads', form, { responseType: 'text' });
  }
}
