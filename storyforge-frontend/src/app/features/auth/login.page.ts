import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';
import { errorMessage } from '../../core/api/storyforge-api.service';
import { AuthService } from '../../core/auth/auth.service';

/**
 * 로그인 / 회원가입 (docs/plan/auth.md)
 * 연결: authGuard·401 처리(returnUrl), 메인의 시작하기(start) → 이 화면 → AuthService.login·register → AuthController
 */
@Component({
  selector: 'sf-login-page',
  imports: [FormsModule, RouterLink, MatCheckboxModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <div class="wrap">
      <section class="panel">
          <h1>{{ mode() === 'login' ? '로그인' : '회원가입' }}</h1>
          <p class="switch">
            {{ mode() === 'login' ? '처음이신가요?' : '이미 계정이 있나요?' }}
            <button type="button" (click)="toggle()">{{ mode() === 'login' ? '회원가입' : '로그인' }}</button>
          </p>
          <form class="sf-form" (ngSubmit)="submit()">
            @if (mode() === 'register') {
              <mat-form-field appearance="outline">
                <mat-label>이름</mat-label>
                <input matInput name="displayName" [(ngModel)]="displayName" maxlength="100" autocomplete="name" required />
              </mat-form-field>
            }
            <mat-form-field appearance="outline">
              <mat-label>이메일</mat-label>
              <input matInput name="email" type="email" [(ngModel)]="email" autocomplete="email" required />
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>비밀번호</mat-label>
              <input
                matInput
                name="password"
                type="password"
                [(ngModel)]="password"
                maxlength="72"
                [autocomplete]="mode() === 'login' ? 'current-password' : 'new-password'"
                required
              />
              @if (mode() === 'register') {
                <mat-hint>8자 이상</mat-hint>
              }
            </mat-form-field>
            @if (mode() === 'register') {
              <mat-checkbox name="acceptTerms" [(ngModel)]="acceptTerms">
                <a routerLink="/terms" target="_blank">이용약관</a>에 동의합니다
              </mat-checkbox>
            }
            @if (error()) {
              <p class="error" role="alert">{{ error() }}</p>
            }
            <button mat-flat-button type="submit" [disabled]="busy() || !canSubmit()">
              {{ mode() === 'login' ? '로그인' : '가입하기' }}
            </button>
          </form>
          <p class="links">
            @if (mode() === 'login') {
              <a routerLink="/account-mail">비밀번호 재설정</a>
            }
            <a routerLink="/board/long">로그인 없이 작품 보기</a>
          </p>
      </section>
    </div>
  `,
  styles: `
    .wrap {
      display: grid;
      place-items: center;
      min-height: calc(100vh - 64px);
      padding: 32px 20px 80px;
      box-sizing: border-box;
    }
    .panel {
      width: 100%;
      max-width: 380px;
    }
    h1 {
      margin: 0;
      font-size: 34px;
    }
    .switch {
      margin: 8px 0 28px;
      color: var(--sf-text-muted);
    }
    .switch button {
      padding: 2px 4px;
      border: 0;
      background: none;
      color: var(--sf-emphasis);
      font: inherit;
      font-weight: 600;
      text-decoration: underline;
      text-underline-offset: 3px;
      cursor: pointer;
    }
    form button[type='submit'] {
      height: 48px;
      margin-top: 8px;
      font-size: 16px;
    }
    .links {
      display: flex;
      flex-wrap: wrap;
      gap: 8px 20px;
      margin: 24px 0 0;
      font-size: 14px;
    }
    .links a {
      color: var(--sf-text-muted);
      text-underline-offset: 3px;
    }
    .error {
      color: var(--sf-severity-high);
      margin: 4px 0 8px;
    }
  `,
})
export class LoginPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  // 로그인 전에 보려던 주소. 로그인하면 이곳으로 돌아갑니다.
  readonly returnUrl = input<string>();
  /** `?start=register`이면 회원가입으로 엽니다 (메인 페이지의 시작하기). */
  readonly start = input<string>();

  protected readonly mode = signal<'login' | 'register'>('login');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected email = '';
  protected password = '';
  protected displayName = '';
  protected acceptTerms = false;

  ngOnInit(): void {
    if (this.start() === 'register') this.mode.set('register');
  }

  /** 가입은 비밀번호 8자 이상, 이름, 약관 동의까지 필요합니다. */
  protected canSubmit(): boolean {
    if (!this.email.trim() || !this.password) return false;
    return this.mode() === 'login' || (this.password.length >= 8 && !!this.displayName.trim() && this.acceptTerms);
  }

  protected toggle(): void {
    this.mode.update((m) => (m === 'login' ? 'register' : 'login'));
    this.error.set(null);
  }

  /** 성공하면 returnUrl로, 없으면 내 프로젝트로 이동합니다. */
  protected submit(): void {
    if (!this.canSubmit() || this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    const email = this.email.trim();
    const request =
      this.mode() === 'login'
        ? this.auth.login({ email, password: this.password })
        : this.auth.register({ email, password: this.password, displayName: this.displayName.trim(), acceptTerms: this.acceptTerms });
    request.subscribe({
      next: () => this.router.navigateByUrl(this.returnUrl() || '/projects'),
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
