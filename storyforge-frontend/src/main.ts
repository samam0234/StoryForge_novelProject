import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';

// 브라우저에서 앱을 시작합니다. 연결: index.html의 <app-root> → App(app.ts) → 설정(app.config.ts)
bootstrapApplication(App, appConfig)
  .catch((err) => console.error(err));
