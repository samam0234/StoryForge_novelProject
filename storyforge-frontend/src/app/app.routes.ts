import { Routes } from '@angular/router';
import { adminGuard, authGuard, guestGuard } from './core/auth/auth.guard';

/**
 * 주소 → 화면 연결표. 화면은 처음 열 때 따로 내려받습니다(loadComponent).
 * 연결: app.config.ts → 이 표 → ShellComponent의 router-outlet. 접근 제한은 auth.guard.ts의 가드가 맡습니다.
 */
export const routes: Routes = [
  // 메일 링크로 들어오는 화면이라 로그인 여부와 관계없이 열립니다.
  { path: 'account-mail', loadComponent: () => import('./features/auth/account-mail.page').then(m => m.AccountMailPage) },
  {
    path: 'login',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/login.page').then((m) => m.LoginPage),
  },
  {
    path: 'terms',
    loadComponent: () => import('./features/legal/terms.page').then((m) => m.TermsPage),
  },
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./features/home/home.page').then((m) => m.HomePage),
  },
  {
    path: 'projects',
    pathMatch: 'full',
    canActivate: [authGuard],
    loadComponent: () => import('./features/dashboard/dashboard.page').then((m) => m.DashboardPage),
  },
  // 게시판과 작품 읽기는 로그인 없이 볼 수 있습니다 (공유 링크).
  {
    path: 'board/:kind',
    loadComponent: () => import('./features/board/board.page').then((m) => m.BoardPage),
  },
  {
    path: 'works/:workId',
    loadComponent: () => import('./features/board/work-detail.page').then((m) => m.WorkDetailPage),
  },
  {
    path: 'create',
    loadComponent: () => import('./features/lounge/create.page').then((m) => m.CreatePage),
  },
  {
    path: 'posts/:postId',
    loadComponent: () => import('./features/lounge/post-detail.page').then((m) => m.PostDetailPage),
  },
  {
    path: 'issues',
    loadComponent: () => import('./features/issues/issues.page').then((m) => m.IssuesPage),
  },
  {
    path: 'users/:userId',
    loadComponent: () => import('./features/profile/profile.page').then((m) => m.ProfilePage),
  },
  {
    // 신고 관리. 관리자만 들어갑니다.
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () => import('./features/moderation/admin-reports.page').then((m) => m.AdminReportsPage),
  },
  {
    path: 'package-forge',
    canActivate: [authGuard],
    loadComponent: () => import('./features/packages/package-forge.page').then((m) => m.PackageForgePage),
  },
  {
    path: 'package-forge/:workId',
    canActivate: [authGuard],
    loadComponent: () => import('./features/packages/package-forge.page').then((m) => m.PackageForgePage),
  },
  {
    path: 'me/works',
    canActivate: [authGuard],
    loadComponent: () => import('./features/profile/my-works.page').then((m) => m.MyWorksPage),
  },
  {
    path: 'me/works/:workId/edit',
    canActivate: [authGuard],
    loadComponent: () => import('./features/profile/work-edit.page').then((m) => m.WorkEditPage),
  },
  {
    path: 'me/settings',
    canActivate: [authGuard],
    loadComponent: () => import('./features/profile/account-settings.page').then((m) => m.AccountSettingsPage),
  },
  {
    // 프로젝트 작업 공간. ProjectShellPage가 상단과 탭을 그리고, 아래 children이 탭 내용으로 들어갑니다.
    path: 'projects/:projectId',
    canActivate: [authGuard],
    loadComponent: () => import('./features/projects/project-shell.page').then((m) => m.ProjectShellPage),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'bible' },
      {
        path: 'bible',
        loadComponent: () => import('./features/story-bible/story-bible.page').then((m) => m.StoryBiblePage),
      },
      {
        path: 'outline',
        loadComponent: () => import('./features/outline/outline.page').then((m) => m.OutlinePage),
      },
      {
        path: 'settings',
        loadComponent: () => import('./features/projects/project-settings.page').then((m) => m.ProjectSettingsPage),
      },
      {
        path: 'chapters',
        loadComponent: () => import('./features/chapters/chapter-workspace.page').then((m) => m.ChapterWorkspacePage),
      },
      {
        path: 'activity',
        loadComponent: () => import('./features/projects/project-activity.page').then((m) => m.ProjectActivityPage),
      },
      {
        path: 'publish',
        loadComponent: () => import('./features/projects/project-publish.page').then((m) => m.ProjectPublishPage),
      },
      {
        path: 'upstream',
        loadComponent: () => import('./features/projects/project-upstream.page').then((m) => m.ProjectUpstreamPage),
      },
    ],
  },
  // 없는 주소는 메인으로 보냅니다.
  { path: '**', redirectTo: '' },
];
