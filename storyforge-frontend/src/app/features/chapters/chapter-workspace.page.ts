import { Component, DestroyRef, computed, effect, inject, signal, untracked, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Subscription, forkJoin } from 'rxjs';
import { ChapterStream } from '../../core/api/chapter-stream.service';
import { LiveChannel, ScoutDirection } from '../../core/api/live-channel.service';
import { StoryforgeApi, errorMessage } from '../../core/api/storyforge-api.service';
import { Chapter, ChapterVersion, OutlineChapter, StoryBible } from '../../core/models/models';
import { RichTextEditorComponent } from '../../shared/components/rich-text-editor/rich-text-editor.component';
import { VersionHistoryData, VersionHistoryDialog } from '../../shared/components/version-history/version-history.dialog';
import { ProjectContext } from '../projects/project-context';
import { LlmNoticeComponent } from '../guide/llm-notice.component';

/**
 * 챕터 워크스페이스 (기획서 §9.6 4번)
 * 좌: Outline + Bible 컨텍스트 / 중앙: 에디터(스트리밍) / 우: Continuity 리포트, 캐릭터 상태 / 하단: 승인·재생성
 * 연결: ProjectShellPage의 챕터 탭 → 이 화면
 * - 생성: ChapterStream(SSE) / 저장·승인·구간 수정·이력: StoryforgeApi / 장면 개척: LiveChannel(웹소켓)
 * - 받는 쪽: ChapterController → PipelineOrchestrator → FastAPI. 상태는 ProjectContext로 다른 탭과 공유합니다.
 */
@Component({
  selector: 'sf-chapter-workspace-page',
  imports: [
    FormsModule,
    MatButtonModule,
    MatExpansionModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatTooltipModule,
    RichTextEditorComponent,
    LlmNoticeComponent,
  ],
  template: `
    <sf-llm-notice />
    @if (!ready()) {
      <div class="sf-page">
        @if (ctx.status() && !ctx.is('OUTLINE_CONFIRMED', 'CHAPTER_GENERATING', 'CHAPTER_REVIEW', 'COMPLETED')) {
          <div class="sf-empty">Outline을 확정하면 챕터를 생성할 수 있습니다.</div>
        } @else {
          <mat-progress-bar mode="indeterminate" />
        }
      </div>
    } @else {
      <div class="workspace">
        <!-- 좌측: Outline + Bible 컨텍스트 -->
        <aside class="col left">
          <h3>챕터</h3>
          <ol class="chapter-nav">
            @for (o of outline(); track o.order) {
              <li>
                <button [class.selected]="o.order === selected()" (click)="select(o.order)" [disabled]="streaming()">
                  <mat-icon class="state">{{ stateIcon(o.order) }}</mat-icon>
                  <span>{{ o.order }}. {{ o.title }}</span>
                </button>
              </li>
            }
          </ol>

          @if (outlineChapter(); as oc) {
            <h3>Outline</h3>
            <div class="block">
              @if (oc.goals) {
                <p><strong>목표</strong> {{ oc.goals }}</p>
              }
              <ul>
                @for (b of oc.beats; track $index) {
                  <li>{{ b }}</li>
                }
              </ul>
              @if (oc.characters.length) {
                <p class="sf-muted">등장: {{ oc.characters.join(', ') }}</p>
              }
              @if (oc.continuityPoints.length) {
                <p class="sf-muted">연속성: {{ oc.continuityPoints.join(' / ') }}</p>
              }
            </div>
          }

          <mat-accordion displayMode="flat">
            <mat-expansion-panel class="ctx-panel">
              <mat-expansion-panel-header><mat-panel-title>Bible 컨텍스트</mat-panel-title></mat-expansion-panel-header>
              <p class="pre">{{ bible()?.worldSetting }}</p>
              <p class="sf-muted"><strong>테마</strong> {{ bible()?.theme }}</p>
              <p class="sf-muted"><strong>톤</strong> {{ bible()?.tone }}</p>
            </mat-expansion-panel>
          </mat-accordion>
        </aside>

        <!-- 중앙: 에디터 -->
        <section class="col center">
          <div class="sf-row center-head">
            <h2>{{ selected() }}장. {{ current()?.title || outlineChapter()?.title }}</h2>
            <span class="sf-spacer"></span>
            @if (current(); as c) {
              <span class="chip" [class.ok]="c.status === 'CONFIRMED'">{{ c.status === 'CONFIRMED' ? '확정' : '검토 중' }}</span>
            }
          </div>

          @if (streaming()) {
            <div class="writing"><span class="pulse"></span> AI writing...</div>
            <article class="stream">{{ streamText() }}</article>
          } @else if (current(); as c) {
            @if (editable()) {
              <mat-form-field appearance="outline" class="sf-full" subscriptSizing="dynamic">
                <mat-label>제목</mat-label>
                <input matInput [(ngModel)]="editTitle" (ngModelChange)="dirty.set(true)" />
              </mat-form-field>
              <sf-rich-text-editor #manuscript [value]="editContent" (valueChange)="onContentChange($event)" />
            } @else {
              <sf-rich-text-editor #manuscript [value]="c.content ?? ''" [editable]="false" />
            }
          } @else {
            <div class="sf-empty">
              @if (selected() === nextNumber()) {
                아직 생성되지 않은 챕터입니다. 아래에서 생성하세요.
              } @else {
                앞 챕터를 먼저 확정해야 이 챕터를 생성할 수 있습니다.
              }
            </div>
          }

          <footer class="sf-row actions">
            @if (ctx.is('CHAPTER_GENERATING') && !streaming()) {
              <span class="sf-muted">다른 곳에서 생성 중입니다. 잠시 후 새로고침하세요.</span>
            }
            <span class="sf-spacer"></span>
            @if (current() && !streaming()) {
              <button mat-button (click)="openHistory()"><mat-icon>history</mat-icon> 이력</button>
            }
            @if (editable() && dirty()) {
              <button mat-stroked-button (click)="saveEdit()" [disabled]="busy()"><mat-icon>save</mat-icon> 수정 저장</button>
            }
            @if (canGenerate()) {
              <button mat-stroked-button (click)="generate()">
                <mat-icon>{{ current() ? 'refresh' : 'auto_awesome' }}</mat-icon>
                {{ current() ? '재생성' : '챕터 생성' }}
              </button>
            }
            @if (streaming()) {
              <button mat-stroked-button (click)="stop()"><mat-icon>stop</mat-icon> 중단</button>
            }
            @if (canConfirm()) {
              <button mat-flat-button (click)="approve()" [disabled]="busy() || dirty()">
                <mat-icon>check_circle</mat-icon> 승인
              </button>
            }
          </footer>
        </section>

        <!-- 우측: Continuity + 캐릭터 상태 -->
        <aside class="col right">
          <h3>다음 장면</h3>
          <p class="sf-muted">{{ live.connected() ? '실시간 연결로 직전 장면을 잇습니다.' : '연결되면 직전 장면의 사실을 다음 문단으로 넘깁니다.' }}</p>
          <button mat-stroked-button type="button" (click)="scout()" [disabled]="scouting()">
            <mat-icon>explore</mat-icon> 장면 개척
          </button>
          @for (d of directions(); track d.title) {
            <article class="block">
              <p><strong>{{ d.title }}</strong></p>
              @if (d.opening) {
                <p>{{ d.opening }}</p>
              }
              <p>{{ d.causalLink }}</p>
              <p>{{ d.nextAction }}</p>
              @if (d.carry?.length) {
                  <p class="sf-muted">남길 사실: {{ d.carry?.join(' · ') }}</p>
              }
              <p class="sf-muted">{{ d.avoid }}</p>
            </article>
          }

          <h3>Continuity Check</h3>
          @if (current()?.needsReview) {
            <p class="stale" role="status">본문이 바뀌었습니다. 승인할 때 요약과 검증을 다시 하며, 아래 결과는 이전 본문 기준입니다.</p>
          }
          @if (current()?.continuityReport; as r) {
            <div class="score" [class.low]="r.score < 70">
              <span class="value">{{ r.score }}</span><span class="sf-muted">/ 100</span>
            </div>
            @if (!r.issues.length) {
              <p class="sf-muted">발견된 이슈가 없습니다.</p>
            }
            <ul class="issues">
              @for (i of r.issues; track $index) {
                <li [attr.data-severity]="i.severity">
                  <span class="sev">{{ i.severity }}</span>
                  <span class="type">{{ i.type }}</span>
                  <p>{{ i.description }}</p>
                  @if (i.evidence) {
                    <blockquote>{{ i.evidence }}</blockquote>
                    <button mat-button type="button" (click)="showEvidence(i.evidence)">본문에서 보기</button>
                  }
                  @if (i.reference) {
                    <p><strong>비교 근거</strong> {{ i.reference }}</p>
                  }
                  @if (i.suggestion) {
                    <p><strong>수정 제안</strong> {{ i.suggestion }}</p>
                  }
                  @if (i.evidence && i.suggestion && editable()) {
                    <button mat-button type="button" (click)="reviseSpan(i.evidence, i.suggestion)" [disabled]="busy()">이 구간만 수정</button>
                  }
                </li>
              }
            </ul>
          } @else {
            @if (current()) {
              <p class="sf-muted">이 프로젝트 기준의 검증 결과가 아직 없습니다. 승인할 때 검증합니다.</p>
            } @else {
              <p class="sf-muted">챕터를 생성하면 검증 결과가 여기에 표시됩니다.</p>
            }
          }

          <h3>캐릭터</h3>
          <ul class="chars">
            @for (c of bible()?.characters ?? []; track c.name) {
              <li [class.in-chapter]="outlineChapter()?.characters?.includes(c.name)">
                <strong>{{ c.name }}</strong>
                <span class="sf-muted">{{ c.personality }}</span>
              </li>
            }
          </ul>
        </aside>
      </div>
    }
  `,
  styles: `
    .workspace {
      display: grid;
      grid-template-columns: 280px minmax(0, 1fr) 300px;
      height: 100%;
      min-height: 420px;
    }
    .col {
      overflow-y: auto;
      padding: 16px;
      box-sizing: border-box;
    }
    .left,
    .right {
      background: var(--sf-surface);
      font-size: 14px;
    }
    .left {
      border-right: 1px solid var(--sf-border);
    }
    .right {
      border-left: 1px solid var(--sf-border);
    }
    h3 {
      font-size: 12px;
      letter-spacing: 0.06em;
      color: var(--sf-text-muted);
      margin: 16px 0 8px;
    }
    h3:first-child {
      margin-top: 0;
    }
    .chapter-nav {
      list-style: none;
      margin: 0;
      padding: 0;
    }
    .chapter-nav button {
      all: unset;
      display: flex;
      align-items: center;
      gap: 6px;
      width: 100%;
      box-sizing: border-box;
      padding: 6px 8px;
      border-radius: 6px;
      cursor: pointer;
    }
    .chapter-nav button:hover {
      background: var(--sf-surface-2);
    }
    .chapter-nav button.selected {
      background: color-mix(in srgb, var(--sf-secondary) 22%, transparent);
      font-weight: 600;
    }
    .state {
      font-size: 18px;
      width: 18px;
      height: 18px;
      color: var(--sf-text-muted);
    }
    .block ul {
      padding-left: 18px;
      margin: 4px 0;
    }
    .block {
      margin-top: 8px;
      padding: 8px;
      border-radius: 8px;
      background: var(--sf-surface-2);
    }
    .block p {
      margin: 4px 0;
    }
    .ctx-panel {
      background: var(--sf-surface-2);
      margin-top: 12px;
    }
    .pre {
      white-space: pre-wrap;
    }
    .center {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }
    .center-head h2 {
      margin: 0;
      font-size: 20px;
    }
    .chip {
      font-size: 12px;
      padding: 2px 10px;
      border-radius: 999px;
      background: color-mix(in srgb, var(--sf-accent) 20%, transparent);
    }
    .chip.ok {
      background: color-mix(in srgb, var(--sf-secondary) 25%, transparent);
    }
    .writing {
      display: flex;
      align-items: center;
      gap: 8px;
      color: var(--sf-accent);
      font-size: 13px;
    }
    .pulse {
      width: 8px;
      height: 8px;
      border-radius: 50%;
      background: var(--sf-accent);
      animation: pulse 1s infinite alternate;
    }
    @keyframes pulse {
      to {
        opacity: 0.2;
      }
    }
    .stream {
      flex: 1;
      white-space: pre-wrap;
      line-height: 1.85;
      font-size: 16px;
      padding: 20px 24px;
      border-radius: var(--sf-radius);
      background: var(--sf-surface);
      border: 1px solid var(--sf-border);
      color: var(--sf-text);
      overflow-y: auto;
    }
    .actions {
      padding-top: 4px;
    }
    .stale {
      margin: 0 0 8px;
      padding: 8px 10px;
      font-size: 13px;
      border-radius: 6px;
      border-left: 3px solid var(--sf-severity-medium);
      background: var(--sf-surface-2);
    }
    .score {
      display: flex;
      align-items: baseline;
      gap: 4px;
    }
    .score .value {
      font-size: 36px;
      font-weight: 700;
      color: var(--sf-emphasis);
    }
    .score.low .value {
      color: var(--sf-severity-high);
    }
    .issues,
    .chars {
      list-style: none;
      padding: 0;
      margin: 0;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    .issues li {
      padding: 8px 10px;
      border-radius: 6px;
      background: var(--sf-surface-2);
      border-left: 3px solid var(--sf-severity-low);
    }
    .issues li[data-severity='high'] {
      border-left-color: var(--sf-severity-high);
    }
    .issues li[data-severity='medium'] {
      border-left-color: var(--sf-severity-medium);
    }
    .issues p {
      margin: 4px 0 0;
    }
    .sev {
      font-size: 11px;
      font-weight: 700;
      margin-right: 6px;
    }
    .type {
      font-size: 12px;
      color: var(--sf-text-muted);
    }
    .chars li {
      display: flex;
      flex-direction: column;
      padding: 6px 8px;
      border-radius: 6px;
    }
    .chars li.in-chapter {
      background: color-mix(in srgb, var(--sf-secondary) 14%, transparent);
    }
  `,
})
export class ChapterWorkspacePage {
  protected readonly ctx = inject(ProjectContext);
  private readonly api = inject(StoryforgeApi);
  private readonly stream = inject(ChapterStream);
  protected readonly live = inject(LiveChannel);
  private readonly snack = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);

  protected readonly outline = signal<OutlineChapter[]>([]);
  protected readonly bible = signal<StoryBible | null>(null);
  protected readonly chapters = signal<Chapter[]>([]);
  protected readonly ready = signal(false);
  protected readonly selected = signal(1);
  protected readonly streaming = signal(false);
  protected readonly streamText = signal('');
  protected readonly busy = signal(false);
  protected readonly scouting = signal(false);
  protected readonly directions = signal<ScoutDirection[]>([]);
  protected readonly dirty = signal(false);
  protected editTitle = '';
  protected editContent = '';
  private streamSub?: Subscription;
  private readonly manuscript = viewChild<RichTextEditorComponent>('manuscript');
  // 재생성 전에 편집하던 초안. 생성이 실패하거나 중단되면 되돌립니다.
  private heldDraft: { title: string; content: string } | null = null;
  // 새 챕터가 저장됐으면 참. 이때는 이전 초안을 되돌리지 않습니다.
  private generationKept = false;

  // 서버가 알려 준 다음 차례의 챕터. 순서를 건너뛰어 생성할 수 없습니다.
  protected readonly nextNumber = computed(() => this.ctx.statusInfo()?.nextChapterNumber ?? null);
  protected readonly current = computed(() => this.chapters().find((c) => c.number === this.selected()) ?? null);
  protected readonly outlineChapter = computed(() => this.outline().find((o) => o.order === this.selected()) ?? null);
  // 아래 세 조건은 버튼 표시용입니다. 실제 허용 여부는 서버의 상태 머신이 다시 확인합니다.
  protected readonly editable = computed(
    () => this.ctx.is('CHAPTER_REVIEW') && this.current()?.status === 'DRAFT' && !this.streaming(),
  );
  protected readonly canGenerate = computed(
    () => this.ctx.is('OUTLINE_CONFIRMED', 'CHAPTER_REVIEW') && this.selected() === this.nextNumber() && !this.streaming(),
  );
  protected readonly canConfirm = computed(
    () => this.ctx.is('CHAPTER_REVIEW') && this.current()?.status === 'DRAFT' && !this.streaming(),
  );

  constructor() {
    inject(DestroyRef).onDestroy(() => this.streamSub?.unsubscribe());

    effect(() => {
      const id = this.ctx.projectId();
      // Outline을 확정한 뒤에만 열리며, 처음 한 번만 전체를 읽고 차례인 챕터를 고릅니다.
      const ok = this.ctx.is('OUTLINE_CONFIRMED', 'CHAPTER_GENERATING', 'CHAPTER_REVIEW', 'COMPLETED');
      if (id == null || !ok || untracked(this.ready)) return;
      forkJoin([this.api.getOutline(id), this.api.getBible(id), this.api.listChapters(id)]).subscribe({
        next: ([o, b, list]) => {
          this.outline.set(o?.chapters ?? []);
          this.bible.set(b);
          this.chapters.set(list);
          this.select(this.nextNumber() ?? list.at(-1)?.number ?? 1);
          this.ready.set(true);
        },
        error: (e) => this.toast(e),
      });
    });
  }

  /** 챕터 목록 아이콘: 확정, 초안, 다음 차례, 아직 아님 */
  protected stateIcon(n: number): string {
    const c = this.chapters().find((x) => x.number === n);
    if (c?.status === 'CONFIRMED') return 'check_circle';
    if (c) return 'edit_note';
    return n === this.nextNumber() ? 'radio_button_checked' : 'radio_button_unchecked';
  }

  protected select(n: number): void {
    if (this.dirty() && !confirm('저장하지 않은 수정이 있습니다. 이동할까요?')) return;
    this.selected.set(n);
    this.resetEdit();
  }

  /** 다음 장면의 방향 제안을 받아 보여 줍니다. 원고와 상태는 바꾸지 않습니다. */
  protected scout(): void {
    const id = this.ctx.projectId();
    if (id == null || this.scouting()) return;
    this.scouting.set(true);
    void this.live.whenOpen(1200).then(
      (opened) => {
        if (!opened) {
          this.scouting.set(false);
          this.snack.open('실시간 연결이 없습니다. 백엔드와 AI 서버를 확인하세요.', undefined, { duration: 4000 });
          return;
        }
        return this.live.scout(id).then(
          (result) => {
            this.directions.set(result.directions ?? []);
            this.scouting.set(false);
          },
          (error: unknown) => {
            this.scouting.set(false);
            this.snack.open(error instanceof Error ? error.message : '장면 개척에 실패했습니다.', undefined, { duration: 4000 });
          },
        );
      },
      () => {
        this.scouting.set(false);
        this.snack.open('실시간 연결이 없습니다. 백엔드와 AI 서버를 확인하세요.', undefined, { duration: 4000 });
      },
    );
  }

  /** 챕터를 생성하거나 다시 생성합니다. 토큰은 streamText에 쌓고, done이 오면 저장된 챕터로 바꿉니다. */
  protected generate(): void {
    const id = this.ctx.projectId();
    const n = this.selected();
    if (id == null) return;
    if (this.current() && !confirm('현재 초안을 버리고 다시 생성할까요? 생성이 끝나면 이전 초안은 이력에 남고, 실패하면 편집 중인 초안을 되돌립니다.')) return;

    this.heldDraft = { title: this.editTitle, content: this.editContent };
    this.generationKept = false;
    this.streaming.set(true);
    this.streamText.set('');
    this.streamSub = this.stream.generate(id, n).subscribe({
      next: (ev) => {
        if (ev.type === 'token') {
          this.streamText.update((t) => t + ev.text);
        } else if (ev.type === 'done') {
          this.generationKept = true;
          this.heldDraft = null;
          this.chapters.update((l) => [...l.filter((c) => c.number !== ev.chapter.number), ev.chapter]);
          this.resetEdit();
        } else {
          this.toast(ev.message);
          this.restoreDraft();
        }
      },
      complete: () => this.endStream(),
      error: () => {
        this.restoreDraft();
        this.endStream();
      },
    });
    // 상태가 CHAPTER_GENERATING으로 바뀐 것을 반영
    setTimeout(() => this.ctx.refresh(), 300);
  }

  /** 구독을 끊어 생성 요청을 취소하고 이전 초안을 되돌립니다. */
  protected stop(): void {
    this.streamSub?.unsubscribe();
    this.restoreDraft();
    this.endStream();
  }

  /** 연속성 이슈의 인용문을 편집기에서 찾아 표시합니다 → RichTextEditorComponent.reveal */
  protected showEvidence(quote: string): void {
    if (!this.manuscript()?.reveal(quote)) {
      this.snack.open('본문에서 그 문장을 찾지 못했습니다.', undefined, { duration: 3000 });
    }
  }

  /** 이슈의 인용 구간만 AI가 고칩니다. 저장된 원고를 기준으로 고치므로 저장하지 않은 수정이 있으면 막습니다. */
  protected reviseSpan(evidence: string, suggestion: string): void {
    const chapter = this.current();
    if (!chapter || this.busy()) return;
    if (this.dirty()) {
      this.snack.open('저장하지 않은 수정이 있습니다. 저장한 뒤 구간을 수정하세요.', undefined, { duration: 4000 });
      return;
    }
    if (!confirm('이 인용 구간만 제안대로 바꿉니다. 승인은 직접 해야 합니다.')) return;
    this.busy.set(true);
    this.api.reviseSpan(chapter.id, { evidence, suggestion }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.replace(updated);
        this.snack.open('해당 구간만 바꿔 두었습니다. 검토 후 승인하세요.', undefined, { duration: 3000 });
      },
      error: (e) => {
        this.busy.set(false);
        this.toast(e);
      },
    });
  }

  /** 생성·수정 이력 비교 (기획서 §6.4). 불러오면 편집기에 채우기만 하고 저장은 사용자가 합니다. */
  protected openHistory(): void {
    const c = this.current();
    if (!c) return;
    this.api.chapterVersions(c.id).subscribe({
      next: (versions) => {
        const data: VersionHistoryData<ChapterVersion> = {
          title: `${c.number}장 이력`,
          canRestore: this.editable(),
          versions: versions.map((v) => ({
            version: v.version,
            label: v.source === 'GENERATED' ? 'AI 생성' : v.source === 'CLONED' ? '원본에서 Clone' : '직접 수정',
            createdAt: v.createdAt,
            text: v.content ?? '',
            payload: v,
          })),
        };
        this.dialog
          .open(VersionHistoryDialog, { data, width: '900px', maxWidth: '95vw' })
          .afterClosed()
          .subscribe((restored?: ChapterVersion) => {
            if (!restored) return;
            this.editTitle = restored.title ?? '';
            this.editContent = restored.content ?? '';
            this.dirty.set(true);
          });
      },
      error: (e) => this.toast(e),
    });
  }

  /** 편집한 제목과 본문을 저장합니다. 서버가 이력을 남기고 재검증 대상으로 표시합니다. */
  protected saveEdit(): void {
    const c = this.current();
    if (!c) return;
    this.busy.set(true);
    this.api.updateChapter(c.id, { title: this.editTitle, content: this.editContent }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.replace(updated);
        this.snack.open('저장했습니다.', undefined, { duration: 2000 });
      },
      error: (e) => {
        this.busy.set(false);
        this.toast(e);
      },
    });
  }

  /** 사용자 승인. Continuity 경고가 있으면 한 번 더 확인합니다 (검증 결과를 무시하고 통과시키지 않음). */
  protected approve(): void {
    const c = this.current();
    if (!c) return;
    // 다시 검증할 원고의 이전 결과로는 묻지 않습니다. 서버가 새 결과로 판단합니다.
    const high = c.needsReview ? 0 : (c.continuityReport?.issues.filter((i) => i.severity === 'high').length ?? 0);
    if (high && !confirm(`심각한 연속성 이슈가 ${high}건 있습니다. 그래도 승인할까요?`)) return;
    this.busy.set(true);
    this.api.confirmChapter(c.id).subscribe({
      next: (confirmed) => {
        this.busy.set(false);
        this.replace(confirmed);
        this.ctx.refresh();
        // 마지막 장이 아니면 다음 장으로 넘어갑니다.
        if (confirmed.number < this.outline().length) this.select(confirmed.number + 1);
        this.snack.open(`${confirmed.number}장을 승인했습니다.`, undefined, { duration: 2500 });
      },
      error: (e) => {
        this.busy.set(false);
        this.toast(e);
        // 재검증 결과가 저장되었을 수 있어 리포트를 다시 읽습니다.
        this.api.getChapter(c.id).subscribe((fresh) => this.replace(fresh));
      },
    });
  }

  /** 생성이 끝나거나 중단됐을 때 공통 정리. 서버의 새 상태를 다시 읽습니다. */
  private endStream(): void {
    this.streaming.set(false);
    this.streamSub = undefined;
    this.ctx.refresh();
  }

  /** 새 챕터가 저장되지 않았을 때만 편집하던 초안을 되돌리고, 저장본과 다르면 수정됨으로 표시합니다. */
  private restoreDraft(): void {
    const held = this.heldDraft;
    this.heldDraft = null;
    if (this.generationKept || !held?.content) return;
    this.editTitle = held.title;
    this.editContent = held.content;
    const saved = this.current();
    this.dirty.set((saved?.title ?? '') !== held.title || (saved?.content ?? '') !== held.content);
    this.snack.open('생성이 끝나지 않아 이전 초안을 되돌려 두었습니다.', undefined, { duration: 4000 });
  }

  /** 서버가 돌려준 챕터로 목록과 편집 칸을 바꿉니다. */
  private replace(c: Chapter): void {
    this.chapters.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    this.resetEdit();
  }

  protected onContentChange(markdown: string): void {
    this.editContent = markdown;
    this.dirty.set(true);
  }

  /** 편집 칸을 저장된 내용으로 되돌리고 수정됨 표시를 지웁니다. */
  private resetEdit(): void {
    const c = this.current();
    this.editTitle = c?.title ?? '';
    this.editContent = c?.content ?? '';
    this.dirty.set(false);
  }

  private toast(e: unknown): void {
    this.snack.open(typeof e === 'string' ? e : errorMessage(e), '닫기', { duration: 4000 });
  }
}
