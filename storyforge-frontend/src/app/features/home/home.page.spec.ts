import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../environments/environment';
import { HomePage } from './home.page';

describe('HomePage', () => {
  const API = environment.apiBaseUrl;
  const project = (id: number, status: string) => ({ id, title: `작품 ${id}`, status, confirmedChapters: 2, workId: null });
  const card = (id: number) => ({
    id, kind: 'LONG', title: `공개작 ${id}`, tags: [], author: { id: 1, displayName: '가' }, visibility: 'PUBLIC', publishedAt: '2026-12-01T00:00:00Z',
  });

  function setup(loggedIn: boolean) {
    if (loggedIn) {
      localStorage.setItem('storyforge.session', JSON.stringify({ token: 't', expiresAt: '2099-01-01', user: { id: 1, displayName: '하린' } }));
    }
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const text = () => {
      fixture.detectChanges();
      return (fixture.nativeElement as HTMLElement).textContent ?? '';
    };
    return { fixture, http, text };
  }
  afterEach(() => localStorage.clear());

  it('로그인하지 않으면 소개와 가입 링크를 보여 주고 프로젝트를 요청하지 않는다', () => {
    const { fixture, http, text } = setup(false);
    http.expectNone(`${API}/projects`);
    http.expectOne(`${API}/issues`).flush({ trending: [], celebrations: [], fresh: [card(1)] });
    expect(text()).toContain('앞 장을 잊지 않는');
    expect(text()).toContain('새로 올라온 작품');
    expect(fixture.nativeElement.querySelector('a[href="/login?start=register"]')).not.toBeNull();
  });

  it('로그인하면 끝나지 않은 첫 작품으로 이어 준다', () => {
    const { fixture, http, text } = setup(true);
    http.expectOne(`${API}/projects`).flush([project(1, 'COMPLETED'), project(2, 'CHAPTER_REVIEW'), project(3, 'BIBLE_DRAFT')]);
    http.expectOne(`${API}/issues`).flush({ trending: [], celebrations: [], fresh: [] });
    expect(text()).toContain('3장 검토');
    expect(fixture.nativeElement.querySelector('.resume').getAttribute('href')).toBe('/projects/2/chapters');
    expect(text()).not.toContain('앞 장을 잊지 않는');
  });

  it('작품과 프로젝트를 못 불러와도 다음 행동이 남는다', () => {
    const { http, text } = setup(true);
    const fail = { status: 500, statusText: 'x' };
    http.expectOne(`${API}/projects`).flush(null, fail);
    http.expectOne(`${API}/issues`).flush(null, fail);
    expect(text()).toContain('내 프로젝트에서 다시 열기');
    expect(text()).toContain('새 작품 쓰기');
  });

  it('예문의 구절을 누르면 해당 설정을 보여 준다', () => {
    const { fixture, http, text } = setup(false);
    http.expectOne(`${API}/issues`).flush({ trending: [], celebrations: [], fresh: [] });
    expect(text()).toContain('앞 장과 어긋납니다');
    (fixture.nativeElement.querySelector('sf-continuity-demo button') as HTMLButtonElement).click();
    expect(text()).toContain('서윤은 왼손잡이다.');
    expect(text()).toContain('설정과 맞습니다');
  });
});
