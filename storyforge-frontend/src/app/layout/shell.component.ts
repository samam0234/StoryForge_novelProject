import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { GuideChatComponent } from '../features/guide/guide-chat.component';
import { NotificationBellComponent } from './notification-bell.component';
import { ThemeService } from './theme.service';

/**
 * 헤더 + 사이드 내비게이션 + 본문 (기획서 §9.5 대시보드 목업). 게시판은 로그인 없이 볼 수 있습니다.
 * 메인 페이지와 로그인 화면에서는 사이드 내비게이션을 접고 상단 메뉴를 씁니다.
 * 연결: App → 이 컴포넌트 → router-outlet(각 화면), GuideChatComponent, NotificationBellComponent
 */
@Component({
  selector: 'sf-shell',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatToolbarModule,
    MatSidenavModule,
    MatListModule,
    MatIconModule,
    MatButtonModule,
    MatTooltipModule,
    GuideChatComponent,
    NotificationBellComponent,
  ],
  template: `
    <mat-toolbar class="topbar">
      @if (narrow()) {
        <button mat-icon-button aria-label="메뉴" (click)="navOpen.set(!navOpen())"><mat-icon>menu</mat-icon></button>
      }
      <a routerLink="/" class="brand" aria-label="StoryForge 메인으로">
        <!-- 끊기지 않고 이어지는 한 줄 -->
        <svg class="mark" viewBox="0 0 32 32" aria-hidden="true">
          <rect width="32" height="32" rx="8" />
          <path d="M22.5 8.5H13a3.75 3.75 0 0 0 0 7.5h6a3.75 3.75 0 0 1 0 7.5H9.5" />
        </svg>
        <span>StoryForge</span>
      </a>
      @if (wide() && !narrow()) {
        <nav class="topnav" aria-label="주요 메뉴">
          @for (item of boards; track item.link) {
            <a [routerLink]="item.link">{{ item.label }}</a>
          }
        </nav>
      }
      <span class="sf-spacer"></span>
      @if (wide() && !narrow() && auth.isLoggedIn()) {
        <a mat-button routerLink="/projects">내 프로젝트</a>
      }
      @if (auth.user(); as u) {
        <a class="user" [routerLink]="['/users', u.id]" [matTooltip]="u.email">{{ u.displayName }}</a>
        <sf-notification-bell />
        <button
          mat-icon-button
          (click)="guideOpen.set(!guideOpen())"
          matTooltip="AI 가이드"
          aria-label="AI 가이드 열기"
          [attr.aria-pressed]="guideOpen()"
        >
          <mat-icon>support_agent</mat-icon>
        </button>
      }
      <button
        mat-icon-button
        (click)="theme.toggle()"
        [matTooltip]="theme.mode() === 'dark' ? '라이트 모드' : '다크 모드'"
        aria-label="테마 전환"
      >
        <mat-icon>{{ theme.mode() === 'dark' ? 'light_mode' : 'dark_mode' }}</mat-icon>
      </button>
      @if (auth.isLoggedIn()) {
        <button mat-icon-button (click)="auth.logout()" matTooltip="로그아웃" aria-label="로그아웃">
          <mat-icon>logout</mat-icon>
        </button>
      } @else {
        <a mat-stroked-button routerLink="/login">로그인</a>
      }
    </mat-toolbar>

    @if (auth.user(); as u) {
      @if (u.termsAccepted === false) {
        <div class="terms-banner" role="status">
          이용약관이 바뀌었습니다. 동의해야 새 글을 게시할 수 있습니다.
          <a routerLink="/terms">약관 보기</a>
        </div>
      }
    }
    <div class="body">
    <mat-sidenav-container class="container">
      <mat-sidenav [mode]="narrow() || wide() ? 'over' : 'side'" [opened]="navVisible()" (closedStart)="navOpen.set(false)" class="sidenav">
        <mat-nav-list>
          <h2 class="nav-title">게시판</h2>
          @for (item of boards; track item.link) {
            <a mat-list-item [routerLink]="item.link" routerLinkActive="active" (click)="closeIfNarrow()">
              <mat-icon matListItemIcon>{{ item.icon }}</mat-icon>
              <span matListItemTitle>{{ item.label }}</span>
            </a>
          }
          @if (auth.user(); as u) {
            <h2 class="nav-title">내 공간</h2>
            <a mat-list-item routerLink="/projects" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }" (click)="closeIfNarrow()">
              <mat-icon matListItemIcon>dashboard</mat-icon>
              <span matListItemTitle>내 프로젝트</span>
            </a>
            <a mat-list-item routerLink="/me/works" routerLinkActive="active" (click)="closeIfNarrow()">
              <mat-icon matListItemIcon>library_books</mat-icon>
              <span matListItemTitle>내 작품 관리</span>
            </a>
            <a mat-list-item [routerLink]="['/users', u.id]" routerLinkActive="active" (click)="closeIfNarrow()">
              <mat-icon matListItemIcon>person</mat-icon>
              <span matListItemTitle>프로필</span>
            </a>
            <a mat-list-item routerLink="/me/settings" routerLinkActive="active" (click)="closeIfNarrow()">
              <mat-icon matListItemIcon>settings</mat-icon>
              <span matListItemTitle>계정 설정</span>
            </a>
            @if (u.admin) {
              <h2 class="nav-title">관리</h2>
              <a mat-list-item routerLink="/admin" routerLinkActive="active" (click)="closeIfNarrow()">
                <mat-icon matListItemIcon>gavel</mat-icon>
                <span matListItemTitle>신고 관리</span>
              </a>
            }
          }
        </mat-nav-list>
      </mat-sidenav>
      <mat-sidenav-content>
        <router-outlet />
      </mat-sidenav-content>
    </mat-sidenav-container>
    @if (guideOpen() && auth.isLoggedIn()) {
      <!-- 화면을 가리지 않고 옆에 둔 채 이동하며 쓰도록 오버레이가 아닌 패널로 둡니다. -->
      <aside class="guide" aria-label="AI 가이드" (keydown.escape)="guideOpen.set(false)">
        <sf-guide-chat (closed)="guideOpen.set(false)" />
      </aside>
    }
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      height: 100vh;
    }
    .topbar {
      flex: none;
      border-bottom: 1px solid var(--sf-border);
      background: var(--sf-bg);
    }
    .topnav {
      display: flex;
      gap: 4px;
      margin-left: 28px;
    }
    .topnav a {
      padding: 6px 12px;
      border-radius: var(--sf-radius-sm);
      font-size: 15px;
      font-weight: 500;
      letter-spacing: -0.01em;
      line-height: 24px;
      color: var(--sf-text-muted);
      text-decoration: none;
    }
    .topnav a:hover {
      color: var(--sf-text-strong);
      background: var(--sf-surface-2);
    }
    .terms-banner {
      padding: 8px 16px;
      font-size: 14px;
      background: color-mix(in srgb, var(--sf-accent) 22%, var(--sf-surface));
      border-bottom: 1px solid var(--sf-border);
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 10px;
      text-decoration: none;
      font-weight: 700;
      letter-spacing: -0.035em;
      font-size: 18px;
      color: var(--sf-text-strong);
    }
    .mark {
      width: 28px;
      height: 28px;
    }
    .mark rect {
      fill: var(--sf-primary);
    }
    .mark path {
      fill: none;
      stroke: #fff;
      stroke-width: 3;
      stroke-linecap: round;
    }
    .user {
      font-size: 14px;
      margin-right: 8px;
      color: var(--sf-text-muted);
      text-decoration: none;
    }
    .user:hover {
      text-decoration: underline;
    }
    @media (max-width: 600px) {
      .user {
        display: none;
      }
    }
    .body {
      position: relative;
      display: flex;
      flex: 1;
      min-height: 0;
    }
    .container {
      flex: 1;
      min-width: 0;
      background: var(--sf-bg);
    }
    .sidenav {
      width: 224px;
      padding: 8px;
      box-sizing: border-box;
      border-right: 1px solid var(--sf-border);
      border-radius: 0;
      background: var(--sf-bg);
      --mat-list-list-item-one-line-container-height: 42px;
      --mat-list-list-item-label-text-size: 15px;
      --mat-list-list-item-label-text-color: var(--sf-text-muted);
      --mat-list-list-item-hover-label-text-color: var(--sf-text);
      --mat-list-list-item-leading-icon-color: var(--sf-text-muted);
      --mat-list-list-item-leading-icon-size: 20px;
    }
    .sidenav a {
      margin-bottom: 2px;
      border-radius: var(--sf-radius-sm);
    }
    .guide {
      position: absolute;
      top: 0;
      right: 0;
      bottom: 0;
      z-index: 5;
      width: min(420px, 100vw);
      box-sizing: border-box;
      border-left: 1px solid var(--sf-border);
      background: var(--sf-surface);
      box-shadow: -2px 0 8px rgb(0 0 0 / 0.2);
    }
    .nav-title {
      margin: 20px 16px 6px;
      font-size: 13px;
      letter-spacing: 0;
      font-weight: 600;
      color: var(--sf-text-muted);
    }
    .sidenav .active {
      background: var(--sf-surface-2);
      --mat-list-list-item-label-text-color: var(--sf-text-strong);
      --mat-list-list-item-hover-label-text-color: var(--sf-text-strong);
      --mat-list-list-item-focus-label-text-color: var(--sf-text-strong);
      --mat-list-list-item-leading-icon-color: var(--sf-text-strong);
      --mat-list-list-item-label-text-weight: 600;
    }
  `,
})
export class ShellComponent {
  protected readonly theme = inject(ThemeService);
  protected readonly auth = inject(AuthService);

  // 메뉴 항목. 주소는 app.routes.ts와 맞춥니다.
  protected readonly boards = [
    { link: '/board/long', label: '롱품', icon: 'menu_book' },
    { link: '/board/short', label: '숏품', icon: 'article' },
    { link: '/board/package', label: '패키지포지', icon: 'hub' },
    { link: '/create', label: '창작하기', icon: 'edit' },
    { link: '/issues', label: '이슈', icon: 'local_fire_department' },
  ];

  // 폭 900px 이하에서는 사이드 메뉴를 접어 두고 버튼으로 엽니다.
  protected readonly narrow = toSignal(
    inject(BreakpointObserver)
      .observe('(max-width: 900px)')
      .pipe(map((r) => r.matches)),
    { initialValue: false },
  );
  private readonly router = inject(Router);
  private readonly url = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      map((e) => e.urlAfterRedirects),
    ),
    { initialValue: this.router.url },
  );
  /** 사이드 내비게이션을 접는 화면. 쿼리와 해시는 무시합니다. */
  protected readonly wide = computed(() => ['/', '/login', '/account-mail'].includes(this.url().split(/[?#]/)[0]));
  protected readonly navOpen = signal(false);
  protected readonly navVisible = computed(() => (!this.narrow() && !this.wide()) || this.navOpen());
  protected readonly guideOpen = signal(false);

  constructor() {
    // 세션에 저장한 내 정보가 오래됐을 수 있습니다 (약관 동의, 관리자 여부).
    if (this.auth.token()) this.auth.refreshUser().subscribe({ error: () => undefined });
  }

  /** 좁은 화면에서 메뉴를 고르면 사이드 메뉴를 닫습니다. */
  protected closeIfNarrow(): void {
    if (this.narrow()) this.navOpen.set(false);
  }
}
