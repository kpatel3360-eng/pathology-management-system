import { Component, OnInit } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { LabTest, TestInput } from './api';
import { Screen } from './screen';

const blank = (): TestInput => ({name:'', code:'', sampleType:'', normalRange:'', price:null});

@Component({selector:'lab-master', standalone:true, imports:[FormsModule,CurrencyPipe], templateUrl:'./master.html'})
export class Master extends Screen implements OnInit {
  rows: LabTest[] = [];
  model = blank();
  editing: number | null = null;
  term = '';
  applied = '';
  ngOnInit() { this.search(); }
  search() {
    const query = this.term.trim();
    this.run(this.api.tests(query), rows => { this.rows = rows; this.applied = query; });
  }
  edit(row: LabTest) {
    this.editing = row.id;
    this.model = {name:row.name, code:row.code, sampleType:row.sampleType, normalRange:row.normalRange, price:row.price};
    this.notice = this.error = '';
  }
  reset() { this.editing = null; this.model = blank(); this.error = ''; }
  clearSearch() {
    this.term = '';
    if (this.applied) this.search();
  }
  save() {
    const editing = this.editing !== null;
    const payload: TestInput = {
      name: this.model.name.trim(),
      code: this.model.code.trim(),
      sampleType: this.model.sampleType.trim(),
      normalRange: this.model.normalRange.trim(),
      price: this.model.price
    };
    this.run(this.api.saveTest(payload, this.editing), row => {
      this.notice = row.name + (editing ? ' updated.' : ' added to the catalogue.');
      this.reset(); this.term = '';
      queueMicrotask(() => this.search());
    });
  }
  remove(row: LabTest) {
    if (!confirm('Delete ' + row.name + ' from the catalogue?')) return;
    this.run(this.api.deleteTest(row.id), () => {
      if (this.editing === row.id) this.reset();
      this.notice = row.name + ' deleted.';
      queueMicrotask(() => this.search());
    });
  }
}
