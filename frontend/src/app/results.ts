import { Component, Input, OnInit } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpErrorResponse, HttpResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { forkJoin, of, switchMap, map, finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { LabOrder, LabResult, ResultInput } from './api';
import { Screen } from './screen';

@Component({selector:'lab-results', standalone:true, imports:[FormsModule,DatePipe], templateUrl:'./results.html'})
export class Results extends Screen implements OnInit {
  @Input() initialId: number | null = null;
  pending: LabOrder[] = [];
  completed: LabOrder[] = [];
  completedSearch = '';
  selected: LabOrder | null = null;
  result: LabResult | null = null;
  model: ResultInput = {resultValue:'', technicianNotes:''};
  get matchingCompleted(): LabOrder[] {
    const term = this.completedSearch.trim().toLowerCase();
    if (!term) return this.completed;
    return this.completed.filter(o =>
      o.orderNumber.toLowerCase().includes(term) ||
      o.patientName.toLowerCase().includes(term) ||
      o.test.name.toLowerCase().includes(term)
    );
  }
  ngOnInit() { this.load(this.initialId); }
  load(id: number | null = null) {
    this.run(forkJoin({pending:this.api.orders('PENDING'), completed:this.api.orders('COMPLETED')}), data => {
      this.pending = data.pending;
      this.completed = data.completed;
      if (id !== null) queueMicrotask(() => this.select(id));
    });
  }
  select(id: number | null) {
    this.notice = '';
    this.error = '';
    this.selected = null;
    this.result = null;
    this.model = {resultValue:'', technicianNotes:''};
    if (id === null) return;
    this.run(this.api.order(id).pipe(switchMap(order => {
      if (order.status === 'COMPLETED') {
        return this.api.result(id).pipe(map(result => ({order, result})));
      }
      return of({order, result:null});
    })), data => { this.selected = data.order; this.result = data.result; });
  }
  complete() {
    if (!this.selected || this.selected.status !== 'PENDING') return;
    const order = this.selected;
    const payload: ResultInput = {
      resultValue: this.model.resultValue.trim(),
      technicianNotes: this.model.technicianNotes.trim()
    };
    this.run(this.api.complete(order.id, payload), result => {
      this.selected = {...order, status:'COMPLETED'};
      this.result = result;
      this.notice = order.orderNumber + ' completed. The result is available below.';
      queueMicrotask(() => this.load());
    });
  }
  downloadPdf(order: LabOrder) {
    if (this.busy || order.status !== 'COMPLETED') return;
    this.error = '';
    this.busy = true;
    this.api.reportPdf(order.id).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy = false)
    ).subscribe({
      next: (res: HttpResponse<Blob>) => {
        const blob = res.body;
        if (!blob) {
          this.error = 'Received an empty PDF response.';
          return;
        }
        const disposition = res.headers.get('content-disposition') || '';
        const match = /filename="?([^";]+)"?/i.exec(disposition);
        const filename = match?.[1] || `pathology-report-${order.orderNumber}.pdf`;
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = filename;
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      },
      error: async (e: HttpErrorResponse) => {
        this.notice = '';
        if (e.error instanceof Blob) {
          try {
            const parsed = JSON.parse(await e.error.text());
            if (parsed?.message) {
              this.error = parsed.message;
              return;
            }
          } catch {}
        }
        this.error = e.error?.message || (e.status ? `Request failed (HTTP ${e.status}).` : 'Failed to download PDF report.');
      }
    });
  }
}
