import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';

export interface TestInput { name: string; code: string; sampleType: string; normalRange: string; price: number | null; }
export interface LabTest extends TestInput { id: number; price: number; }
export type Status = 'PENDING' | 'COMPLETED';
export interface OrderInput { patientName: string; phone: string; testId: number | null; orderDate: string; }
export interface LabOrder { id: number; orderNumber: string; patientName: string; phone: string; test: LabTest; orderDate: string; status: Status; }
export interface ResultInput { resultValue: string; technicianNotes: string; }
export interface LabResult extends ResultInput { completedAt: string; }

@Injectable({providedIn: 'root'})
export class LabApi {
  private http = inject(HttpClient);
  date() { return this.http.get<{today:string}>('/api/lab-date'); }
  tests(name = '') { return this.http.get<LabTest[]>('/api/tests', {params: {name}}); }
  saveTest(data: TestInput, id: number | null) {
    return id === null ? this.http.post<LabTest>('/api/tests', data) : this.http.put<LabTest>('/api/tests/' + id, data);
  }
  deleteTest(id: number) { return this.http.delete<void>('/api/tests/' + id); }
  createOrder(data: OrderInput) { return this.http.post<LabOrder>('/api/orders', data); }
  today() { return this.http.get<LabOrder[]>('/api/orders/today'); }
  orders(status: Status) { return this.http.get<LabOrder[]>('/api/orders', {params: {status}}); }
  order(id: number) { return this.http.get<LabOrder>('/api/orders/' + id); }
  complete(id: number, data: ResultInput) { return this.http.post<LabResult>('/api/orders/' + id + '/result', data); }
  result(id: number) { return this.http.get<LabResult>('/api/orders/' + id + '/result'); }
  reportPdf(id: number) {
    return this.http.get('/api/orders/' + id + '/report', {observe: 'response', responseType: 'blob'});
  }
}
