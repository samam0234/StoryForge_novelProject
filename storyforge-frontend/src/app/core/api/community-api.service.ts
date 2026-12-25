import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  Achievement,
  ActivityEntry,
  CloneMode,
  CloneNetwork,
  CommentView,
  Contributions,
  GuideReply,
  IssueBoard,
  ItemRole,
  LikeResponse,
  LinkType,
  PackageItemView,
  PackageLinkView,
  PackageRequest,
  PackageType,
  PageResponse,
  PostCard,
  PostCategory,
  PostDetail,
  NotificationView,
  PackageReportView,
  Profile,
  PublishBody,
  ReportAction,
  ReportReason,
  ReportStatus,
  ReportTargetType,
  ReportView,
  ShareChannel,
  ShareEntry,
  ShareGraph,
  UpdateWorkBody,
  UpstreamCompare,
  UserSummary,
  Visibility,
  WorkCard,
  WorkChapter,
  WorkCommit,
  WorkDetail,
  WorkGraph,
  WorkKind,
  ActivityReview,
  Suggestion,
  Collaborator,
  CommitTarget,
} from '../models/community';
import { ExportFormat, User } from '../models/models';

/**
 * 게시판, 작품, Clone, 공유, 패키지포지, 라운지, 프로필, 가이드챗 API
 * 연결: 커뮤니티 화면(board, lounge, issues, packages, profile, moderation, guide)과 프로젝트의 활동·게시·원본 비교 탭
 * → 이 클래스 → Spring Boot 컨트롤러. 구역마다 받는 컨트롤러를 적었습니다. 응답 타입은 models/community.ts에 있습니다.
 */
@Injectable({ providedIn: 'root' })
export class CommunityApi {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl;

  // 게시판·작품
  // → WorkController
  /** 게시판 목록. 종류·장르·검색어·정렬·페이지로 거릅니다 ← BoardPage */
  board(q: { kind: WorkKind; genre?: string; q?: string; sort?: string; page?: number; size?: number }): Observable<PageResponse<WorkCard>> {
    return this.http.get<PageResponse<WorkCard>>(`${this.base}/works`, { params: params(q) });
  }
  work(id: number): Observable<WorkDetail> {
    return this.http.get<WorkDetail>(`${this.base}/works/${id}`);
  }
  workChapter(id: number, number: number): Observable<WorkChapter> {
    return this.http.get<WorkChapter>(`${this.base}/works/${id}/chapters/${number}`);
  }
  /** 승인된 챕터를 작품으로 게시합니다 → ProjectCommunityController */
  publish(projectId: number, body: PublishBody): Observable<WorkCard> {
    return this.http.post<WorkCard>(`${this.base}/projects/${projectId}/publish`, body);
  }
  /** 작품 정보 수정. 패키지 정보(packageType, worldNote)도 같은 요청으로 고칩니다. */
  updateWork(id: number, body: UpdateWorkBody): Observable<WorkCard> {
    return this.http.put<WorkCard>(`${this.base}/works/${id}`, body);
  }
  /** 게시본 본문만 고칩니다. 프로젝트 원고는 바뀌지 않습니다. */
  editWorkChapter(id: number, number: number, body: { title: string | null; content: string; message: string | null }): Observable<WorkChapter> {
    return this.http.put<WorkChapter>(`${this.base}/works/${id}/chapters/${number}`, body);
  }
  /** 프로젝트의 현재 내용으로 게시본을 덮어씁니다. */
  syncWork(id: number, message: string | null): Observable<WorkCard> {
    return this.http.post<WorkCard>(`${this.base}/works/${id}/sync`, { message });
  }
  deleteWork(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/works/${id}`);
  }
  exportWork(id: number, format: ExportFormat): Observable<Blob> {
    return this.http.get(`${this.base}/works/${id}/export`, { params: { format }, responseType: 'blob' });
  }
  /** 추천은 PUT, 취소는 DELETE입니다. 바뀐 추천 수를 돌려받습니다. */
  like(id: number, liked: boolean): Observable<LikeResponse> {
    const url = `${this.base}/works/${id}/like`;
    return liked ? this.http.put<LikeResponse>(url, null) : this.http.delete<LikeResponse>(url);
  }

  // 작업 그래프
  // 작품은 WorkController, 프로젝트는 ProjectCommunityController
  workGraph(id: number): Observable<WorkGraph> {
    return this.http.get<WorkGraph>(`${this.base}/works/${id}/activity`);
  }
  projectGraph(projectId: number): Observable<WorkGraph> {
    return this.http.get<WorkGraph>(`${this.base}/projects/${projectId}/activity`);
  }
  /** 작업 기록 하나의 앞뒤 본문. ReviewDiffComponent가 비교해 보여 줍니다. */
  activityReview(projectId: number, eventId: number): Observable<ActivityReview> {
    return this.http.get<ActivityReview>(`${this.base}/projects/${projectId}/activity/${eventId}/review`);
  }
  /** 커서 앞뒤 본문을 보내 AI 이어쓰기 제안을 받습니다. 서버는 저장하지 않습니다 ← WorkEditPage.complete */
  completeChapter(workId: number, number: number, before: string, after: string): Observable<Suggestion> {
    return this.http.post<Suggestion>(`${this.base}/works/${workId}/chapters/${number}/complete`, { before, after });
  }

  // Clone
  // → WorkController (원본 비교는 ProjectCommunityController)
  /** 작품을 내 프로젝트로 복제합니다. mode는 가져올 범위(세계관·플롯·전체)입니다. */
  cloneWork(id: number, body: { mode: CloneMode; title: string | null }): Observable<{ projectId: number; mode: CloneMode; revision: number }> {
    return this.http.post<{ projectId: number; mode: CloneMode; revision: number }>(`${this.base}/works/${id}/clone`, body);
  }
  network(id: number): Observable<CloneNetwork> {
    return this.http.get<CloneNetwork>(`${this.base}/works/${id}/network`);
  }
  /** Clone한 프로젝트와 원본 최신 게시본을 챕터별로 비교합니다 ← ProjectUpstreamPage */
  upstream(projectId: number): Observable<UpstreamCompare> {
    return this.http.get<UpstreamCompare>(`${this.base}/projects/${projectId}/upstream`);
  }

  // 공유
  // → WorkController
  /** 공유 기록을 남기고 추적용 token을 받습니다 ← ShareDialog */
  share(id: number, body: { channel: ShareChannel; target: string | null }): Observable<{ share: ShareEntry; token: string }> {
    return this.http.post<{ share: ShareEntry; token: string }>(`${this.base}/works/${id}/shares`, body);
  }
  shares(id: number): Observable<ShareGraph> {
    return this.http.get<ShareGraph>(`${this.base}/works/${id}/shares`);
  }
  /** 공유 링크로 들어온 방문을 셉니다 ← WorkDetailPage.countShareVisit */
  visitShare(token: string): Observable<void> {
    return this.http.post<void>(`${this.base}/shares/${encodeURIComponent(token)}/visit`, null);
  }

  // 댓글
  // 작품 댓글과 수정·삭제는 WorkController, 게시글 댓글은 PostController ← CommentThreadComponent
  workComments(id: number): Observable<CommentView[]> {
    return this.http.get<CommentView[]>(`${this.base}/works/${id}/comments`);
  }
  addWorkComment(id: number, body: { content: string; parentId: number | null }): Observable<CommentView> {
    return this.http.post<CommentView>(`${this.base}/works/${id}/comments`, body);
  }
  postComments(id: number): Observable<CommentView[]> {
    return this.http.get<CommentView[]>(`${this.base}/posts/${id}/comments`);
  }
  addPostComment(id: number, body: { content: string; parentId: number | null }): Observable<CommentView> {
    return this.http.post<CommentView>(`${this.base}/posts/${id}/comments`, body);
  }
  editComment(id: number, content: string): Observable<CommentView> {
    return this.http.put<CommentView>(`${this.base}/comments/${id}`, { content });
  }
  deleteComment(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/comments/${id}`);
  }

  // 패키지포지
  // → PackageController ← PackageForgePage, 편입 요청은 MyWorksPage
  createPackage(body: {
    title: string;
    synopsis: string | null;
    genre: string | null;
    tags: string | null;
    packageType: PackageType;
    worldNote: string | null;
    visibility: Visibility;
    memberWorkIds: number[];
  }): Observable<WorkCard> {
    return this.http.post<WorkCard>(`${this.base}/packages`, body);
  }
  /** 다른 작가의 작품이면 PENDING으로 들어가고, 작가가 승인해야 독자에게 보입니다. */
  addPackageItem(id: number, body: { memberWorkId: number; role: ItemRole; note: string | null }): Observable<PackageItemView> {
    return this.http.post<PackageItemView>(`${this.base}/packages/${id}/items`, body);
  }
  updatePackageItem(id: number, itemId: number, body: { role: ItemRole; note: string | null }): Observable<PackageItemView> {
    return this.http.put<PackageItemView>(`${this.base}/packages/${id}/items/${itemId}`, body);
  }
  removePackageItem(id: number, itemId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/packages/${id}/items/${itemId}`);
  }
  reorderPackage(id: number, itemIds: number[]): Observable<void> {
    return this.http.put<void>(`${this.base}/packages/${id}/order`, { itemIds });
  }
  addPackageLink(id: number, body: { fromItemId: number; toItemId: number; type: LinkType; label: string | null }): Observable<PackageLinkView> {
    return this.http.post<PackageLinkView>(`${this.base}/packages/${id}/links`, body);
  }
  removePackageLink(id: number, linkId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/packages/${id}/links/${linkId}`);
  }
  packageRequests(): Observable<PackageRequest[]> {
    return this.http.get<PackageRequest[]>(`${this.base}/me/package-requests`);
  }
  /** 내 작품을 패키지에 넣겠다는 요청을 승인하거나 거절합니다. */
  decidePackageRequest(itemId: number, approve: boolean): Observable<void> {
    return this.http.put<void>(`${this.base}/me/package-requests/${itemId}`, { approve });
  }

  // 라운지
  // → PostController (userPosts는 UserController)
  posts(q: { category?: PostCategory; q?: string; page?: number; size?: number }): Observable<PageResponse<PostCard>> {
    return this.http.get<PageResponse<PostCard>>(`${this.base}/posts`, { params: params(q) });
  }
  userPosts(userId: number, page = 0, size = 20): Observable<PageResponse<PostCard>> {
    return this.http.get<PageResponse<PostCard>>(`${this.base}/users/${userId}/posts`, { params: { page, size } });
  }
  post(id: number): Observable<PostDetail> {
    return this.http.get<PostDetail>(`${this.base}/posts/${id}`);
  }
  createPost(body: { category: PostCategory; title: string; content: string }): Observable<PostCard> {
    return this.http.post<PostCard>(`${this.base}/posts`, body);
  }
  updatePost(id: number, body: { category: PostCategory; title: string; content: string }): Observable<PostCard> {
    return this.http.put<PostCard>(`${this.base}/posts/${id}`, body);
  }
  deletePost(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/posts/${id}`);
  }
  likePost(id: number, liked: boolean): Observable<LikeResponse> {
    const url = `${this.base}/posts/${id}/like`;
    return liked ? this.http.put<LikeResponse>(url, null) : this.http.delete<LikeResponse>(url);
  }

  // 이슈
  // → UserController ← IssuesPage, HomePage
  issues(): Observable<IssueBoard> {
    return this.http.get<IssueBoard>(`${this.base}/issues`);
  }

  // 프로필·계정
  // → UserController ← ProfilePage, AccountSettingsPage
  profile(userId: number): Observable<Profile> {
    return this.http.get<Profile>(`${this.base}/users/${userId}`);
  }
  userWorks(userId: number): Observable<WorkCard[]> {
    return this.http.get<WorkCard[]>(`${this.base}/users/${userId}/works`);
  }
  contributions(userId: number): Observable<Contributions> {
    return this.http.get<Contributions>(`${this.base}/users/${userId}/contributions`);
  }
  userActivity(userId: number, q: { date?: string; page?: number; size?: number }): Observable<PageResponse<ActivityEntry>> {
    return this.http.get<PageResponse<ActivityEntry>>(`${this.base}/users/${userId}/activity`, { params: params(q) });
  }
  achievements(userId: number): Observable<Achievement[]> {
    return this.http.get<Achievement[]>(`${this.base}/users/${userId}/achievements`);
  }
  myWorks(): Observable<WorkCard[]> {
    return this.http.get<WorkCard[]>(`${this.base}/me/works`);
  }
  updateProfile(body: { displayName: string; bio: string | null; website: string | null; avatarColor: string | null }): Observable<User> {
    return this.http.put<User>(`${this.base}/me/profile`, body);
  }
  changePassword(body: { currentPassword: string; newPassword: string }): Observable<void> {
    return this.http.put<void>(`${this.base}/me/password`, body);
  }
  deleteAccount(password: string): Observable<void> {
    return this.http.post<void>(`${this.base}/me/delete`, { password });
  }

  // 약관
  // → UserController ← TermsPage
  acceptTerms(): Observable<User> {
    return this.http.put<User>(`${this.base}/me/terms`, null);
  }

  // 신고·차단·관리
  // → ModerationController ← ReportDialog, AdminReportsPage, ProfilePage
  report(body: { targetType: ReportTargetType; targetId: number; reason: ReportReason; detail: string | null }): Observable<{ id: number; status: ReportStatus }> {
    return this.http.post<{ id: number; status: ReportStatus }>(`${this.base}/reports`, body);
  }
  block(userId: number, blocked: boolean): Observable<void> {
    const url = `${this.base}/users/${userId}/block`;
    return blocked ? this.http.put<void>(url, null) : this.http.delete<void>(url);
  }
  blockedUsers(): Observable<UserSummary[]> {
    return this.http.get<UserSummary[]>(`${this.base}/me/blocks`);
  }
  adminReports(status: ReportStatus, page: number): Observable<PageResponse<ReportView>> {
    return this.http.get<PageResponse<ReportView>>(`${this.base}/admin/reports`, { params: params({ status, page, size: 20 }) });
  }
  /** 관리자 처리: 숨김, 복원, 기각, 정지, 정지 해제 */
  decideReport(id: number, body: { action: ReportAction; note: string | null }): Observable<ReportView> {
    return this.http.put<ReportView>(`${this.base}/admin/reports/${id}`, body);
  }

  // 알림
  // → NotificationController ← NotificationBellComponent
  notifications(page: number): Observable<PageResponse<NotificationView>> {
    return this.http.get<PageResponse<NotificationView>>(`${this.base}/me/notifications`, { params: params({ page, size: 20 }) });
  }
  unreadNotifications(): Observable<{ count: number }> {
    return this.http.get<{ count: number }>(`${this.base}/me/notifications/unread-count`);
  }
  readNotification(id: number): Observable<NotificationView> {
    return this.http.put<NotificationView>(`${this.base}/me/notifications/${id}/read`, null);
  }
  readAllNotifications(): Observable<void> {
    return this.http.put<void>(`${this.base}/me/notifications/read-all`, null);
  }

  // 패키지 전체 검사
  // → PackageController ← PackageForgePage
  /** 저장된 마지막 검사 결과. 검사한 적이 없으면 null입니다. */
  packageContinuity(id: number): Observable<PackageReportView | null> {
    return this.http.get<PackageReportView | null>(`${this.base}/packages/${id}/continuity`);
  }
  /** 패키지 작품 사이의 설정 충돌을 AI로 새로 검사합니다. */
  runPackageContinuity(id: number): Observable<PackageReportView> {
    return this.http.post<PackageReportView>(`${this.base}/packages/${id}/continuity`, null);
  }

  // 원본 변경 가져오기
  // → ProjectCommunityController ← ProjectUpstreamPage
  /** 원본의 한 챕터로 내 챕터를 덮어씁니다. 갱신된 비교 결과를 돌려받습니다. */
  pullUpstreamChapter(projectId: number, number: number): Observable<UpstreamCompare> {
    return this.http.post<UpstreamCompare>(`${this.base}/projects/${projectId}/upstream/chapters/${number}/pull`, null);
  }
  /** 원고는 그대로 두고, 원본의 새 버전을 확인했다고 표시합니다. */
  acknowledgeUpstream(projectId: number): Observable<UpstreamCompare> {
    return this.http.put<UpstreamCompare>(`${this.base}/projects/${projectId}/upstream/acknowledge`, null);
  }

  // 가이드챗
  // → GuideController. 웹소켓(LiveChannel)이 안 될 때 쓰는 경로입니다 ← GuideChatComponent
  guide(message: string): Observable<GuideReply> {
    return this.http.post<GuideReply>(`${this.base}/guide/chat`, { message });
  }

  // 함께 쓰기와 작업 커밋 → CollaborationController ← CreatePage(초대), ProjectActivityPage, CommitFocusBanner
  invitations(): Observable<Collaborator[]> {
    return this.http.get<Collaborator[]>(`${this.base}/me/invitations`);
  }
  acceptInvitation(id: number): Observable<Collaborator> {
    return this.http.post<Collaborator>(`${this.base}/me/invitations/${id}/accept`, null);
  }
  declineInvitation(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/me/invitations/${id}`);
  }
  collaborators(projectId: number): Observable<Collaborator[]> {
    return this.http.get<Collaborator[]>(`${this.base}/projects/${projectId}/collaborators`);
  }
  invite(projectId: number, email: string): Observable<Collaborator> {
    return this.http.post<Collaborator>(`${this.base}/projects/${projectId}/collaborators`, { email });
  }
  removeCollaborator(projectId: number, userId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/projects/${projectId}/collaborators/${userId}`);
  }
  commits(projectId: number): Observable<WorkCommit[]> {
    return this.http.get<WorkCommit[]>(`${this.base}/projects/${projectId}/commits`);
  }
  commit(projectId: number, commitId: number): Observable<WorkCommit> {
    return this.http.get<WorkCommit>(`${this.base}/projects/${projectId}/commits/${commitId}`);
  }
  /** 작업 메모를 남깁니다. quote와 offset은 인용문과 그 안에서 강조할 범위입니다. */
  addCommit(projectId: number, body: {
    message: string;
    target: CommitTarget;
    chapterNumber?: number | null;
    startOffset?: number | null;
    endOffset?: number | null;
    quote?: string | null;
  }): Observable<WorkCommit> {
    return this.http.post<WorkCommit>(`${this.base}/projects/${projectId}/commits`, body);
  }
}

/** 값이 있는 항목만 쿼리로 보냅니다. */
function params(q: object): HttpParams {
  let p = new HttpParams();
  for (const [key, value] of Object.entries(q)) {
    if (value !== undefined && value !== null && value !== '') p = p.set(key, String(value));
  }
  return p;
}

/** Blob을 파일로 저장합니다 (프로젝트·작품 내보내기 공통). */
export function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

/** 사용자 입력을 파일 이름으로 쓸 수 있게 바꿉니다. */
export function safeFilename(title: string, ext: string): string {
  return `${title.replace(/[\\/:*?"<>|]/g, '_').trim() || 'storyforge'}.${ext}`;
}
