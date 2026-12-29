import {
  Component,
  DestroyRef,
  ElementRef,
  ViewEncapsulation,
  afterNextRender,
  effect,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Editor, Extension } from '@tiptap/core';
import { Markdown } from '@tiptap/markdown';
import { Plugin, PluginKey, TextSelection } from '@tiptap/pm/state';
import { Decoration, DecorationSet } from '@tiptap/pm/view';
import type { Node as ProseNode } from '@tiptap/pm/model';
import StarterKit from '@tiptap/starter-kit';

const quoteMarkKey = new PluginKey<DecorationSet>('sfQuoteMark');

// 인용문 강조 표시. 화면에만 칠하고 본문(Markdown)에는 남기지 않습니다. 글을 고치면 위치도 따라 옮깁니다.
const quoteMark = Extension.create({
  name: 'quoteMark',
  addProseMirrorPlugins() {
    return [
      new Plugin({
        key: quoteMarkKey,
        state: {
          init: () => DecorationSet.empty,
          apply(tr, old) {
            const next = tr.getMeta(quoteMarkKey) as DecorationSet | undefined;
            return next ?? old.map(tr.mapping, tr.doc);
          },
        },
        props: {
          decorations(state) {
            return quoteMarkKey.getState(state);
          },
        },
      }),
    ];
  },
});

interface ToolbarItem {
  icon: string;
  label: string;
  active?: (e: Editor) => boolean;
  run: (e: Editor) => void;
}

/**
 * TipTap 리치 텍스트 에디터 (기획서 §9.2). 입출력 형식은 Markdown입니다.
 * 저장 형식을 Markdown으로 정한 이유는 docs/trainings/2026-11-02_chapter-content-markdown.md를 보세요.
 * 연결: ChapterWorkspacePage(원고 편집), WorkEditPage(게시본 편집), WorkDetailPage(읽기 전용) → 이 컴포넌트
 */
@Component({
  selector: 'sf-rich-text-editor',
  imports: [MatButtonModule, MatIconModule, MatTooltipModule],
  encapsulation: ViewEncapsulation.None,
  template: `
    @if (editable()) {
      <div class="sf-rte-toolbar" role="toolbar" aria-label="서식">
        @for (item of items; track item.label) {
          <button
            mat-icon-button
            type="button"
            [class.is-active]="revision() >= 0 && isActive(item)"
            [matTooltip]="item.label"
            [attr.aria-label]="item.label"
            (click)="run(item)"
          >
            <mat-icon>{{ item.icon }}</mat-icon>
          </button>
        }
      </div>
    }
    <div #host class="sf-rte-content"></div>
  `,
  styles: `
    sf-rich-text-editor {
      display: flex;
      flex-direction: column;
      flex: 1;
      min-height: 0;
      border: 1px solid var(--sf-border);
      border-radius: var(--sf-radius);
      background: var(--sf-surface);
      overflow: hidden;
    }
    sf-rich-text-editor:focus-within {
      border-color: var(--sf-secondary);
    }
    .sf-rte-toolbar {
      display: flex;
      flex-wrap: wrap;
      gap: 2px;
      padding: 4px;
      border-bottom: 1px solid var(--sf-border);
    }
    .sf-rte-toolbar .is-active {
      background: color-mix(in srgb, var(--sf-secondary) 25%, transparent);
    }
    .sf-rte-content {
      flex: 1;
      min-height: 0;
      overflow-y: auto;
    }
    .sf-rte-content .ProseMirror {
      min-height: 100%;
      box-sizing: border-box;
      padding: 20px 24px;
      outline: none;
      line-height: 1.85;
      font-size: 16px;
      color: var(--sf-text);
    }
    .sf-rte-content .ProseMirror p {
      margin: 0 0 1em;
    }
    .sf-rte-content .ProseMirror blockquote {
      margin: 0 0 1em;
      padding-left: 12px;
      border-left: 3px solid var(--sf-border);
      color: var(--sf-text-muted);
    }
    .sf-quote-mark {
      background: color-mix(in srgb, var(--sf-accent) 55%, transparent);
      border-radius: 2px;
    }
  `,
})
export class RichTextEditorComponent {
  /** Markdown 본문. 입력이 바뀌면 에디터 내용을 교체합니다. */
  readonly value = input('');
  readonly editable = input(true);
  /** 사용자가 편집하면 Markdown을 내보냅니다. */
  readonly valueChange = output<string>();

  private readonly host = viewChild.required<ElementRef<HTMLElement>>('host');
  private editor?: Editor;
  // 편집기가 마지막으로 내보내거나 받은 값. 내가 낸 값이 입력으로 되돌아올 때 다시 채우지 않게 합니다.
  private lastMarkdown = '';
  /** 선택 위치가 바뀔 때 툴바 활성 표시를 다시 계산하기 위한 값 */
  protected readonly revision = signal(0);

  protected readonly items: ToolbarItem[] = [
    { icon: 'format_bold', label: '굵게', active: (e) => e.isActive('bold'), run: (e) => e.chain().focus().toggleBold().run() },
    { icon: 'format_italic', label: '기울임', active: (e) => e.isActive('italic'), run: (e) => e.chain().focus().toggleItalic().run() },
    {
      icon: 'title',
      label: '소제목',
      active: (e) => e.isActive('heading', { level: 2 }),
      run: (e) => e.chain().focus().toggleHeading({ level: 2 }).run(),
    },
    {
      icon: 'format_quote',
      label: '인용',
      active: (e) => e.isActive('blockquote'),
      run: (e) => e.chain().focus().toggleBlockquote().run(),
    },
    {
      icon: 'format_list_bulleted',
      label: '목록',
      active: (e) => e.isActive('bulletList'),
      run: (e) => e.chain().focus().toggleBulletList().run(),
    },
    { icon: 'undo', label: '실행 취소', run: (e) => e.chain().focus().undo().run() },
    { icon: 'redo', label: '다시 실행', run: (e) => e.chain().focus().redo().run() },
  ];

  constructor() {
    // TipTap은 실제 화면 요소가 있어야 하므로 첫 렌더링 뒤에 만듭니다.
    afterNextRender(() => this.create());
    inject(DestroyRef).onDestroy(() => this.editor?.destroy());

    effect(() => {
      const value = this.value();
      if (this.editor && value !== this.lastMarkdown) {
        this.lastMarkdown = value;
        this.editor.commands.setContent(value, { contentType: 'markdown', emitUpdate: false });
      }
    });
    effect(() => this.editor?.setEditable(this.editable(), false));
  }

  protected isActive(item: ToolbarItem): boolean {
    return !!this.editor && !!item.active?.(this.editor);
  }

  protected run(item: ToolbarItem): void {
    if (this.editor) item.run(this.editor);
  }

  /** 검증 리포트의 인용문을 본문에서 찾아 표시하고 그 위치로 이동합니다. */
  reveal(quote: string): boolean {
    const editor = this.editor;
    const needle = quote.trim();
    if (!editor || needle.length < 2) return false;
    // 전체 인용문을 못 찾으면 그중 가장 긴 줄로 다시 찾습니다.
    const found = locate(editor.state.doc, needle) ?? locate(editor.state.doc, longestLine(needle));
    if (!found) return false;
    const deco = DecorationSet.create(editor.state.doc, found.marks);
    editor.view.dispatch(
      editor.state.tr
        .setMeta(quoteMarkKey, deco)
        .setSelection(TextSelection.create(editor.state.doc, found.from, found.to))
        .scrollIntoView(),
    );
    editor.view.focus();
    return true;
  }

  /** TipTap 편집기를 만들고, 사용자가 고칠 때마다 Markdown을 valueChange로 내보냅니다. */
  private create(): void {
    this.lastMarkdown = this.value();
    this.editor = new Editor({
      element: this.host().nativeElement,
      extensions: [StarterKit, Markdown, quoteMark],
      content: this.lastMarkdown,
      contentType: 'markdown',
      editable: this.editable(),
      onUpdate: ({ editor }) => {
        this.lastMarkdown = editor.getMarkdown();
        this.valueChange.emit(this.lastMarkdown);
      },
      onTransaction: () => this.revision.update((r) => r + 1),
    });
  }
}

/** 여러 줄 인용문에서 8자 이상인 가장 긴 줄 */
function longestLine(quote: string): string {
  return quote
    .split(/\n+/)
    .map((line) => line.trim())
    .filter((line) => line.length >= 8)
    .sort((a, b) => b.length - a.length)[0] ?? '';
}

/** 본문의 글자 조각을 이어 붙여 인용문을 찾고, 문서 안의 위치로 되돌립니다. 굵게 등으로 나뉜 글도 찾습니다. */
function locate(doc: ProseNode, quote: string): { from: number; to: number; marks: Decoration[] } | null {
  if (!quote) return null;
  let cursor = 0;
  const slices: { start: number; from: number; text: string }[] = [];
  doc.descendants((node, pos) => {
    if (!node.isText || !node.text) return;
    slices.push({ start: cursor, from: pos, text: node.text });
    cursor += node.text.length;
  });
  const at = slices.map((slice) => slice.text).join('').indexOf(quote);
  if (at < 0) return null;
  const end = at + quote.length;
  const marks: Decoration[] = [];
  let from = 0;
  let to = 0;
  let seen = false;
  for (const slice of slices) {
    const overlapFrom = Math.max(slice.start, at);
    const overlapTo = Math.min(slice.start + slice.text.length, end);
    if (overlapFrom >= overlapTo) continue;
    const start = slice.from + (overlapFrom - slice.start);
    const stop = slice.from + (overlapTo - slice.start);
    if (!seen) from = start;
    seen = true;
    to = stop;
    marks.push(Decoration.inline(start, stop, { class: 'sf-quote-mark' }));
  }
  return seen ? { from, to, marks } : null;
}
