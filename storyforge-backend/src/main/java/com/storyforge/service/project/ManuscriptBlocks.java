package com.storyforge.service.project;

import org.commonmark.node.*;
import org.commonmark.parser.Parser;

import java.util.ArrayList;
import java.util.List;

/**
 * 챕터 본문(Markdown)을 DOCX·PDF가 함께 쓰는 단순한 블록 구조로 바꿉니다.
 * TXT·HTML·EPUB·ODT·RTF도 같은 블록을 씁니다. 연결: ExportService → 이 클래스(commonmark 해석) → 형식별 작성기
 */
final class ManuscriptBlocks {

    enum Kind { TITLE, CHAPTER_HEADING, HEADING, PARAGRAPH, QUOTE, BULLET, SCENE_BREAK }

    /** 장면 구분선(---)을 글자로 나타내는 형식에서 쓰는 표시 */
    static final String SCENE_BREAK_MARK = "* * *";

    /** 굵게·기울임이 같은 글자 묶음 */
    record Span(String text, boolean bold, boolean italic) {
    }

    /** 문단 하나. kind로 모양을 정합니다. */
    record Block(Kind kind, List<Span> spans) {
    }

    private static final Parser PARSER = Parser.builder().build();

    private ManuscriptBlocks() {
    }

    /** 서식 없는 블록 하나 */
    static Block plain(Kind kind, String text) {
        return new Block(kind, List.of(new Span(text, false, false)));
    }

    /** Markdown 본문을 블록 목록으로 바꿉니다. */
    static List<Block> parse(String markdown) {
        List<Block> out = new ArrayList<>();
        children(PARSER.parse(markdown), Kind.PARAGRAPH, out);
        return out;
    }

    private static void children(Node parent, Kind kind, List<Block> out) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNext()) {
            block(n, kind, out);
        }
    }

    /** Markdown 노드 하나를 블록으로 바꿉니다. 인용과 목록은 안쪽 문단에 종류를 물려줍니다. */
    private static void block(Node node, Kind kind, List<Block> out) {
        if (node instanceof Heading) {
            out.add(new Block(Kind.HEADING, spans(node)));
        } else if (node instanceof Paragraph) {
            out.add(new Block(kind, spans(node)));
        } else if (node instanceof BlockQuote) {
            children(node, Kind.QUOTE, out);
        } else if (node instanceof ListBlock || node instanceof ListItem) {
            children(node, Kind.BULLET, out);
        } else if (node instanceof FencedCodeBlock code) {
            out.add(plain(kind, code.getLiteral().strip()));
        } else if (node instanceof IndentedCodeBlock code) {
            out.add(plain(kind, code.getLiteral().strip()));
        } else if (node instanceof HtmlBlock html) {
            // 원고의 태그도 글자로 남깁니다. 각 형식의 작성기가 이스케이프합니다.
            out.add(plain(kind, html.getLiteral().strip()));
        } else if (node instanceof ThematicBreak) {
            out.add(plain(Kind.SCENE_BREAK, SCENE_BREAK_MARK));
        }
    }

    private static List<Span> spans(Node block) {
        List<Span> out = new ArrayList<>();
        inline(block, false, false, out);
        return out;
    }

    /** 굵게·기울임 상태를 이어받으며 글자 묶음을 모읍니다. */
    private static void inline(Node parent, boolean bold, boolean italic, List<Span> out) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNext()) {
            if (n instanceof Text text) {
                out.add(new Span(text.getLiteral(), bold, italic));
            } else if (n instanceof Code code) {
                out.add(new Span(code.getLiteral(), bold, italic));
            } else if (n instanceof HtmlInline html) {
                out.add(new Span(html.getLiteral(), bold, italic));
            } else if (n instanceof SoftLineBreak) {
                out.add(new Span(" ", bold, italic));
            } else if (n instanceof HardLineBreak) {
                out.add(new Span("\n", bold, italic));
            } else if (n instanceof StrongEmphasis) {
                inline(n, true, italic, out);
            } else if (n instanceof Emphasis) {
                inline(n, bold, true, out);
            } else {
                inline(n, bold, italic, out);
            }
        }
    }
}
