import { Component, HostListener, provideZoneChangeDetection } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient } from '@angular/common/http';
import { Master } from './app/master';
import { Orders } from './app/orders';
import { Results } from './app/results';

const sections = [
  {id:'master', name:'Test master', icon:'catalogue'},
  {id:'orders', name:'Test orders', icon:'orders'},
  {id:'results', name:'Result entry', icon:'results'}
];
@Component({selector:'lab-app', standalone:true, imports:[Master,Orders,Results], templateUrl:'./app/shell.html'})
class App {
  sections = sections;
  path = '';
  section = sections[0];
  orderId: number | null = null;
  constructor() { this.navigate(); }
  @HostListener('window:hashchange')
  navigate() {
    this.path = location.hash.slice(1);
    const [name, id] = this.path.split('/');
    this.section = sections.find(s => s.id === name) ?? sections[0];
    this.orderId = id && /^[1-9]\d*$/.test(id) ? Number(id) : null;
    document.title = this.section.name + ' | Equilym Pathology';
  }
}
bootstrapApplication(App, {providers:[provideZoneChangeDetection(), provideHttpClient()]}).catch(console.error);
