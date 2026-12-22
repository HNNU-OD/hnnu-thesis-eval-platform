package com.hnnu.thesiseval.checker;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档文本抽取：DOCX（保留段落顺序与表格）、DOC（HWPF）、PDF（PDFBox）。
 */
@Service
public class TextExtractor {

    public record ExtractResult(String text, List<String> lines, boolean supported, String warning) {}

    public ExtractResult extract(Path file) {
        String ext = com.hnnu.thesiseval.storage.FileStorageService.extension(file.getFileName().toString());
        try {
            if ("docx".equals(ext)) return extractDocx(file);
            if ("doc".equals(ext)) return extractDoc(file);
            if ("pdf".equals(ext)) return extractPdf(file);
            return new ExtractResult("", List.of(), false, "不支持的文件类型：" + ext);
        } catch (Exception e) {
            return new ExtractResult("", List.of(), false, "文件内容无法识别：" + e.getMessage());
        }
    }

    private ExtractResult extractDocx(Path file) throws Exception {
        List<String> lines = new ArrayList<>();
        try (InputStream in = Files.newInputStream(file); XWPFDocument doc = new XWPFDocument(in)) {
            for (IBodyElement el : doc.getBodyElements()) {
                if (el instanceof XWPFParagraph p) {
                    String t = p.getText();
                    if (t != null && !t.isBlank()) lines.add(t.trim());
                } else if (el instanceof XWPFTable table) {
                    for (XWPFTableRow row : table.getRows()) {
                        StringBuilder sb = new StringBuilder();
                        for (XWPFTableCell cell : row.getTableCells()) {
                            String t = cell.getText();
                            if (t != null && !t.isBlank()) {
                                if (sb.length() > 0) sb.append(" | ");
                                sb.append(t.replace('\n', ' ').trim());
                            }
                        }
                        if (sb.length() > 0) lines.add(sb.toString());
                    }
                }
            }
        }
        return new ExtractResult(String.join("\n", lines), lines, true, null);
    }

    private ExtractResult extractDoc(Path file) throws Exception {
        try (InputStream in = Files.newInputStream(file); HWPFDocument doc = new HWPFDocument(in)) {
            WordExtractor extractor = new WordExtractor(doc);
            String text = extractor.getText();
            List<String> lines = new ArrayList<>();
            if (text != null) {
                for (String line : text.split("\\r?\\n")) {
                    if (!line.isBlank()) lines.add(line.trim());
                }
            }
            return new ExtractResult(String.join("\n", lines), lines, true,
                    "旧版 .doc 格式仅支持文本级检查，无法读取字体字号等排版信息，建议另存为 .docx 后重新检测");
        }
    }

    private ExtractResult extractPdf(Path file) throws Exception {
        try (PDDocument doc = Loader.loadPDF(file.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(doc);
            List<String> lines = new ArrayList<>();
            if (text != null) {
                for (String line : text.split("\\r?\\n")) {
                    if (!line.isBlank()) lines.add(line.trim());
                }
            }
            return new ExtractResult(String.join("\n", lines), lines, true,
                    "PDF 格式仅支持文本级检查（章节、引用、标点等），无法读取字体字号与段落排版，建议同时上传 .docx 以完成完整格式检查");
        }
    }
}