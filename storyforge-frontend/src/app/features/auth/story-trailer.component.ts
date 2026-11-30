import { Component, signal } from '@angular/core';

/**
 * 메인 화면용 짧은 소개. 기획서의 생성 순서를 보여 주며, 검토를 건너뛰지 않습니다.
 */
@Component({
  selector: 'sf-story-trailer',
  template: `
    <section class="trailer" aria-label="StoryForge 소개 트레일러" [class.is-paused]="!playing()">
      <p class="sr">Story Bible, Outline, 챕터, 검토, 완성 순서로 한 편이 이어집니다. 검토는 사람이 합니다.</p>
      @for (token of [run()]; track token) {
        <div class="reel" aria-hidden="true" [attr.data-run]="token">
          <div class="beat">
            <div class="copy"><span>01</span><strong>Story Bible</strong><em>세계와 인물을 먼저 정합니다</em></div>
            <div class="visual bible"><i>세계</i><i>인물</i></div>
          </div>
          <div class="beat">
            <div class="copy"><span>02</span><strong>Outline</strong><em>장의 흐름을 나눕니다</em></div>
            <div class="visual outline"><i>1장</i><i>2장</i><i>3장</i></div>
          </div>
          <div class="beat">
            <div class="copy"><span>03</span><strong>챕터</strong><em>직전 장에 이어 본문을 씁니다</em></div>
            <div class="visual chapter"><b></b><b></b><b></b><b></b></div>
          </div>
          <div class="beat">
            <div class="copy"><span>04</span><strong>검토</strong><em>사람이 읽고 승인합니다</em></div>
            <div class="visual review"><i></i></div>
          </div>
          <div class="beat">
            <div class="copy"><span>05</span><strong>완성</strong><em>한 편이 이어졌습니다</em></div>
            <div class="visual book"><i></i><i></i></div>
          </div>
          <div class="rail"></div>
        </div>
      }
      <div class="controls">
        <button type="button" (click)="toggle()">{{ playing() ? '일시정지' : '재생' }}</button>
        <button type="button" data-testid="replay" (click)="replay()">다시 보기</button>
      </div>
    </section>
  `,
  styles: `
    .trailer { display: grid; gap: 8px; }
    .sr {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
    }
    .reel {
      position: relative;
      height: 220px;
      overflow: hidden;
      border: 1px solid color-mix(in srgb, var(--sf-accent) 45%, var(--sf-border));
      border-radius: var(--sf-radius);
      background:
        radial-gradient(420px 180px at 12% 110%, rgb(46 117 182 / 0.55), transparent 70%),
        radial-gradient(320px 160px at 100% 0%, rgb(232 168 56 / 0.32), transparent 68%),
        #101820;
      color: #e7eef6;
      box-shadow: var(--sf-shadow);
    }
    .beat {
      position: absolute;
      inset: 0 0 3px;
      display: grid;
      grid-template-columns: 1.15fr 0.85fr;
      gap: 16px;
      align-items: center;
      padding: 22px 26px;
      opacity: 0;
      animation: beat 16s infinite;
    }
    .beat:nth-child(2) { animation-delay: 3.2s; }
    .beat:nth-child(3) { animation-delay: 6.4s; }
    .beat:nth-child(4) { animation-delay: 9.6s; }
    .beat:nth-child(5) { animation-delay: 12.8s; }
    .copy { display: grid; gap: 4px; }
    .copy span { color: var(--sf-accent); font-size: 12px; letter-spacing: 0.14em; }
    .copy strong { font-size: 28px; letter-spacing: -0.04em; }
    .copy em { color: #a9b7c6; font-style: normal; font-size: 14px; }
    .visual { display: grid; gap: 8px; align-content: center; min-height: 120px; }
    .bible { grid-template-columns: 1fr 1fr; }
    .bible i, .outline i, .book i {
      display: grid;
      place-items: center;
      min-height: 72px;
      border-radius: 12px;
      background: rgb(255 255 255 / 0.08);
      border: 1px solid rgb(232 168 56 / 0.45);
      font-style: normal;
      animation: rise 3s ease both;
    }
    .bible i:nth-child(2), .outline i:nth-child(2), .book i:nth-child(2) { animation-delay: 0.18s; }
    .outline i:nth-child(3) { animation-delay: 0.36s; }
    .chapter, .outline { gap: 10px; }
    .chapter b, .outline i {
      display: block;
      height: 14px;
      border-radius: 7px;
      background: linear-gradient(90deg, var(--sf-accent), var(--sf-secondary));
      transform-origin: left center;
      animation: write 2.2s ease both;
    }
    .chapter b:nth-child(2) { width: 86%; animation-delay: 0.2s; }
    .chapter b:nth-child(3) { width: 92%; animation-delay: 0.4s; }
    .chapter b:nth-child(4) { width: 70%; animation-delay: 0.6s; }
    .review { place-items: center; }
    .review i {
      width: 84px;
      height: 84px;
      border-radius: 50%;
      border: 3px solid var(--sf-accent);
      animation: rise 2s ease both;
    }
    .review i::after {
      content: "";
      display: block;
      width: 28px;
      height: 14px;
      margin: 28px auto 0;
      border-left: 4px solid var(--sf-accent);
      border-bottom: 4px solid var(--sf-accent);
      transform: rotate(-45deg);
    }
    .book { grid-template-columns: 18px 1fr; }
    .book i:first-child { min-height: 110px; background: var(--sf-accent); }
    .rail {
      position: absolute;
      left: 0;
      right: 0;
      bottom: 0;
      height: 3px;
      background: rgb(255 255 255 / 0.12);
    }
    .rail::after {
      content: "";
      display: block;
      height: 100%;
      background: var(--sf-accent);
      transform-origin: left center;
      animation: fill 16s linear infinite;
    }
    .controls { display: flex; gap: 8px; }
    button {
      border: 1px solid var(--sf-border);
      border-radius: 999px;
      background: var(--sf-surface);
      color: var(--sf-text);
      font: inherit;
      font-size: 13px;
      padding: 4px 12px;
      cursor: pointer;
    }
    button:focus-visible { outline: 2px solid var(--sf-accent); outline-offset: 2px; }
    :host .is-paused .beat,
    :host .is-paused .bible i,
    :host .is-paused .chapter b,
    :host .is-paused .outline i,
    :host .is-paused .review i,
    :host .is-paused .book i,
    :host .is-paused .rail::after { animation-play-state: paused; }
    @keyframes beat {
      0% { opacity: 0; }
      4% { opacity: 1; }
      18% { opacity: 1; }
      22% { opacity: 0; }
      100% { opacity: 0; }
    }
    @keyframes rise {
      from { opacity: 0; transform: translateY(12px); }
      to { opacity: 1; transform: none; }
    }
    @keyframes write { from { transform: scaleX(0); } to { transform: scaleX(1); } }
    @keyframes fill { from { transform: scaleX(0); } to { transform: scaleX(1); } }
    @media (max-width: 720px) {
      .beat { grid-template-columns: 1fr; padding: 16px; }
      .visual { display: none; }
      .copy strong { font-size: 24px; }
      .reel { height: 168px; }
    }
    @media (prefers-reduced-motion: reduce) {
      .reel { height: auto; }
      .beat, .bible i, .chapter b, .outline i, .review i, .rail::after { animation: none; }
      .beat { position: relative; opacity: 1; }
      .visual { display: none; }
      .rail { display: none; }
    }
  `,
})
export class StoryTrailer {
  protected readonly run = signal(0);
  protected readonly playing = signal(true);

  protected toggle(): void {
    this.playing.update((value) => !value);
  }

  protected replay(): void {
    this.playing.set(true);
    this.run.update((value) => value + 1);
  }
}
