import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { LabOrder, LabTest, OrderInput } from './api';
import { Screen } from './screen';

@Component({selector:'lab-orders', standalone:true, imports:[FormsModule], templateUrl:'./orders.html'})
export class Orders extends Screen implements OnInit {
  tests: LabTest[] = [];
  rows: LabOrder[] = [];
  search = '';
  get matchingOrders(): LabOrder[] {
    const term = this.search.trim().toLowerCase();
    if (!term) return this.rows;
    const digits = /^[+\d\s()-]+$/.test(term) ? term.replace(/\D/g, '') : '';
    return this.rows.filter(order =>
      order.orderNumber.toLowerCase().includes(term) ||
      order.patientName.toLowerCase().includes(term) ||
      (digits.length > 0 && order.phone.replace(/\D/g, '').includes(digits))
    );
  }
  today = '';
  model: OrderInput = {patientName:'', phone:'', testId:null, orderDate:''};
  ngOnInit() { this.load(); }
  load() {
    this.run(forkJoin({tests:this.api.tests(), rows:this.api.today(), date:this.api.date()}), data => {
      this.tests = data.tests; this.rows = data.rows; this.today = data.date.today;
      if (!this.model.orderDate) this.model.orderDate = this.today;
    });
  }
  save() {
    if (this.model.testId === null) {
      this.notice = '';
      this.error = 'Please select a pathology test before creating an order.';
      return;
    }
    const payload: OrderInput = {
      patientName: this.model.patientName.trim(),
      phone: this.model.phone.trim(),
      testId: this.model.testId,
      orderDate: this.model.orderDate
    };
    this.run(this.api.createOrder(payload), order => {
      this.notice = 'Order ' + order.orderNumber + ' created for ' + order.patientName + '.';
      this.model = {patientName:'', phone:'', testId:null, orderDate:this.today};
      queueMicrotask(() => this.load());
    });
  }
}
