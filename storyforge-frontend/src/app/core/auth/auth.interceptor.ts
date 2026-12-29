import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

/**
 * API 요청에 토큰을 붙이고, 401이면 로그인 화면으로 보냅니다.
 * 연결: app.config.ts에 등록 → HttpClient 요청마다 실행 → AuthService(토큰·갱신·만료)
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  // 우리 API가 아닌 주소에는 토큰을 보내지 않습니다.
  if (!req.url.startsWith(environment.apiBaseUrl)) return next(req);
  // 복구 링크는 기존 만료·폐기된 세션과 무관하게 사용할 수 있어야 합니다.
  if (req.url.startsWith(`${environment.apiBaseUrl}/auth/mail/`) && !req.url.endsWith('/verify-request')) return next(req);

  const token = auth.token();
  const request = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
  // 로그인·갱신 요청의 401은 그대로 화면에 알립니다. 여기서 다시 갱신하면 요청이 끝없이 반복됩니다.
  const isSessionCall = req.url.endsWith('/auth/login') || req.url.endsWith('/auth/register')
    || req.url.endsWith('/auth/refresh') || req.url.endsWith('/auth/logout');

  return next(request).pipe(
    catchError((e: unknown) => {
      if (!(e instanceof HttpErrorResponse) || e.status !== 401 || isSessionCall) return throwError(() => e);
      if (!auth.hasRefresh()) {
        auth.expire();
        return throwError(() => e);
      }
      // 토큰을 갱신한 뒤 원래 요청을 한 번 다시 보냅니다. 그래도 실패하면 로그인 화면으로 갑니다.
      return auth.refreshSession().pipe(
        switchMap(() => next(req.clone({ setHeaders: { Authorization: `Bearer ${auth.token() ?? ''}` } }))),
        catchError((refreshError: unknown) => {
          auth.expire();
          return throwError(() => refreshError);
        }),
      );
    }),
  );
};
