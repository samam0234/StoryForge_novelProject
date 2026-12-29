import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

/** external이 참이면 원고가 외부 AI 업체로 나갑니다. notice는 그때 보여 줄 문구입니다. */
export interface LlmNotice {
  provider: string;
  external: boolean;
  notice: string | null;
}

/**
 * 외부 언어 모델 전송 안내. 신고·차단은 community-api가 담당합니다.
 * 연결: LlmNoticeComponent → 이 클래스 → ModerationController(/llm-notice)
 */
@Injectable({ providedIn: 'root' })
export class ModerationApi {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl;

  llmNotice(): Observable<LlmNotice> {
    return this.http.get<LlmNotice>(`${this.base}/llm-notice`);
  }
}
