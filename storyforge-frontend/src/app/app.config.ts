import { MAT_ICON_DEFAULT_OPTIONS } from '@angular/material/icon';
import { MatPaginatorIntl } from '@angular/material/paginator';
import { MAT_TABS_CONFIG } from '@angular/material/tabs';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';

import { routes } from './app.routes';
import { authInterceptor } from './core/auth/auth.interceptor';

/** 앱 전역 설정. 연결: main.ts → 이 설정 → 라우터(app.routes.ts), HTTP 인터셉터(auth.interceptor.ts) */
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // 경로 변수와 쿼리(:projectId, ?returnUrl 등)를 화면의 input()으로 바로 넣어 줍니다.
    provideRouter(routes, withComponentInputBinding()),
    { provide: MatPaginatorIntl, useFactory: koreanPaginator },
    { provide: MAT_ICON_DEFAULT_OPTIONS, useValue: { fontSet: 'material-icons-outlined' } },
    { provide: MAT_TABS_CONFIG, useValue: { stretchTabs: false } },
    // 모든 HttpClient 요청이 authInterceptor를 거쳐 토큰을 붙입니다. fetch를 직접 쓰는 ChapterStream만 예외입니다.
    provideHttpClient(withFetch(), withInterceptors([authInterceptor])),
  ],
};

/** 게시판·라운지·신고 관리의 페이지 이동 버튼을 한국어로 표시합니다. */
function koreanPaginator(): MatPaginatorIntl {
  const intl = new MatPaginatorIntl();
  intl.nextPageLabel = '다음 페이지';
  intl.previousPageLabel = '이전 페이지';
  intl.firstPageLabel = '첫 페이지';
  intl.lastPageLabel = '마지막 페이지';
  intl.getRangeLabel = (page, size, length) => {
    if (!length) return '0건';
    const end = Math.min((page + 1) * size, length);
    return `${page * size + 1}–${end} / ${length}건`;
  };
  return intl;
}
