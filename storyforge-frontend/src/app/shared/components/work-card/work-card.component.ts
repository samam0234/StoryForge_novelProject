import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { KIND_LABEL, PACKAGE_TYPES, WorkCard, labelOf } from '../../../core/models/community';
import { UserChipComponent } from '../user-chip/user-chip.component';

/**
 * 게시판, 프로필, 이슈에서 함께 쓰는 작품 카드
 * 연결: BoardPage, HomePage, IssuesPage, ProfilePage, WorkDetailPage → 이 카드 → 작품 상세(/works/:id)
 */
@Component({
  selector: 'sf-work-card',
  imports: [RouterLink, DatePipe, DecimalPipe, MatIconModule, UserChipComponent],
  template: `
    <article class="card">
      <a class="main" [routerLink]="['/works', work().id]">
        @if (work().coverUrl) {
          <img class="cover" [src]="work().coverUrl!" alt="" />
        } @else {
          <span class="cover-fallback" [attr.data-tone]="work().id % 6" aria-hidden="true">{{ work().title }}</span>
        }
        <div class="sf-row meta">
          <span class="sf-badge">{{ kindLabel() }}</span>
          @if (work().genre) {
            <span class="sf-muted">{{ work().genre }}</span>
          }
          @if (work().parentWorkId || work().parentTitle) {
            <span class="sf-muted derived" [title]="'원작: ' + work().parentTitle"><mat-icon inline>call_split</mat-icon> 파생작</span>
          }
          @if (work().visibility !== 'PUBLIC') {
            <span class="sf-muted"><mat-icon inline>{{ work().visibility === 'PRIVATE' ? 'lock' : 'link' }}</mat-icon></span>
          }
        </div>
        <h3>{{ work().title }}</h3>
        @if (work().synopsis) {
          <p class="synopsis">{{ work().synopsis }}</p>
        }
      </a>
      @if (work().tags.length) {
        <div class="tags">
          @for (t of work().tags; track t) {
            <span>#{{ t }}</span>
          }
        </div>
      }
      <footer>
        <sf-user-chip [user]="work().author" />
        <span class="sf-spacer"></span>
        <span class="stat" title="분량">
          @if (work().kind === 'PACKAGE') {
            {{ work().chapterCount }}작품
          } @else {
            {{ work().chapterCount }}장
          }
        </span>
        <span class="stat" title="추천"><mat-icon inline>favorite</mat-icon> {{ work().likeCount | number }}</span>
        <span class="stat" title="Clone"><mat-icon inline>call_split</mat-icon> {{ work().cloneCount | number }}</span>
        <span class="stat" title="댓글"><mat-icon inline>chat_bubble</mat-icon> {{ work().commentCount | number }}</span>
      </footer>
      <p class="sf-muted date">{{ work().publishedAt | date: 'yyyy-MM-dd' }}</p>
    </article>
  `,
  styles: `
    .card {
      display: flex;
      flex-direction: column;
      gap: 8px;
      height: 100%;
    }
    .card:hover .cover,
    .card:hover .cover-fallback {
      filter: brightness(1.08);
    }
    .card:hover h3 {
      text-decoration: underline;
      text-underline-offset: 3px;
    }
    .main {
      text-decoration: none;
      flex: 1;
    }
    .cover,
    .cover-fallback {
      display: block;
      width: 100%;
      aspect-ratio: 13 / 6;
      box-sizing: border-box;
      object-fit: cover;
      border-radius: var(--sf-radius);
      margin-bottom: 12px;
      transition: filter 0.15s ease;
    }
    /* 표지가 없으면 제목을 표지로 씁니다. 색은 작품 번호로 정해 늘 같습니다. */
    .cover-fallback {
      display: flex;
      align-items: flex-end;
      padding: 16px 18px;
      overflow: hidden;
      color: #fff;
      font-size: 22px;
      font-weight: 700;
      line-height: 1.25;
      letter-spacing: -0.03em;
      word-break: keep-all;
      background: #1f4e79;
    }
    .cover-fallback[data-tone='1'] { background: #21524c; }
    .cover-fallback[data-tone='2'] { background: #54395f; }
    .cover-fallback[data-tone='3'] { background: #7c3f30; }
    .cover-fallback[data-tone='4'] { background: #4b5433; }
    .cover-fallback[data-tone='5'] { background: #3b444e; }
    .meta {
      font-size: 12px;
    }
    h3 {
      margin: 8px 0 4px;
      font-size: 17px;
      overflow-wrap: anywhere;
    }
    .synopsis {
      margin: 0;
      font-size: 13px;
      color: var(--sf-text-muted);
      display: -webkit-box;
      line-height: 1.55;
      -webkit-line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }
    .tags {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
      font-size: 12px;
      color: var(--sf-text-muted);
    }
    footer {
      display: flex;
      align-items: center;
      gap: 8px;
      flex-wrap: wrap;
    }
    .stat {
      font-size: 12px;
      color: var(--sf-text-muted);
      white-space: nowrap;
    }
    .date {
      margin: 0;
      font-size: 12px;
    }
  `,
})
export class WorkCardComponent {
  readonly work = input.required<WorkCard>();
  protected readonly kindLabel = computed(() => {
    const w = this.work();
    return w.kind === 'PACKAGE' ? labelOf(PACKAGE_TYPES, w.packageType) || KIND_LABEL.PACKAGE : KIND_LABEL[w.kind];
  });
}
