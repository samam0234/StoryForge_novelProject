import { Project } from '../../core/models/models';

/**
 * 지금 이어서 할 일. 판단은 백엔드가 준 상태만 보고 합니다. 메인 페이지와 내 프로젝트가 함께 씁니다.
 * 연결: HomePage, DashboardPage → 이 함수 → 프로젝트의 Bible·Outline·챕터·게시 탭 또는 작품 화면
 */
export function nextStep(p: Project): { label: string; link: unknown[] } {
  const base = ['/projects', p.id];
  switch (p.status) {
    case 'BIBLE_DRAFT':
      return { label: 'Bible 작성', link: [...base, 'bible'] };
    case 'BIBLE_CONFIRMED':
    case 'OUTLINE_DRAFT':
      return { label: 'Outline 작성', link: [...base, 'outline'] };
    case 'OUTLINE_CONFIRMED':
      return { label: '첫 챕터 생성', link: [...base, 'chapters'] };
    case 'CHAPTER_GENERATING':
      return { label: '생성 확인', link: [...base, 'chapters'] };
    case 'CHAPTER_REVIEW':
      return { label: `${p.confirmedChapters + 1}장 검토`, link: [...base, 'chapters'] };
    default:
      return p.workId ? { label: '작품 보기', link: ['/works', p.workId] } : { label: '게시하기', link: [...base, 'publish'] };
  }
}
