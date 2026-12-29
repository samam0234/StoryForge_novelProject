import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { CommunityApi } from '../../core/api/community-api.service';
import { StoryforgeApi } from '../../core/api/storyforge-api.service';
import { AuthService } from '../../core/auth/auth.service';
import { WorkCard } from '../../core/models/community';
import { Project, stageLabel } from '../../core/models/models';
import { WorkCardComponent } from '../../shared/components/work-card/work-card.component';
import { nextStep } from '../projects/next-step';
import { ContinuityDemo } from './continuity-demo.component';
import { IdeaFlow } from './idea-flow.component';
import { StoryTrailer } from './story-trailer.component';

/**
 * 메인 페이지(`/`). 로그인하지 않으면 서비스 소개를, 로그인하면 이어서 쓸 원고를 먼저 보여 줍니다.
 * 작업 목록 전체는 "내 프로젝트"(`/projects`)에 있습니다.
 * 연결: / → 이 화면 → StoryforgeApi(내 프로젝트), CommunityApi.issues(추천 작품)
 * 소개 구역은 IdeaFlow, StoryTrailer, ContinuityDemo가 그립니다.
 */
@Component({
  selector: 'sf-home-page',
  imports: [RouterLink, MatButtonModule, MatIconModule, WorkCardComponent, ContinuityDemo, IdeaFlow, StoryTrailer],
  template: `
    <div class="home">
      @if (auth.user(); as u) {
        <section class="desk" aria-labelledby="desk-title">
          <div class="desk-head">
            <h1 id="desk-title">{{ u.displayName }}님,<br />어디까지 쓰셨나요?</h1>
            <a mat-flat-button class="sf-cta" routerLink="/create">새 작품 쓰기</a>
          </div>
          @if (projects(); as list) {
            @if (current(); as p) {
              <a class="resume" [routerLink]="step(p).link">
                <span class="info">
                  <span class="where">{{ stage(p) }}@if (p.totalChapters) {, {{ p.totalChapters }}장 중 {{ p.confirmedChapters }}장 완료}</span>
                  <strong>{{ p.title }}</strong>
                  <span class="go">{{ step(p).label }} <mat-icon aria-hidden="true">arrow_forward</mat-icon></span>
                </span>
                @if (p.coverUrl) {
                  <img [src]="p.coverUrl" alt="" />
                }
              </a>
              @if (others().length) {
                <ul class="others">
                  @for (o of others(); track o.id) {
                    <li>
                      <a [routerLink]="step(o).link"><span>{{ o.title }}</span><small>{{ step(o).label }}</small></a>
                    </li>
                  }
                </ul>
              }
              <a class="more" routerLink="/projects">내 프로젝트 {{ list.length }}개 모두 보기</a>
            } @else if (list.length) {
              <p class="quiet">쓰고 있던 작품을 모두 끝냈습니다. <a routerLink="/projects">내 프로젝트 보기</a></p>
            } @else {
              <p class="quiet">아직 쓰고 있는 작품이 없습니다. 한 줄 아이디어만 있으면 시작할 수 있습니다.</p>
            }
          } @else if (projectsFailed()) {
            <p class="quiet">쓰던 작품을 불러오지 못했습니다. <a routerLink="/projects">내 프로젝트에서 다시 열기</a></p>
          }
        </section>
      } @else {
        <section class="hero">
          <div class="pitch">
            <h1>앞 장을 잊지 않는<br />소설 작업실</h1>
            <p>세계관과 줄거리를 먼저 정하고 한 장씩 씁니다. 새 장이 앞선 설정과 어긋나면 어디가 왜 다른지 짚어 드립니다.</p>
            <div class="actions">
              <a mat-flat-button class="sf-cta" routerLink="/login" [queryParams]="{ start: 'register' }">시작하기</a>
              <a mat-button routerLink="/board/long">작품 둘러보기</a>
            </div>
            <sf-idea-flow />
          </div>
          <sf-continuity-demo />
        </section>
      }

      @if (works().length) {
        <section class="block" aria-labelledby="works-title">
          <div class="block-head">
            <h2 id="works-title">{{ trending() ? '요즘 많이 읽는 작품' : '새로 올라온 작품' }}</h2>
            <a routerLink="/issues">이슈에서 더 보기</a>
          </div>
          <div class="works">
            @for (w of works(); track w.id) {
              <sf-work-card [work]="w" />
            }
          </div>
        </section>
      }

      @if (!auth.user()) {
        <section class="block how" aria-labelledby="how-title">
          <div>
            <h2 id="how-title">한 편이 완성되는 순서</h2>
            <p>설정집을 확정해야 줄거리를, 줄거리를 확정해야 본문을 쓸 수 있습니다. 한 장을 읽고 승인해야 다음 장이 열립니다.</p>
          </div>
          <sf-story-trailer />
        </section>
        <section class="block clone">
          <h2>마음에 드는 세계에서<br />이어 써도 됩니다</h2>
          <div>
          <p>작가가 허용한 작품은 세계관만, 줄거리까지, 또는 원고 전체를 내 작업실로 가져올 수 있습니다. 원작은 바뀌지 않고, 어디서 갈라져 나왔는지가 함께 남습니다.</p>
          <a mat-stroked-button routerLink="/board/long">이어 쓸 작품 찾기</a>
          </div>
        </section>
      }

      <footer>
        <span>StoryForge</span>
        <a routerLink="/terms">이용약관</a>
      </footer>
    </div>
  `,
  styles: `
    .home {
      max-width: 1240px;
      margin: 0 auto;
      padding: 0 32px;
      word-break: keep-all;
    }
    h1 {
      margin: 0;
      font-size: clamp(38px, 4.6vw, 60px);
      line-height: 1.14;
      font-weight: 800;
      letter-spacing: -0.045em;
    }
    h2 {
      margin: 0;
      font-size: clamp(24px, 2.4vw, 32px);
      line-height: 1.25;
      font-weight: 700;
    }
    .hero {
      display: grid;
      grid-template-columns: minmax(0, 5fr) minmax(0, 7fr);
      gap: 56px;
      align-items: center;
      padding: 72px 0 96px;
    }
    .pitch p {
      max-width: 27em;
      margin: 24px 0 32px;
      font-size: 18px;
      line-height: 1.7;
      color: var(--sf-text-muted);
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
      margin-bottom: 32px;
    }
    .actions a,
    .desk-head a {
      height: 48px;
      padding: 0 22px;
      font-size: 16px;
      font-weight: 600;
    }
    .block {
      padding: 0 0 96px;
    }
    .block-head {
      display: flex;
      align-items: baseline;
      justify-content: space-between;
      gap: 16px;
      margin-bottom: 24px;
    }
    .block-head a,
    .more,
    .quiet a {
      color: var(--sf-emphasis);
      text-underline-offset: 3px;
    }
    .block-head a {
      flex: none;
      font-size: 15px;
    }
    .works {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
      gap: 32px 20px;
    }
    .how,
    .clone {
      display: grid;
      grid-template-columns: minmax(0, 5fr) minmax(0, 7fr);
      gap: 56px;
      align-items: center;
    }
    .clone {
      align-items: start;
    }
    .how p,
    .clone p {
      max-width: 36em;
      margin: 16px 0 0;
      font-size: 17px;
      line-height: 1.7;
      color: var(--sf-text-muted);
    }
    .clone p {
      margin-top: 4px;
    }
    .clone a {
      margin-top: 24px;
    }
    .desk {
      padding: 64px 0 80px;
    }
    .desk-head {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      justify-content: space-between;
      gap: 24px;
      margin-bottom: 36px;
    }
    .desk h1 {
      font-size: clamp(32px, 3.8vw, 48px);
    }
    .resume {
      display: flex;
      align-items: stretch;
      justify-content: space-between;
      min-height: 208px;
      border-radius: 16px;
      overflow: hidden;
      background: var(--sf-primary);
      color: #fff;
      text-decoration: none;
      transition: background 0.15s ease;
    }
    .resume:hover {
      background: #265c8d;
    }
    .info {
      display: flex;
      flex-direction: column;
      gap: 6px;
      min-width: 0;
      padding: 32px;
    }
    .resume img {
      flex: none;
      width: 42%;
      object-fit: cover;
    }
    .resume strong {
      font-size: clamp(24px, 2.6vw, 34px);
      line-height: 1.25;
      letter-spacing: -0.03em;
      overflow-wrap: anywhere;
    }
    .where {
      font-size: 15px;
      color: #cfe0f0;
    }
    .go {
      display: flex;
      align-items: center;
      gap: 6px;
      margin-top: auto;
      padding-top: 24px;
      font-size: 16px;
      font-weight: 600;
    }
    .go mat-icon {
      width: 20px;
      height: 20px;
      font-size: 20px;
    }
    .others {
      list-style: none;
      margin: 12px 0 0;
      padding: 0;
    }
    .others a {
      display: flex;
      justify-content: space-between;
      gap: 16px;
      padding: 16px 4px;
      border-bottom: 1px solid var(--sf-border);
      color: var(--sf-text);
      text-decoration: none;
      font-size: 16px;
    }
    .others a:hover span {
      text-decoration: underline;
      text-underline-offset: 3px;
    }
    .others small {
      flex: none;
      font-size: 14px;
      color: var(--sf-text-muted);
    }
    .more {
      display: inline-block;
      margin-top: 20px;
      font-size: 15px;
    }
    .quiet {
      margin: 0;
      font-size: 17px;
      color: var(--sf-text-muted);
    }
    footer {
      display: flex;
      justify-content: space-between;
      padding: 24px 0 40px;
      border-top: 1px solid var(--sf-border);
      font-size: 14px;
      color: var(--sf-text-muted);
    }
    footer a {
      color: inherit;
    }
    @media (max-width: 1020px) {
      .hero,
      .how,
      .clone {
        grid-template-columns: minmax(0, 1fr);
        gap: 40px;
      }
      .clone {
        gap: 12px;
      }
      .hero {
        padding: 48px 0 72px;
      }
      .block {
        padding-bottom: 72px;
      }
    }
    @media (max-width: 600px) {
      .home {
        padding: 0 20px;
      }
      .desk {
        padding: 40px 0 64px;
      }
      .info {
        padding: 22px;
      }
      .resume img {
        display: none;
      }
    }
  `,
})
export class HomePage {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(StoryforgeApi);
  private readonly community = inject(CommunityApi);

  protected readonly projects = signal<Project[] | null>(null);
  protected readonly projectsFailed = signal(false);
  protected readonly works = signal<WorkCard[]>([]);
  protected readonly trending = signal(false);

  private readonly active = computed(() => (this.projects() ?? []).filter((p) => p.status !== 'COMPLETED'));
  // 가장 앞의 진행 중 프로젝트를 크게, 그다음 세 개를 작게 보여 줍니다.
  protected readonly current = computed(() => this.active()[0]);
  protected readonly others = computed(() => this.active().slice(1, 4));

  protected readonly step = nextStep;

  constructor() {
    if (this.auth.isLoggedIn()) {
      this.api.listProjects().subscribe({
        next: (list) => this.projects.set(list),
        error: () => this.projectsFailed.set(true),
      });
    }
    // 작품을 못 불러와도 소개와 작업 시작은 할 수 있어야 하므로 이 부분만 숨깁니다.
    this.community.issues().subscribe({
      next: (b) => {
        // 인기작이 네 개보다 적으면 새 작품을 대신 보여 줍니다.
        const hot = b.trending.length >= 4;
        this.trending.set(hot);
        this.works.set((hot ? b.trending : b.fresh).slice(0, 4));
      },
      error: () => undefined,
    });
  }

  protected stage(p: Project): string {
    return stageLabel(p.status);
  }
}
