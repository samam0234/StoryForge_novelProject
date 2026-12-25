// 기획서 v1.2 §10 엔티티와 백엔드 DTO 기준

/** 프로젝트 파이프라인 상태 (기획서 §7.2). 이름과 순서를 바꾸지 않습니다. */
export type ProjectStatus =
  | 'BIBLE_DRAFT'
  | 'BIBLE_CONFIRMED'
  | 'OUTLINE_DRAFT'
  | 'OUTLINE_CONFIRMED'
  | 'CHAPTER_GENERATING'
  | 'CHAPTER_REVIEW'
  | 'COMPLETED';

/** 단계 순서와 이름 → PipelineStepperComponent, DashboardPage의 진행률 */
export const PIPELINE_STAGES: { status: ProjectStatus; label: string }[] = [
  { status: 'BIBLE_DRAFT', label: 'Bible 작성' },
  { status: 'BIBLE_CONFIRMED', label: 'Bible 확정' },
  { status: 'OUTLINE_DRAFT', label: 'Outline 작성' },
  { status: 'OUTLINE_CONFIRMED', label: 'Outline 확정' },
  { status: 'CHAPTER_GENERATING', label: '챕터 생성' },
  { status: 'CHAPTER_REVIEW', label: '챕터 검토' },
  { status: 'COMPLETED', label: '완료' },
];

/** 단계의 순서(0부터). 단계끼리 앞뒤를 비교할 때 씁니다. */
export function stageIndex(status: ProjectStatus): number {
  return PIPELINE_STAGES.findIndex((s) => s.status === status);
}

/** 단계의 한국어 이름 */
export function stageLabel(status: ProjectStatus): string {
  return PIPELINE_STAGES[stageIndex(status)]?.label ?? status;
}

export type ExportFormat = 'md' | 'txt' | 'docx' | 'pdf' | 'html' | 'epub' | 'odt' | 'rtf';

/** 프로젝트 형식: 장편 또는 단편 */
export type ProjectForm = 'LONG' | 'SHORT';

export const EXPORT_FORMATS: { value: ExportFormat; label: string }[] = [
  { value: 'md', label: 'Markdown (.md)' },
  { value: 'docx', label: 'Word (.docx)' },
  { value: 'pdf', label: 'PDF (.pdf)' },
  { value: 'txt', label: '텍스트 (.txt)' },
  { value: 'html', label: '웹 문서 (.html)' },
  { value: 'epub', label: '전자책 (.epub)' },
  { value: 'odt', label: 'OpenDocument (.odt)' },
  { value: 'rtf', label: '서식 있는 텍스트 (.rtf)' },
];

/** 백엔드 UpdateProjectRequest가 허용하는 모델과 같게 유지합니다. */
export const MODEL_OPTIONS: { value: string; label: string }[] = [
  { value: 'gemma4:e4b', label: '일반 · Gemma 4 E4B (Ollama)' },
  { value: 'claude-haiku-5-5', label: '강력 · Haiku 5.5 (high)' },
  { value: 'claude-sonnet-5-5', label: '강력 · Sonnet 5.5 (medium)' },
  { value: 'claude-opus-5-5', label: '강력 · Opus 5.5 (medium)' },
];

/** 로그인한 내 정보. AuthService가 세션에 보관합니다. */
export interface User {
  id: number;
  email: string;
  displayName: string;
  bio?: string | null;
  website?: string | null;
  avatarColor?: string | null;
  /** 관리자 (ADMIN_EMAILS 설정) */
  admin?: boolean;
  /** 현재 버전의 이용약관에 동의했는지 */
  termsAccepted?: boolean;
  emailVerified?: boolean;
}

/** 로그인·가입·갱신의 공통 응답 → AuthService.store */
export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  refreshToken?: string;
  refreshExpiresAt?: string;
  user: User;
}

/** 작업 중인 소설 프로젝트. 게시한 작품은 community.ts의 WorkCard입니다. */
export interface Project {
  id: number;
  title: string;
  genre: string | null;
  status: ProjectStatus;
  model: string | null;
  defaultTone: string | null;
  exportFormat: ExportFormat;
  totalChapters: number;
  confirmedChapters: number;
  form: ProjectForm;
  /** 게시한 작품 */
  workId: number | null;
  /** Clone 출처. 원본이 지워지면 ID만 비고 제목은 남습니다. */
  clonedFromWorkId: number | null;
  clonedFromTitle: string | null;
  cloneMode: string | null;
  manualChars: number;
  agentChars: number;
  createdAt: string;
  updatedAt: string;
  /** OWNER 또는 함께 쓰는 COLLABORATOR */
  role?: 'OWNER' | 'COLLABORATOR';
  coverUrl?: string | null;
}

/** 파이프라인 상태 → ProjectContext. nextChapterNumber는 다음에 생성·검토할 챕터입니다. */
export interface ProjectStatusInfo {
  projectId: number;
  status: ProjectStatus;
  totalChapters: number;
  confirmedChapters: number;
  nextChapterNumber: number | null;
}

export interface Character {
  id?: number | null;
  name: string;
  description: string | null;
  personality: string | null;
  relationships: string | null;
  currentState?: Record<string, unknown> | null;
}

/** 세계관·테마·톤·캐릭터 설정집 (기획서 §6.1) */
export interface StoryBible {
  projectId: number;
  worldSetting: string | null;
  theme: string | null;
  tone: string | null;
  version: number;
  updatedAt: string;
  characters: Character[];
}

/** 챕터 하나의 줄거리 계획 (기획서 §6.2) */
export interface OutlineChapter {
  order: number;
  title: string;
  beats: string[];
  characters: string[];
  goals: string | null;
  continuityPoints: string[];
}

export interface Outline {
  projectId: number;
  chapters: OutlineChapter[];
  updatedAt: string;
}

/** 연속성 이슈 하나. evidence는 본문 인용, reference는 근거 설정, suggestion은 수정 제안입니다. */
export interface ContinuityIssue {
  evidence?: string | null;
  reference?: string | null;
  suggestion?: string | null;
  type: string;
  description: string;
  severity: 'low' | 'medium' | 'high' | string;
}

/** 챕터 연속성 검증 결과 → ChapterWorkspacePage */
export interface ContinuityReport {
  issues: ContinuityIssue[];
  score: number;
  createdAt: string;
}

export type ChapterStatus = 'DRAFT' | 'CONFIRMED';

export interface Chapter {
  id: number;
  projectId: number;
  number: number;
  title: string | null;
  content: string | null;
  status: ChapterStatus;
  summary: string | null;
  generationContext: Record<string, unknown> | null;
  createdAt: string;
  continuityReport: ContinuityReport | null;
  /** 생성 뒤 고쳤거나 Clone한 원고. 승인할 때 다시 요약·검증합니다. */
  needsReview: boolean;
}

/** 챕터 이력. source는 AI 생성, 직접 수정, Clone 중 하나입니다. */
export interface ChapterVersion {
  version: number;
  source: 'GENERATED' | 'EDITED' | 'CLONED';
  title: string | null;
  content: string | null;
  createdAt: string;
}

/** 특정 시점의 Bible 내용. 이력 비교와 작품 상세의 세계관 탭에서 씁니다. */
export interface BibleSnapshot {
  worldSetting: string | null;
  theme: string | null;
  tone: string | null;
  characters: Omit<Character, 'id' | 'currentState'>[];
}

export interface BibleVersion {
  version: number;
  createdAt: string;
  snapshot: BibleSnapshot;
}
