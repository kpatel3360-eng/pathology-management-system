import { DestroyRef, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize, Observable } from 'rxjs';
import { LabApi } from './api';

export abstract class Screen {
  protected api = inject(LabApi);
  protected destroyRef = inject(DestroyRef);
  busy = false;
  error = '';
  notice = '';

  run<T>(request: Observable<T>, success: (value: T) => void) {
    if (this.busy) return;
    this.error = '';
    this.busy = true;
    request.pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.busy = false)).subscribe({
      next: success,
      error: (e: HttpErrorResponse) => {
        this.notice = '';
        this.error = e.error?.message || (e.status ? `Request failed (HTTP ${e.status}).` : 'Request failed. Check the backend connection and try again.');
      }
    });
  }
}
