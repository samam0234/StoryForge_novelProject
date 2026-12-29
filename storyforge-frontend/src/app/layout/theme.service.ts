import { DOCUMENT } from '@angular/common';
import { Injectable, effect, inject, signal } from '@angular/core';

export type ThemeMode = 'dark' | 'light';

const STORAGE_KEY = 'storyforge.theme';

/**
 * Light / Dark 토글. 다크 모드가 기본입니다 (기획서 §9.1).
 * 연결: ShellComponent의 테마 버튼 → 이 클래스 → html의 color-scheme → src/styles/_tokens.scss의 light-dark() 색
 */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly document = inject(DOCUMENT);
  readonly mode = signal<ThemeMode>(this.restore());

  constructor() {
    // 모드가 바뀔 때마다 화면에 적용하고 브라우저에 저장합니다.
    effect(() => {
      const mode = this.mode();
      this.document.documentElement.style.colorScheme = mode;
      this.document.documentElement.dataset['theme'] = mode;
      try {
        localStorage.setItem(STORAGE_KEY, mode);
      } catch {
        /* 저장소를 쓸 수 없으면 무시 */
      }
    });
  }

  toggle(): void {
    this.mode.update((m) => (m === 'dark' ? 'light' : 'dark'));
  }

  private restore(): ThemeMode {
    try {
      return localStorage.getItem(STORAGE_KEY) === 'light' ? 'light' : 'dark';
    } catch {
      return 'dark';
    }
  }
}
