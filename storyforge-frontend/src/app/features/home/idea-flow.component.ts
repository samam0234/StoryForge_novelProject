import { Component } from '@angular/core';

/**
 * 메인 첫 화면의 작은 애니메이션. 한 줄 아이디어가 설정집, 줄거리, 본문을 거쳐
 * 연속성 확인까지 이어지는 순서를 보여 줍니다. 장식이며 실제 생성 결과가 아닙니다.
 * 연결: HomePage의 첫 화면. 서버를 호출하지 않습니다.
 */
@Component({
  selector: 'sf-idea-flow',
  template: `
    <div class="box" role="img" aria-label="한 줄 아이디어에서 설정집, 줄거리, 본문, 연속성 확인 순서로 한 편이 만들어집니다">
      <div class="idea" aria-hidden="true"><span class="label">한 줄 아이디어</span><span class="typed">사라진 아버지를 찾는 등대지기 소녀</span></div>
      <ol aria-hidden="true">
        <li style="--i: 0"><i>1</i>설정집</li>
        <li style="--i: 1"><i>2</i>줄거리</li>
        <li style="--i: 2"><i>3</i>본문</li>
        <li style="--i: 3"><i>✓</i>연속성</li>
      </ol>
    </div>
  `,
  styles: `
    .box {
      max-width: 440px;
      padding: 16px 18px 18px;
      border: 1px solid var(--sf-border);
      border-radius: var(--sf-radius-sm, 12px);
      background: var(--sf-surface);
    }
    .idea {
      display: flex;
      flex-direction: column;
      gap: 4px;
      margin-bottom: 14px;
    }
    .label {
      font-size: 12px;
      color: var(--sf-text-muted);
    }
    .typed {
      display: inline-block;
      width: 0;
      overflow: hidden;
      white-space: nowrap;
      border-right: 2px solid var(--sf-accent);
      font-size: 15px;
      font-weight: 600;
      color: var(--sf-text-strong);
      animation: type 10s steps(20) infinite;
    }
    ol {
      display: grid;
      grid-template-columns: repeat(4, 1fr);
      gap: 6px;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    li {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 6px;
      padding: 10px 4px;
      border-radius: 10px;
      background: var(--sf-surface-2);
      font-size: 13px;
      color: var(--sf-text-muted);
      animation: step 10s infinite;
      animation-delay: calc(var(--i) * 1.1s);
    }
    li i {
      display: grid;
      place-items: center;
      width: 24px;
      height: 24px;
      border-radius: 50%;
      border: 1.5px solid currentColor;
      font-style: normal;
      font-size: 12px;
    }
    @keyframes type {
      0% { width: 0; }
      30%, 92% { width: 100%; }
      100% { width: 0; }
    }
    @keyframes step {
      0%, 30% { background: var(--sf-surface-2); color: var(--sf-text-muted); transform: none; }
      36%, 90% { background: var(--sf-primary); color: #fff; transform: translateY(-2px); }
      100% { background: var(--sf-surface-2); color: var(--sf-text-muted); transform: none; }
    }
    @media (prefers-reduced-motion: reduce) {
      .typed { width: 100%; animation: none; border-right: 0; }
      li { animation: none; }
    }
  `,
})
export class IdeaFlow {}
