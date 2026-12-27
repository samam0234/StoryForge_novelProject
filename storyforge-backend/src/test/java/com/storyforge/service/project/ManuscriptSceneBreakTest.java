package com.storyforge.service.project;

import com.storyforge.service.project.ExportService.Manuscript;
import com.storyforge.service.project.ExportService.ManuscriptChapter;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

/** 원고의 장면 구분선(---)이 모든 내보내기 형식에 남는지 확인합니다. DB 없이 실행합니다. */
class ManuscriptSceneBreakTest {

    private final ExportService exports =
            new ExportService(null, null, new ManuscriptDocxWriter(), new ManuscriptPdfWriter());
    private final Manuscript manuscript = new Manuscript("구분선", "작가",
            List.of(new ManuscriptChapter("1장. 시작", "- 목록\n\n앞 장면\n\n---\n\n뒤 장면")));

    @Test
    void 텍스트와_웹_형식에_구분선이_순서대로_남는다() {
        assertThat(string("md")).containsSubsequence("앞 장면", "---", "뒤 장면");
        assertThat(string("txt")).containsSubsequence("앞 장면", "* * *", "뒤 장면");
        assertThat(string("html")).containsSubsequence("</ul>", "앞 장면", "<hr/>", "뒤 장면");
        assertThat(string("rtf")).contains("\\pard\\qc\\sa160 * * *\\par");
    }

    @Test
    void 전자책과_ODT에_구분선이_순서대로_남는다() throws IOException {
        assertThat(entry("epub", "OEBPS/ch1.xhtml")).containsSubsequence("앞 장면", "<hr/>", "뒤 장면");
        assertThat(entry("odt", "content.xml"))
                .containsSubsequence("style:name=\"SfSceneBreak\"", "앞 장면", "\"SfSceneBreak\">* * *<", "뒤 장면");
    }

    @Test
    void 워드와_PDF에_구분선이_순서대로_남는다() throws IOException {
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(bytes("docx")))) {
            assertThat(doc.getParagraphs()).extracting(p -> p.getText()).containsSubsequence("앞 장면", "* * *", "뒤 장면");
            assertThat(doc.getParagraphs()).filteredOn(p -> p.getText().equals("* * *"))
                    .singleElement().satisfies(p -> assertThat(p.getAlignment()).isEqualTo(ParagraphAlignment.CENTER));
        }
        try (PdfReader pdf = new PdfReader(bytes("pdf"))) {
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                text.append(new PdfTextExtractor(pdf).getTextFromPage(page));
            }
            assertThat(text.toString()).containsSubsequence("앞 장면", "* * *", "뒤 장면");
        }
    }

    /** 빈 dc:creator는 EPUB 규격 위반이라 epubcheck가 오류로 봅니다. */
    @Test
    void 필명이_비어_있으면_전자책에_작가_항목을_넣지_않는다() throws IOException {
        assertThat(entry("epub", "OEBPS/content.opf")).contains("<dc:creator>작가</dc:creator>");
        for (String author : new String[]{null, "", " "}) {
            byte[] book = exports.render(new Manuscript("제목", author, manuscript.chapters()), "epub").bytes();
            assertThat(entry(book, "OEBPS/content.opf")).doesNotContain("dc:creator");
        }
    }

    private byte[] bytes(String format) {
        return exports.render(manuscript, format).bytes();
    }

    private String string(String format) {
        return new String(bytes(format), StandardCharsets.UTF_8);
    }

    private String entry(String format, String name) throws IOException {
        return entry(bytes(format), name);
    }

    private static String entry(byte[] file, String name) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file))) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                if (e.getName().equals(name)) {
                    return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new AssertionError(name + " 없음");
    }
}
