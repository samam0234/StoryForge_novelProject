import { Component } from '@angular/core';
import { ShellComponent } from './layout/shell.component';

/** 최상위 컴포넌트. 연결: main.ts → 이 클래스 → ShellComponent(헤더·메뉴·본문) */
@Component({
  selector: 'app-root',
  imports: [ShellComponent],
  template: '<sf-shell />',
})
export class App {}
