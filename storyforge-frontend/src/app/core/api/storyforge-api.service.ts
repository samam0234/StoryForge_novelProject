import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, of, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  BibleVersion,
  Chapter,
  ChapterVersion,
  Character,
  ExportFormat,
  Outline,
  OutlineChapter,
  Project,
  ProjectForm,
  ProjectStatusInfo,
  StoryBible,
} from '../models/models';

/**
 * Spring Boot `/api/v1` 래퍼. 화면 코드는 HttpClient를 직접 쓰지 않습니다.
 * 연결: 대시보드·프로젝트 화면과 ProjectContext → 이 클래스 → Project·Bible·Outline·ChapterController
 * 상태 전이는 서버(PipelineOrchestrator)가 하고, 화면은 요청 뒤 ProjectContext.refresh로 새 상태를 받습니다.
 */
@Injectable({ providedIn: 'root' })
export class StoryforgeApi {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl;

  // Projects
  // → ProjectController
  listProjects(): Observable<Project[]> {
    return this.http.get<Project[]>(`${this.base}/projects`);
  }
  createProject(body: { title: string; genre: string | null; form?: ProjectForm }): Observable<Project> {
    return this.http.post<Project>(`${this.base}/projects`, body);
  }
  getProject(id: number): Observable<Project> {
    return this.http.get<Project>(`${this.base}/projects/${id}`);
  }
  /** 파이프라인 상태와 다음 챕터 번호 → ProjectContext.load */
  getStatus(id: number): Observable<ProjectStatusInfo> {
    return this.http.get<ProjectStatusInfo>(`${this.base}/projects/${id}/status`);
  }
  updateProject(
    id: number,
    body: { title: string; genre: string | null; model: string | null; defaultTone: string | null; exportFormat: ExportFormat },
  ): Observable<Project> {
    return this.http.put<Project>(`${this.base}/projects/${id}`, body);
  }
  /** 승인된 챕터를 파일로 받습니다. 저장은 saveBlob이 합니다. */
  exportProject(id: number, format: ExportFormat): Observable<Blob> {
    return this.http.get(`${this.base}/projects/${id}/export`, { params: { format }, responseType: 'blob' });
  }
  deleteProject(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/projects/${id}`);
  }

  // Story Bible
  // → BibleController ← StoryBiblePage
  /** 아직 없으면(404) 오류 대신 null을 돌려줍니다. */
  getBible(projectId: number): Observable<StoryBible | null> {
    return this.http.get<StoryBible>(`${this.base}/projects/${projectId}/bible`).pipe(nullOn404());
  }
  updateBible(
    projectId: number,
    body: { worldSetting: string | null; theme: string | null; tone: string | null; characters: Character[] },
  ): Observable<StoryBible> {
    return this.http.put<StoryBible>(`${this.base}/projects/${projectId}/bible`, body);
  }
  /** 아이디어(prompt)로 AI가 Bible 초안을 만듭니다. */
  generateBible(projectId: number, prompt: string): Observable<StoryBible> {
    return this.http.post<StoryBible>(`${this.base}/projects/${projectId}/bible/generate`, { prompt });
  }
  bibleVersions(projectId: number): Observable<BibleVersion[]> {
    return this.http.get<BibleVersion[]>(`${this.base}/projects/${projectId}/bible/versions`);
  }
  /** BIBLE_DRAFT → BIBLE_CONFIRMED */
  confirmBible(projectId: number): Observable<void> {
    return this.http.put<void>(`${this.base}/projects/${projectId}/bible/confirm`, null);
  }

  // Outline
  // → OutlineController ← OutlinePage
  /** 아직 없으면(404) null입니다. */
  getOutline(projectId: number): Observable<Outline | null> {
    return this.http.get<Outline>(`${this.base}/projects/${projectId}/outline`).pipe(nullOn404());
  }
  updateOutline(projectId: number, chapters: OutlineChapter[]): Observable<Outline> {
    return this.http.put<Outline>(`${this.base}/projects/${projectId}/outline`, { chapters });
  }
  /** 확정된 Bible로 AI가 챕터별 줄거리를 만듭니다. */
  generateOutline(projectId: number, chapterCount: number): Observable<Outline> {
    return this.http.post<Outline>(`${this.base}/projects/${projectId}/outline/generate`, { chapterCount });
  }
  /** OUTLINE_DRAFT → OUTLINE_CONFIRMED */
  confirmOutline(projectId: number): Observable<void> {
    return this.http.put<void>(`${this.base}/projects/${projectId}/outline/confirm`, null);
  }

  // Chapters (생성은 ChapterStream 사용)
  // → ChapterController ← ChapterWorkspacePage
  listChapters(projectId: number): Observable<Chapter[]> {
    return this.http.get<Chapter[]>(`${this.base}/projects/${projectId}/chapters`);
  }
  getChapter(id: number): Observable<Chapter> {
    return this.http.get<Chapter>(`${this.base}/chapters/${id}`);
  }
  updateChapter(id: number, body: { title: string | null; content: string | null }): Observable<Chapter> {
    return this.http.put<Chapter>(`${this.base}/chapters/${id}`, body);
  }
  /** 연속성 이슈의 인용 구간(evidence)만 제안대로 AI가 고칩니다. */
  reviseSpan(id: number, body: { evidence: string; suggestion: string }): Observable<Chapter> {
    return this.http.post<Chapter>(`${this.base}/chapters/${id}/revise`, body);
  }
  chapterVersions(id: number): Observable<ChapterVersion[]> {
    return this.http.get<ChapterVersion[]>(`${this.base}/chapters/${id}/versions`);
  }
  /** 사용자 승인. 고친 원고는 서버가 다시 요약·검증한 뒤 확정합니다. */
  confirmChapter(id: number): Observable<Chapter> {
    return this.http.put<Chapter>(`${this.base}/chapters/${id}/confirm`, null);
  }
}

/** "아직 만들지 않음"(404)을 빈 화면으로 다루기 위해 null로 바꿉니다. 다른 오류는 그대로 던집니다. */
function nullOn404<T>() {
  return catchError<T, Observable<T | null>>((e: unknown) =>
    e instanceof HttpErrorResponse && e.status === 404 ? of(null) : throwError(() => e),
  );
}

/**
 * 백엔드 ProblemDetail의 detail을 사용자 메시지로 꺼냅니다.
 * 거의 모든 화면이 실패 안내(스낵바·오류 문구)에 씁니다.
 */
export function errorMessage(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) return '서버에 연결할 수 없습니다.';
    return e.error?.detail ?? `요청에 실패했습니다 (${e.status})`;
  }
  return '알 수 없는 오류가 발생했습니다.';
}
