import { Injectable, inject } from '@angular/core';
import { firstValueFrom, Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from '../auth/auth.service';
import { Chapter } from '../models/models';

/** 화면이 받는 이벤트. token은 본문 조각, done은 저장된 챕터, error는 사용자에게 보일 메시지입니다. */
export type ChapterStreamEvent =
  | { type: 'token'; text: string }
  | { type: 'done'; chapter: Chapter }
  | { type: 'error'; message: string };

/**
 * 챕터 생성 SSE 수신 (기획서 §7.2). POST 요청이라 EventSource 대신 fetch 스트림을 읽습니다.
 * 백엔드 이벤트: token {text} / done ChapterResponse / error {message}
 * 연결: ChapterWorkspacePage.generate → 이 클래스 → ChapterController → PipelineOrchestrator → FastAPI
 */
@Injectable({ providedIn: 'root' })
export class ChapterStream {
  private readonly auth = inject(AuthService);

  /** 챕터 생성을 시작하고 이벤트를 차례로 내보냅니다. 구독을 끊으면 요청도 취소됩니다. */
  generate(projectId: number, chapterNumber: number): Observable<ChapterStreamEvent> {
    const url = `${environment.apiBaseUrl}/projects/${projectId}/chapters/${chapterNumber}/generate`;
    return new Observable<ChapterStreamEvent>((sub) => {
      const ctrl = new AbortController();
      (async () => {
        let res = await fetch(url, {
          method: 'POST',
          // fetch는 HttpClient 인터셉터를 거치지 않으므로 토큰을 직접 붙입니다.
          headers: {
            Accept: 'text/event-stream, application/problem+json',
            Authorization: `Bearer ${this.auth.token() ?? ''}`,
          },
          signal: ctrl.signal,
        });
        // 인터셉터를 거치지 않으므로 토큰 갱신과 재시도도 여기서 한 번 합니다.
        if (res.status === 401 && this.auth.hasRefresh()) {
          try {
            await firstValueFrom(this.auth.refreshSession());
            res = await fetch(url, {
              method: 'POST',
              headers: {
                Accept: 'text/event-stream, application/problem+json',
                Authorization: `Bearer ${this.auth.token() ?? ''}`,
              },
              signal: ctrl.signal,
            });
          } catch {
            this.auth.expire();
            sub.complete();
            return;
          }
        }
        if (res.status === 401) {
          this.auth.expire();
          sub.complete();
          return;
        }
        // 스트림이 시작되기 전의 실패(상태 충돌 등)는 ProblemDetail의 detail을 보여 줍니다.
        if (!res.ok || !res.body) {
          const body = await res.json().catch(() => null);
          sub.next({ type: 'error', message: body?.detail ?? `요청에 실패했습니다 (${res.status})` });
          sub.complete();
          return;
        }
        // 네트워크 조각은 이벤트 중간에서 잘릴 수 있어, 빈 줄로 끝난 블록만 처리하고 나머지는 다음 조각과 잇습니다.
        const reader = res.body.pipeThrough(new TextDecoderStream()).getReader();
        let buffer = '';
        for (;;) {
          const { value, done } = await reader.read();
          if (done) break;
          buffer += value;
          const blocks = buffer.split(/\r?\n\r?\n/);
          buffer = blocks.pop() ?? '';
          for (const block of blocks) {
            const event = parseBlock(block);
            if (event) sub.next(event);
          }
        }
        sub.complete();
      })().catch((e) => {
        if (!ctrl.signal.aborted) {
          sub.next({ type: 'error', message: '스트리밍 연결이 끊어졌습니다.' });
          sub.complete();
        }
        console.warn(e);
      });
      // 구독 해제(중단 버튼, 화면 이동) 시 연결을 끊습니다.
      return () => ctrl.abort();
    });
  }
}

/** SSE 블록 하나(event·data 줄)를 화면용 이벤트로 바꿉니다. 모르는 이벤트는 버립니다. */
function parseBlock(block: string): ChapterStreamEvent | null {
  let event = 'message';
  const data: string[] = [];
  for (const line of block.split(/\r?\n/)) {
    const m = /^(\w+):\s?(.*)$/.exec(line);
    if (!m) continue;
    if (m[1] === 'event') event = m[2];
    else if (m[1] === 'data') data.push(m[2]);
  }
  if (!data.length) return null;
  const payload = JSON.parse(data.join('\n'));
  switch (event) {
    case 'token':
      return { type: 'token', text: payload.text ?? '' };
    case 'done':
      return { type: 'done', chapter: payload as Chapter };
    case 'error':
      return { type: 'error', message: payload.message ?? '챕터 생성에 실패했습니다.' };
    default:
      return null;
  }
}
