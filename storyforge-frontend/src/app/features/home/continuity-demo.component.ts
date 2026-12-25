import { Component, computed, signal } from '@angular/core';

interface Note {
  id: string;
  ok: boolean;
  source: string;
  setting: string;
  verdict: string;
}

/**
 * 메인 화면의 예시. 원고의 표시된 구절을 누르면 앞서 확정한 설정과 맞는지 보여 줍니다.
 * 실제 검사 결과가 아니라 화면에 고정된 예문이며, 검사는 FastAPI에서만 합니다.
 * 연결: HomePage의 소개 구역. 서버를 호출하지 않습니다.
 */
@Component({
  selector: 'sf-continuity-demo',
  template: `
    <figure class="demo">
      <div class="page">
        <p class="chapter">7장 · 다시 켜진 등대</p>
        <p>
          서윤은 <button type="button" [class.on]="active() === 'hand'" [attr.aria-pressed]="active() === 'hand'" (click)="active.set('hand')">왼손으로</button>
          녹슨 문을 밀었다. 등대 안은
          <button type="button" [class.on]="active() === 'light'" [attr.aria-pressed]="active() === 'light'" (click)="active.set('light')">삼 년 전 그 겨울</button>처럼
          캄캄했다.
        </p>
        <p>
          “늦었구나.” 계단 위에서
          <button type="button" class="bad" [class.on]="active() === 'father'" [attr.aria-pressed]="active() === 'father'" (click)="active.set('father')">아버지가 웃으며</button>
          손전등을 켰다.
        </p>
      </div>
      <div class="note" aria-live="polite">
        @for (n of [note()]; track n.id) {
          <div class="inner">
            <p class="verdict" [class.bad]="!n.ok">{{ n.ok ? '설정과 맞습니다' : '앞 장과 어긋납니다' }}</p>
            <blockquote>{{ n.setting }}</blockquote>
            <p class="source">{{ n.source }}</p>
            <p class="detail">{{ n.verdict }}</p>
          </div>
        }
      </div>
      <figcaption>예시 화면입니다. 표시된 구절을 눌러 보세요.</figcaption>
    </figure>
  `,
  styles: `
    .demo {
      margin: 0;
      display: grid;
      grid-template-columns: minmax(0, 1fr) 248px;
      border: 1px solid var(--sf-border);
      border-radius: 16px;
      background: var(--sf-surface);
      overflow: hidden;
    }
    .page {
      padding: 32px 34px 36px;
      font-size: 18px;
      line-height: 2;
      color: var(--sf-text);
      word-break: keep-all;
    }
    .page p {
      margin: 0 0 12px;
    }
    .page .chapter {
      margin-bottom: 18px;
      font-size: 14px;
      color: var(--sf-text-muted);
    }
    button {
      padding: 1px 3px;
      border: 0;
      border-radius: 4px;
      background: transparent;
      color: inherit;
      font: inherit;
      line-height: 1.5;
      cursor: pointer;
      box-shadow: inset 0 -2px 0 var(--sf-series-3);
    }
    button.bad {
      box-shadow: inset 0 -2px 0 var(--sf-severity-high);
    }
    button:hover {
      background: var(--sf-surface-2);
    }
    button.on {
      background: color-mix(in srgb, var(--sf-series-3) 24%, transparent);
    }
    button.bad.on {
      background: color-mix(in srgb, var(--sf-severity-high) 24%, transparent);
    }
    .note {
      padding: 32px 24px;
      border-left: 1px solid var(--sf-border);
      font-size: 14px;
      line-height: 1.6;
      word-break: keep-all;
    }
    .note p {
      margin: 0;
    }
    .verdict {
      font-weight: 700;
      color: light-dark(#12714f, #5fcfa4);
    }
    .verdict.bad {
      color: var(--sf-severity-high);
    }
    blockquote {
      margin: 14px 0 6px;
      font-size: 15px;
      color: var(--sf-text-strong);
    }
    .source {
      color: var(--sf-text-muted);
      font-size: 13px;
    }
    .note .detail {
      margin-top: 16px;
    }
    .inner {
      animation: show 0.25s ease-out;
    }
    @keyframes show {
      from {
        opacity: 0;
        transform: translateY(4px);
      }
    }
    figcaption {
      grid-column: 1 / -1;
      padding: 10px 34px;
      border-top: 1px solid var(--sf-border);
      font-size: 13px;
      color: var(--sf-text-muted);
    }
    @media (max-width: 680px) {
      .demo {
        grid-template-columns: 1fr;
      }
      .page {
        padding: 24px 20px 12px;
        font-size: 17px;
      }
      .note {
        min-height: 190px;
        padding: 20px;
        border-left: 0;
        border-top: 1px solid var(--sf-border);
      }
      figcaption {
        padding: 10px 20px;
      }
    }
    @media (prefers-reduced-motion: reduce) {
      .inner {
        animation: none;
      }
    }
  `,
})
export class ContinuityDemo {
  private readonly notes: Note[] = [
    { id: 'hand', ok: true, source: 'Story Bible, 인물 서윤', setting: '서윤은 왼손잡이다.', verdict: '인물 설정과 같은 손을 씁니다.' },
    { id: 'light', ok: true, source: 'Story Bible, 세계관', setting: '등대는 삼 년 전 겨울에 꺼졌다.', verdict: '시간 순서가 이어집니다.' },
    {
      id: 'father',
      ok: false,
      source: '4장 요약',
      setting: '아버지는 폭풍 속으로 나간 뒤 돌아오지 않았다.',
      verdict: '돌아온 과정을 먼저 쓰거나, 목소리의 주인을 바꿔 보세요. 그대로 둘지는 작가가 정합니다.',
    },
  ];
  // 지금 고른 구절. 처음에는 설정과 어긋나는 예를 보여 줍니다.
  protected readonly active = signal('father');
  protected readonly note = computed(() => this.notes.find((n) => n.id === this.active()) ?? this.notes[0]);
}
