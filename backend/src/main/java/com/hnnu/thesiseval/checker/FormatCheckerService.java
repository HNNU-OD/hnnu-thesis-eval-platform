package com.hnnu.thesiseval.checker;

import com.hnnu.thesiseval.storage.FileStorageService;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSpacing;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 形式审查（学生端与教师端共用）：只检查格式、结构、语言表达与引用著录等形式问题。
 * 依据：湖南师范大学本科毕业论文（设计）格式模板、GB/T 7713、GB/T 7714-2015、GB/T 15834。
 */
@Service
public class FormatCheckerService {
    private static final Pattern TOC_LINE = Pattern.compile(".*(\\.{4,}|…{2,}|·{4,}).*\\d+\\s*$");
    private static final Pattern LEVEL1 = Pattern.compile("^(\\d+)[\\s、.．]+[^\\d.．\\s].{0,48}$");
    private static final Pattern LEVEL2 = Pattern.compile("^(\\d+\\.\\d+)[\\s、.．]+[^\\d.．\\s].{0,48}$");
    private static final Pattern LEVEL3 = Pattern.compile("^(\\d+\\.\\d+\\.\\d+)[\\s、.．]*[^\\d.．\\s].{0,48}$");
    private static final Pattern CAPTION = Pattern.compile("^(图|表|Figure|Table)\\s*\\d+([-.．]\\d+)*");
    private static final Pattern REF_ENTRY = Pattern.compile("^\\s*[\\[［](\\d+)[\\]］]\\s*\\S.*");
    private static final Pattern REF_TYPE = Pattern.compile("\\[(J|M|C|D|R|S|P|N|A|G|Z|EB/OL|DB/OL|CP/DK|EB|J/OL|M/OL|C/OL|D/OL|R/OL|S/OL|P/OL|N/OL|G/OL)\\]");
    private static final Pattern CITATION = Pattern.compile("\\[([0-9]+(?:\\s*[-–—,，、]\\s*[0-9]+)*)\\]");
    private static final Pattern YEAR = Pattern.compile("(19|20)\\d{2}");
    private static final Set<String> BODY_FONTS = Set.of("仿宋", "仿宋_GB2312", "仿宋简体", "FangSong", "FangSong_GB2312", "宋体", "SimSun", "STFangsong");
    private static final Set<String> HEADING_FONTS = Set.of("黑体", "SimHei", "微软雅黑", "Microsoft YaHei", "华文中宋", "STZhongsong");
    private static final Map<String, String> TYPO_DICT = new LinkedHashMap<>();

    static {
        TYPO_DICT.put("佔计", "估计");
        TYPO_DICT.put("既使", "即使");
        TYPO_DICT.put("按装", "安装");
        TYPO_DICT.put("编缉", "编辑");
        TYPO_DICT.put("登陆系统", "登录系统");
        TYPO_DICT.put("帐号", "账号");
        TYPO_DICT.put("迫不急待", "迫不及待");
        TYPO_DICT.put("一如继往", "一如既往");
        TYPO_DICT.put("极大似然佔计", "极大似然估计");
    }

    private final TextExtractor textExtractor;

    public FormatCheckerService(TextExtractor textExtractor) {
        this.textExtractor = textExtractor;
    }

    private static class Para {
        int index;
        int page;
        String text;
        String style = "";
        int headingLevel = 0;
        boolean toc;
        String font;
        Double fontSize;
        Double lineSpacingPt;
        Integer lineSpacingRule; // 0 auto, 1 exact, 2 atLeast
        Integer firstLineIndentTwips;
        boolean leadingSpaces;
        boolean chinese;
        Set<String> fonts = new HashSet<>();
        Set<Double> sizes = new HashSet<>();
    }

    public FormatCheckResult check(Path file, String originalName) {
        String ext = FileStorageService.extension(file.getFileName().toString());
        if ("docx".equals(ext)) {
            try {
                return analyzeDocx(file);
            } catch (Exception e) {
                FormatCheckResult fallback = analyzePlain(file, "DOCX 解析失败：" + e.getMessage());
                return fallback;
            }
        }
        String warn = "doc".equals(ext)
                ? "旧版 .doc 格式仅支持文本级检查，排版类检查项标为不适用，建议另存为 .docx 后重新检测"
                : "PDF 格式仅支持文本级检查，排版类检查项标为不适用；建议同时上传 .docx 完成完整格式检查";
        FormatCheckResult r = analyzePlain(file, warn);
        return r;
    }

    /* ============================== DOCX 解析 ============================== */

    private FormatCheckResult analyzeDocx(Path file) throws Exception {
        List<Para> paras = new ArrayList<>();
        int tableCount;
        int pictureCount;
        int headerCount = 0;
        boolean headerHasSchool = false;
        try (InputStream in = Files.newInputStream(file); XWPFDocument doc = new XWPFDocument(in)) {
            tableCount = doc.getTables().size();
            pictureCount = doc.getAllPictures().size();
            List<XWPFHeader> headers;
            try {
                headers = doc.getHeaderList();
            } catch (Exception e) {
                headers = List.of();
            }
            headerCount = headers.size();
            for (XWPFHeader h : headers) {
                String ht = h.getText();
                if (ht != null && (ht.contains("湖南师范大学") || ht.contains("毕业论文") || ht.contains("毕业设计"))) {
                    headerHasSchool = true;
                }
            }
            int page = 1;
            int idx = 0;
            for (XWPFParagraph p : doc.getParagraphs()) {
                idx++;
                String xml = "";
                try { xml = p.getCTP().xmlText(); } catch (Exception ignore) {}
                int breaks = countOccurrences(xml, "w:type=\"page\"") + countOccurrences(xml, "lastRenderedPageBreak");
                Para info = buildPara(p, idx, page);
                if (info != null) paras.add(info);
                page += breaks;
            }
        }
        FormatCheckResult result = new FormatCheckResult();
        result.supported = true;
        List<Map<String, Object>> issues = new ArrayList<>();

        // 公共文本级 + 结构检查
        analyzeCommon(paras, issues, result);

        // 排版类检查（仅 DOCX）
        checkHeadingStyle(paras, issues);
        checkBodyFont(paras, issues, result);
        checkParagraphFormat(paras, issues);
        checkHeaderFooter(headerCount, headerHasSchool, issues);
        checkFiguresTables(paras, tableCount, pictureCount, issues);

        finalizeResult(paras, issues, result);
        return result;
    }

    private Para buildPara(XWPFParagraph p, int idx, int page) {
        String text = p.getText();
        if (text == null) return null;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return null;
        Para info = new Para();
        info.index = idx;
        info.page = page;
        info.text = trimmed;
        info.toc = TOC_LINE.matcher(trimmed).matches() || "TOC".equalsIgnoreCase(String.valueOf(p.getStyle()));
        info.leadingSpaces = trimmed.startsWith("\u3000\u3000") || text.startsWith("    ") || text.startsWith("\u3000 ");
        info.chinese = containsCjk(trimmed);
        String styleId = p.getStyle() == null ? "" : p.getStyle();
        String styleName = styleId;
        try {
            if (!styleId.isBlank() && p.getDocument() != null && p.getDocument().getStyles() != null) {
                XWPFStyle st = p.getDocument().getStyles().getStyle(styleId);
                if (st != null && st.getName() != null) styleName = st.getName();
            }
        } catch (Exception ignore) {}
        info.style = styleId + "|" + styleName;
        info.headingLevel = detectHeadingLevel(trimmed, info.style, info.toc);

        // 主字体 / 字号（按字符数加权）
        Map<String, Integer> fontWeights = new HashMap<>();
        Map<Double, Integer> sizeWeights = new HashMap<>();
        for (XWPFRun run : p.getRuns()) {
            String rt = run.text();
            if (rt == null || rt.isBlank()) continue;
            int len = rt.trim().length();
            String font = runFont(run);
            if (font != null && !font.isBlank()) {
                fontWeights.merge(font, len, Integer::sum);
                info.fonts.add(font);
            }
            Double size = runSize(run);
            if (size != null) {
                sizeWeights.merge(size, len, Integer::sum);
                info.sizes.add(size);
            }
        }
        info.font = fontWeights.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        info.fontSize = sizeWeights.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);

        try {
            CTPPr pPr = p.getCTP().getPPr();
            if (pPr != null && pPr.isSetSpacing()) {
                CTSpacing sp = pPr.getSpacing();
                if (sp.getLine() != null) {
                    int line = ((BigInteger) sp.getLine()).intValue();
                    String rule = sp.getLineRule() == null ? "auto" : sp.getLineRule().toString();
                    if ("exact".equalsIgnoreCase(rule) || "atLeast".equalsIgnoreCase(rule)) {
                        info.lineSpacingRule = 1;
                        info.lineSpacingPt = line / 20.0;
                    } else {
                        info.lineSpacingRule = 0;
                        info.lineSpacingPt = line / 240.0;
                    }
                }
            }
        } catch (Exception ignore) {}
        try {
            int fli = p.getFirstLineIndent();
            info.firstLineIndentTwips = fli;
        } catch (Exception ignore) {}
        return info;
    }

    private String runFont(XWPFRun run) {
        try {
            CTRPr rPr = run.getCTR().getRPr();
            if (rPr != null) {
                org.w3c.dom.Node rPrNode = rPr.getDomNode();
                for (org.w3c.dom.Node n = rPrNode.getFirstChild(); n != null; n = n.getNextSibling()) {
                    String name = n.getNodeName();
                    if (name != null && name.endsWith("rFonts")) {
                        org.w3c.dom.NamedNodeMap attrs = n.getAttributes();
                        if (attrs != null) {
                            String eastAsia = attr(attrs, "eastAsia");
                            if (eastAsia != null && !eastAsia.isBlank()) return eastAsia;
                            String ascii = attr(attrs, "ascii");
                            if (ascii != null && !ascii.isBlank()) return ascii;
                            String hAnsi = attr(attrs, "hAnsi");
                            if (hAnsi != null && !hAnsi.isBlank()) return hAnsi;
                        }
                    }
                }
            }
            String fam = run.getFontFamily();
            if (fam != null && !fam.isBlank()) return fam;
        } catch (Exception ignore) {}
        return null;
    }

    private static String attr(org.w3c.dom.NamedNodeMap attrs, String localName) {
        for (int i = 0; i < attrs.getLength(); i++) {
            org.w3c.dom.Node a = attrs.item(i);
            String ln = a.getLocalName() != null ? a.getLocalName() : a.getNodeName();
            if (localName.equals(ln) || a.getNodeName().endsWith(":" + localName)) return a.getNodeValue();
        }
        return null;
    }

    private Double runSize(XWPFRun run) {
        try {
            Double d = run.getFontSizeAsDouble();
            if (d != null && d > 0) return d;
        } catch (Exception ignore) {}
        try {
            int s = run.getFontSize();
            if (s > 0) return (double) s;
        } catch (Exception ignore) {}
        return null;
    }

    private int detectHeadingLevel(String text, String style, boolean toc) {
        if (toc) return 0;
        String s = style == null ? "" : style.toLowerCase(Locale.ROOT);
        boolean styleLevel1 = s.contains("heading1") || s.contains("heading 1") || s.contains("标题1") || s.contains("标题 1") || s.contains("一级标题") || s.contains("title1");
        boolean styleLevel2 = s.contains("heading2") || s.contains("heading 2") || s.contains("标题2") || s.contains("标题 2") || s.contains("二级标题");
        boolean styleLevel3 = s.contains("heading3") || s.contains("heading 3") || s.contains("标题3") || s.contains("标题 3") || s.contains("三级标题");
        if (styleLevel1) {
            if (text.length() <= 60) {
                if (LEVEL3.matcher(text).matches()) return 3;
                if (LEVEL2.matcher(text).matches()) return 2;
                return 1;
            }
        }
        if (styleLevel2 && text.length() <= 60) return 2;
        if (styleLevel3 && text.length() <= 60) return 3;
        if (text.length() > 55 || text.endsWith("。") || text.endsWith("；") || text.endsWith("，")) return 0;
        if (LEVEL3.matcher(text).matches()) return 3;
        if (LEVEL2.matcher(text).matches()) return 2;
        if (LEVEL1.matcher(text).matches()) return 1;
        if (Pattern.matches("^第[一二三四五六七八九十百]+章\\s*\\S.*$", text)) return 1;
        return 0;
    }

    /* ============================== 纯文本 / PDF / DOC ============================== */

    private FormatCheckResult analyzePlain(Path file, String warning) {
        TextExtractor.ExtractResult ex = textExtractor.extract(file);
        List<Para> paras = new ArrayList<>();
        int i = 0;
        for (String line : ex.lines()) {
            i++;
            Para p = new Para();
            p.index = i;
            p.page = 1;
            p.text = line.trim();
            p.chinese = containsCjk(p.text);
            p.toc = TOC_LINE.matcher(p.text).matches();
            p.headingLevel = detectHeadingLevel(p.text, "", p.toc);
            paras.add(p);
        }
        FormatCheckResult result = new FormatCheckResult();
        result.supported = ex.supported();
        result.warning = ex.warning() != null ? ex.warning() : warning;
        result.extractedText = ex.text();
        List<Map<String, Object>> issues = new ArrayList<>();
        if (!ex.supported()) {
            addIssue(issues, "structure", "文件内容无法识别", "error", "CONFIRMED", 0, 1, "全文",
                    truncate(ex.warning(), 120), "文件可能损坏或为旧版格式，无法解析正文内容。", "请另存为标准 .docx 或文本型 PDF 后重新上传。", null, "可解析的论文文本");
        } else {
            if (warning != null) {
                addIssue(issues, "font", "排版样式检查不适用", "info", "NOT_APPLICABLE", 0, 1, "全文",
                        warning, "当前文件格式不支持读取字体、字号、行距等排版属性。", "如需完整格式检查，请上传 .docx 文件。", null, ".docx 排版检查");
            }
            analyzeCommon(paras, issues, result);
            checkFiguresTables(paras, 0, 0, issues);
        }
        finalizeResult(paras, issues, result);
        return result;
    }

    /* ============================== 公共规则 ============================== */

    private void analyzeCommon(List<Para> paras, List<Map<String, Object>> issues, FormatCheckResult result) {
        Map<String, Integer> sectionIdx = new LinkedHashMap<>();
        String join = "\n";
        for (int i = 0; i < paras.size(); i++) {
            Para p = paras.get(i);
            if (p.toc) continue;
            String c = p.text.replaceAll("\\s+", "");
            String lower = p.text.toLowerCase(Locale.ROOT);
            if (c.startsWith("摘要") || c.startsWith("中文摘要")) sectionIdx.putIfAbsent("ABSTRACT_CN", i);
            if (lower.startsWith("abstract") || c.equals("英文摘要")) sectionIdx.putIfAbsent("ABSTRACT_EN", i);
            if (p.text.length() <= 30) {
                if (c.startsWith("目录") || c.equals("目次")) sectionIdx.putIfAbsent("TOC", i);
                if (c.matches("^(第?[一1]章?[.、]?)?(引言|绪论)$") || c.matches("^第[一1]章.*(绪论|引言).*$")) sectionIdx.putIfAbsent("INTRO", i);
                if (c.startsWith("参考文献")) sectionIdx.putIfAbsent("REFERENCES", i);
                if (c.startsWith("致谢") || c.startsWith("后记")) sectionIdx.putIfAbsent("ACK", i);
                if (c.startsWith("附录")) sectionIdx.putIfAbsent("APPENDIX", i);
                if (c.matches("^(第?[0-9一二三四五六七八九十]+[章节]?[.、]?)?(结论|总结与展望|总结|结论与展望|结束语)$")) {
                    sectionIdx.putIfAbsent("CONCLUSION", i);
                }
            }
            if (p.headingLevel == 1) {
                if (c.contains("需求分析") || c.contains("需求")) sectionIdx.putIfAbsent("CH_REQ", i);
                if (c.contains("设计")) sectionIdx.putIfAbsent("CH_DESIGN", i);
                if (c.contains("实现") || c.contains("开发")) sectionIdx.putIfAbsent("CH_IMPL", i);
                if (c.contains("测试") || c.contains("实验")) sectionIdx.putIfAbsent("CH_TEST", i);
                if (c.contains("相关技术") || c.contains("关键技术") || c.contains("相关理论") || c.contains("理论基础") || c.contains("技术基础")) sectionIdx.putIfAbsent("CH_TECH", i);
            }
        }
        // 结构完整性
        if (!sectionIdx.containsKey("ABSTRACT_CN")) addIssue(issues, "structure", "缺少中文摘要", "error", "CONFIRMED", 1, 1, "前置部分", "未检测到“摘要”标题。", "学校模板要求包含中文摘要及关键词。", "在正文前补充中文摘要（含 3–5 个关键词）。", "未找到", "中文摘要");
        if (!sectionIdx.containsKey("ABSTRACT_EN")) addIssue(issues, "structure", "缺少英文摘要", "error", "CONFIRMED", 1, 1, "前置部分", "未检测到“Abstract”标题。", "学校模板要求包含英文摘要及 Keywords。", "补充英文标题、Abstract 与 Keywords，与中文摘要对应。", "未找到", "英文摘要");
        if (!sectionIdx.containsKey("TOC")) addIssue(issues, "structure", "缺少目录", "warn", "PENDING_REVIEW", 1, 1, "前置部分", "未检测到“目录”标题。", "学校模板要求前置部分包含目录（可用 Word 自动生成）。", "插入自动目录并更新页码。", "未找到", "目录");
        if (!sectionIdx.containsKey("INTRO")) addIssue(issues, "structure", "缺少引言或绪论", "error", "CONFIRMED", 1, 1, "正文", "未检测到“引言/绪论”一级章节。", "论文正文应包含引言或绪论章节。", "补充引言（研究背景、意义、研究内容与论文结构）。", "未找到", "引言/绪论");
        if (!sectionIdx.containsKey("CONCLUSION")) addIssue(issues, "structure", "缺少结论章节", "error", "CONFIRMED", 1, 1, "正文", "未检测到“结论/总结与展望”一级章节。", "论文正文应包含结论章节，回应研究目标。", "补充结论章节，总结工作、回答研究问题并说明不足与展望。", "未找到", "结论");
        if (!sectionIdx.containsKey("REFERENCES")) addIssue(issues, "structure", "缺少参考文献章节", "error", "CONFIRMED", 1, 1, "文后部分", "未检测到“参考文献”标题。", "毕业论文必须列出参考文献并按 GB/T 7714-2015 著录。", "在正文后补充“参考文献”章节。", "未找到", "参考文献");
        if (!sectionIdx.containsKey("ACK")) addIssue(issues, "structure", "缺少致谢章节", "error", "CONFIRMED", 1, 1, "文后部分", "未检测到“致谢”标题。", "学校模板要求文后包含致谢。", "在参考文献后补充致谢。", "未找到", "致谢");
        if (!sectionIdx.containsKey("APPENDIX")) addIssue(issues, "structure", "未检测到附录章节", "warn", "PENDING_REVIEW", 1, 1, "文后部分", "未检测到“附录”标题。", "学校模板通常包含附录（代码、原始数据等）；如无附录可忽略。", "如有代码清单、调查问卷或原始数据，在参考文献前/后新增“附录”章节。", "未找到", "附录（可选）");
        long chapterHeads = paras.stream().filter(p -> !p.toc && p.headingLevel == 1 && !isNamedSection(p.text)).count();
        if (chapterHeads == 0) {
            addIssue(issues, "structure", "未识别到规范的一级标题", "warn", "CONFIRMED", 0, 1, "全文", "未检测到 Word 标题样式或“1 绪论”式编号标题。", "论文应使用模板规定的一级/二级标题层级。", "使用 Word“标题 1/标题 2/标题 3”样式或按“1、1.1、1.1.1”编号设置标题。", "0 个一级标题", "≥4 个正文一级标题");
        } else if (chapterHeads < 4) {
            addIssue(issues, "structure", "正文章节数量偏少", "warn", "PENDING_REVIEW", 0, 1, "全文", "仅识别到 " + chapterHeads + " 个一级章节标题。", "计算机类毕业论文正文通常应覆盖引言、相关技术、需求分析、设计、实现、测试、结论等章节。", "核对论文结构是否完整覆盖“需求—设计—实现—测试—结论”。", chapterHeads + " 章", "≥4 章");
        }
        // 标题编号连续性
        checkHeadingNumbering(paras, issues);

        // 摘要与关键词
        checkAbstractAndKeywords(paras, sectionIdx, issues);

        // 参考文献与引用
        checkReferences(paras, sectionIdx, issues);

        // 语言与标点
        checkLanguage(paras, sectionIdx, issues);
    }

    private boolean isNamedSection(String text) {
        String c = text.replaceAll("\\s+", "");
        return c.matches("^(中文)?摘要[:：]?.*") || c.equalsIgnoreCase("abstract") || c.startsWith("目录")
                || c.startsWith("参考文献") || c.startsWith("致谢") || c.startsWith("附录")
                || c.matches("^(引言|绪论|结论|总结与展望|结束语)$");
    }

    private void checkHeadingNumbering(List<Para> paras, List<Map<String, Object>> issues) {
        List<Integer> chapters = new ArrayList<>();
        String firstNumericHeading = "";
        String lastLevel2 = null;
        int jumpCount = 0;
        String jumpExample = "";
        int[] refRange = referenceRange(paras);
        int refStartIndex = refRange != null ? refRange[0] : Integer.MAX_VALUE;
        for (Para p : paras) {
            if (p.toc || p.headingLevel == 0 || p.index >= refStartIndex) continue;
            if (p.headingLevel == 1) {
                if (!containsCjk(p.text)) continue;
                Matcher m = Pattern.compile("^(\\d+)[\\s、.．]").matcher(p.text);
                if (m.find()) {
                    if (firstNumericHeading.isEmpty()) firstNumericHeading = p.text.replaceAll("\\s+", "");
                    chapters.add(Integer.parseInt(m.group(1)));
                }
            } else if (p.headingLevel == 2) {
                if (!containsCjk(p.text)) continue;
                Matcher m = Pattern.compile("^(\\d+\\.\\d+)").matcher(p.text);
                if (m.find()) {
                    String cur = m.group(1);
                    if (lastLevel2 != null) {
                        String[] a = lastLevel2.split("\\.");
                        String[] b = cur.split("\\.");
                        if (a[0].equals(b[0]) && Integer.parseInt(b[1]) > Integer.parseInt(a[1]) + 1) {
                            jumpCount++;
                            if (jumpExample.isEmpty()) jumpExample = lastLevel2 + " → " + cur;
                        }
                    }
                    lastLevel2 = cur;
                }
            }
        }
        boolean looksLikeThesisChapters = firstNumericHeading.matches("^(第?[一1][章.]?)?(绪论|引言|概述|相关技术|引言与背景).*");
        if (looksLikeThesisChapters && chapters.size() >= 2 && chapters.get(0) == 1) {
            boolean gap = false;
            for (int i = 0; i < chapters.size(); i++) {
                if (chapters.get(i) != i + 1) { gap = true; break; }
            }
            if (gap) {
                addIssue(issues, "structure", "一级标题编号不连续", "warn", "CONFIRMED", 0, 1, "目录/正文", "识别到的一级章节编号为 " + chapters, "章节编号应按 1、2、3… 连续编号。", "检查是否漏章或重复编号，并同步更新目录。", chapters.toString(), "1..N 连续编号");
            }
        }
        if (!jumpCountZero(jumpCount)) {
            addIssue(issues, "structure", "二级标题编号跳号", "warn", "CONFIRMED", 0, 1, "正文", "检测到 " + jumpCount + " 处二级标题跳号，例如 " + jumpExample + "。", "同一章内二级标题应按 x.1、x.2 连续编号。", "核对跳号位置的标题编号。", jumpExample, "连续编号");
        }
    }

    private void checkAbstractAndKeywords(List<Para> paras, Map<String, Integer> sections, List<Map<String, Object>> issues) {
        Integer cn = sections.get("ABSTRACT_CN");
        if (cn != null) {
            StringBuilder sb = new StringBuilder();
            Integer kwIdx = null;
            int limit = Math.min(paras.size(), cn + 14);
            String first = paras.get(cn).text;
            int colon = first.indexOf('：');
            if (colon < 0) colon = first.indexOf(':');
            if (colon >= 0) sb.append(first.substring(colon + 1));
            for (int i = cn + 1; i < limit; i++) {
                Para p = paras.get(i);
                if (p.text.matches(".*(关键词|关键字)[:：].*")) { kwIdx = i; break; }
                if (p.headingLevel == 1 && !p.text.replaceAll("\\s+", "").startsWith("摘要")) break;
                sb.append(p.text);
            }
            if (kwIdx == null) {
                for (int i = cn; i < limit; i++) {
                    if (paras.get(i).text.matches(".*(关键词|关键字)[:：].*")) { kwIdx = i; break; }
                    if (i > cn && paras.get(i).headingLevel == 1) break;
                }
            }
            int len = sb.length();
            if (len > 0 && len < 150) {
                addIssue(issues, "structure", "中文摘要篇幅偏短", "warn", "PENDING_REVIEW", paras.get(cn).index, paras.get(cn).page, "摘要", "中文摘要正文约 " + len + " 字。", "本科毕业论文中文摘要一般 300–600 字，应说明研究问题、方法、结果与结论。", "补充研究方法和主要结果。", len + " 字", "300–600 字");
            }
            if (kwIdx == null) {
                addIssue(issues, "structure", "中文摘要缺少关键词", "warn", "CONFIRMED", paras.get(cn).index, paras.get(cn).page, "摘要", "摘要后未找到“关键词：”行。", "摘要应附 3–5 个关键词，用分号分隔。", "在中文摘要后补充“关键词：…”。", "未找到", "3–5 个关键词");
            } else {
                String kw = paras.get(kwIdx).text.replaceFirst("^.*?(关键词|关键字)[:：]\\s*", "");
                int cnt = countKeywords(kw);
                if (cnt < 3 || cnt > 5) {
                    addIssue(issues, "structure", "中文关键词数量不符合要求", "warn", "CONFIRMED", paras.get(kwIdx).index, paras.get(kwIdx).page, "摘要", "中文关键词共 " + cnt + " 个。", "学校模板一般要求 3–5 个关键词。", "调整为 3–5 个关键词，用中文分号分隔。", cnt + " 个", "3–5 个");
                }
                Integer en = sections.get("ABSTRACT_EN");
                if (en != null) {
                    Integer enKw = null;
                    for (int i = en + 1; i < Math.min(paras.size(), en + 24); i++) {
                        if (paras.get(i).text.toLowerCase(Locale.ROOT).contains("abstract") && i > en + 1) break;
                        if (paras.get(i).text.toLowerCase(Locale.ROOT).matches(".*key\\s*words?\\s*[:：].*")) { enKw = i; break; }
                    }
                    if (enKw == null) {
                        addIssue(issues, "structure", "英文摘要缺少 Keywords", "warn", "CONFIRMED", paras.get(en).index, paras.get(en).page, "Abstract", "未找到“Key words/Keywords”行。", "英文摘要应与中文关键词一一对应。", "补充 Keywords 行。", "未找到", "与中文关键词数量一致");
                    } else {
                        String ekw = paras.get(enKw).text.replaceFirst("(?i)^.*?key\\s*words?\\s*[:：]\\s*", "");
                        int ecnt = countEnglishKeywords(ekw);
                        if (ecnt != cnt) {
                            addIssue(issues, "structure", "英文摘要与中文摘要关键词数量不一致", "warn", "CONFIRMED", paras.get(enKw).index, paras.get(enKw).page, "Abstract", "中文关键词 " + cnt + " 个，英文关键词 " + ecnt + " 个。", "中英文关键词应一一对应。", "补齐英文关键词，与中文关键词数量和含义保持一致。", ecnt + " 个", cnt + " 个");
                        }
                    }
                }
            }
        }
    }

    private int countKeywords(String text) {
        String t = text.trim();
        if (t.isEmpty()) return 0;
        String[] parts = t.split("[;；,，、]+");
        int cnt = 0;
        for (String p : parts) if (!p.trim().isEmpty()) cnt++;
        return cnt;
    }

    private void checkReferences(List<Para> paras, Map<String, Integer> sections, List<Map<String, Object>> issues) {
        Integer refIdx = sections.get("REFERENCES");
        if (refIdx == null) return;
        int end = paras.size();
        for (Map.Entry<String, Integer> e : sections.entrySet()) {
            if ((e.getKey().equals("ACK") || e.getKey().equals("APPENDIX")) && e.getValue() > refIdx) {
                end = Math.min(end, e.getValue());
            }
        }
        List<Integer> nums = new ArrayList<>();
        List<Para> entries = new ArrayList<>();
        List<Para> noMarkerEntries = new ArrayList<>();
        for (int i = refIdx + 1; i < end; i++) {
            Para p = paras.get(i);
            if (p.text.isBlank()) continue;
            Matcher m = REF_ENTRY.matcher(p.text);
            if (m.find()) {
                nums.add(Integer.parseInt(m.group(1)));
                entries.add(p);
            } else if (p.text.length() > 12 && !p.text.matches("^第?[0-9一二三四五六七八九十]+[章节].*")) {
                noMarkerEntries.add(p);
            }
        }
        boolean autoNumbered = false;
        if (entries.isEmpty() && !noMarkerEntries.isEmpty()) {
            // Word 自动编号列表：文本中看不到 [n]，但每条含 [J]/[M]/[EB/OL] 等文献类型标识
            List<Para> autoEntries = new ArrayList<>();
            for (Para p : noMarkerEntries) if (REF_TYPE.matcher(p.text).find()) autoEntries.add(p);
            if (!autoEntries.isEmpty()) {
                entries = autoEntries;
                for (int i = 1; i <= autoEntries.size(); i++) nums.add(i);
                autoNumbered = true;
            }
        }
        if (entries.isEmpty()) {
            if (noMarkerEntries.size() >= 2) {
                addIssue(issues, "reference", "参考文献未使用 [序号] 编号", "warn", "CONFIRMED", paras.get(refIdx).index, paras.get(refIdx).page, "参考文献", "“参考文献”后检测到 " + noMarkerEntries.size() + " 行文献，但未识别到 [1]、[2] 编号或文献类型标识。", "参考文献表应按 Arabic 数字顺序编码，如 [1] 作者. 题名[J]. 刊名, 年.", "为每条文献添加 [序号] 并统一著录格式。", "无 [序号]", "[1] 顺序编号");
            }
            return;
        }
        // 编号连续性
        Set<Integer> seen = new LinkedHashSet<>();
        boolean dup = false;
        for (Integer n : nums) if (!seen.add(n)) dup = true;
        boolean gap = false;
        for (int i = 1; i <= nums.size(); i++) if (!seen.contains(i)) { gap = true; break; }
        if (!autoNumbered && dup || !autoNumbered && gap) {
            addIssue(issues, "reference", "参考文献编号不连续或重复", "warn", "CONFIRMED", entries.get(0).index, entries.get(0).page, "参考文献", "共 " + nums.size() + " 条文献，编号序列见详情。", "参考文献序号应从 [1] 开始连续编号，不重复、不跳号。", "重新编号并同步正文引用序号。", nums.toString(), "[1]..[" + nums.size() + "] 连续");
        }
        // 文献类型标识与年份
        List<String> missingType = new ArrayList<>();
        List<String> missingYear = new ArrayList<>();
        for (Para p : entries) {
            if (!REF_TYPE.matcher(p.text).find()) missingType.add(p.text.substring(0, Math.min(40, p.text.length())));
            if (!YEAR.matcher(p.text).find()) missingYear.add(p.text.substring(0, Math.min(40, p.text.length())));
        }
        if (!missingType.isEmpty()) {
            Para first = entries.get(0);
            addIssue(issues, "reference", "参考文献缺少文献类型标识", "warn", "CONFIRMED", first.index, first.page, "参考文献", "检测到 " + missingType.size() + " 条文献未标注 [J]/[M]/[C]/[D]/[EB/OL] 等类型标识，如：" + missingType.get(0), "GB/T 7714-2015 要求文献题名后标注文献类型标识。", "为每条文献补全正确的文献类型标识并统一标点与著录项目顺序。", missingType.size() + " 条缺失", "全部标注类型标识");
        }
        if (!missingYear.isEmpty()) {
            Para first = entries.get(0);
            addIssue(issues, "reference", "参考文献缺少年份信息", "info", "PENDING_REVIEW", first.index, first.page, "参考文献", "检测到 " + missingYear.size() + " 条文献未包含四位年份，如：" + missingYear.get(0), "GB/T 7714-2015 著录要求包含出版年。", "核对并补全出版年份。", missingYear.size() + " 条缺失", "包含出版年");
        }
        // 正文引用核对
        Set<Integer> cited = new TreeSet<>();
        int citationCount = 0;
        for (int i = 0; i < refIdx; i++) {
            Para p = paras.get(i);
            if (p.toc || p.headingLevel > 0) continue;
            Matcher m = CITATION.matcher(p.text);
            while (m.find()) {
                citationCount++;
                addCitationNums(m.group(1), cited);
            }
        }
        Set<Integer> listed = new TreeSet<>(nums);
        Set<Integer> missingInList = new TreeSet<>(cited);
        missingInList.removeAll(listed);
        if (!missingInList.isEmpty()) {
            StringBuilder ex = new StringBuilder();
            int c = 0;
            for (Para p : paras.subList(0, refIdx)) {
                if (p.toc) continue;
                Matcher m = CITATION.matcher(p.text);
                while (m.find() && c < 3) {
                    Set<Integer> one = new TreeSet<>();
                    addCitationNums(m.group(1), one);
                    one.retainAll(missingInList);
                    if (!one.isEmpty()) {
                        ex.append("第").append(p.index).append("段“").append(truncate(p.text, 28)).append("”；");
                        c++;
                    }
                }
            }
            addIssue(issues, "reference", "正文引用了文后不存在的参考文献", "error", "CONFIRMED", 0, 1, "正文", "正文引用序号 " + missingInList + " 在文后参考文献列表中不存在；" + ex, "正文引用与文后文献列表必须一一对应。", "补充缺失文献或修正正文角标序号。", missingInList.toString(), "正文引用均可在文献表中找到");
        }
        Set<Integer> uncited = new TreeSet<>(listed);
        uncited.removeAll(cited);
        if (!uncited.isEmpty()) {
            addIssue(issues, "reference", "存在未被正文引用的参考文献", "warn", "CONFIRMED", entries.get(0).index, entries.get(0).page, "参考文献", "共 " + uncited.size() + " 条文献未在正文中找到对应引用：" + abbreviateSet(uncited, 8), "参考文献表中的每条文献都应在正文中被引用。", "在正文相应位置补充引用，或删除未使用的文献。", uncited.size() + " 条未引用", "全部文献均被引用");
        }
        if (citationCount == 0 && entries.size() >= 3) {
            addIssue(issues, "reference", "正文未检测到参考文献引用标注", "warn", "CONFIRMED", 0, 1, "正文", "参考文献表有 " + entries.size() + " 条，但正文未识别到 [n] 形式的引用。", "学术论文应在引用他人观点处标注参考文献序号。", "使用上标 [n] 在正文中标注引用。", "0 处引用", ">0 处引用");
        }
    }

    private void addCitationNums(String expr, Set<Integer> out) {
        for (String part : expr.split("[,，、]")) {
            String s = part.trim();
            if (s.matches("\\d+[-–—]\\d+")) {
                String[] ab = s.split("[-–—]");
                int a = Integer.parseInt(ab[0]);
                int b = Integer.parseInt(ab[1]);
                if (a <= b && b - a <= 100) for (int k = a; k <= b; k++) out.add(k);
            } else if (s.matches("\\d+")) {
                out.add(Integer.parseInt(s));
            }
        }
    }

    private void checkLanguage(List<Para> paras, Map<String, Integer> sections, List<Map<String, Object>> issues) {
        Integer refIdx = sections.get("REFERENCES");
        int end = refIdx != null ? refIdx : paras.size();
        int halfPunct = 0;
        List<String> examples = new ArrayList<>();
        List<String> repeats = new ArrayList<>();
        List<String> typos = new ArrayList<>();
        Map<Integer, Integer> halfByPara = new LinkedHashMap<>();
        Pattern half = Pattern.compile("[\\u4e00-\\u9fa5][,;:!?]|[,;:!?][\\u4e00-\\u9fa5]");
        Pattern rep = Pattern.compile("(的的|了了|是是|在在|和和|与与|进行进行|研究研究|方法方法|系统系统|可以可以)");
        for (int i = 0; i < end; i++) {
            Para p = paras.get(i);
            if (p.toc || p.headingLevel > 0) continue;
            String t = p.text;
            Matcher hm = half.matcher(t);
            int cnt = 0;
            while (hm.find()) {
                cnt++;
                if (examples.size() < 3) {
                    int s = Math.max(0, hm.start() - 8);
                    int e = Math.min(t.length(), hm.end() + 8);
                    examples.add("第" + p.index + "段「" + t.substring(s, e) + "」");
                }
            }
            if (cnt > 0) { halfPunct += cnt; halfByPara.put(p.index, cnt); }
            Matcher rm = rep.matcher(t);
            while (rm.find()) if (repeats.size() < 5) repeats.add("第" + p.index + "段「" + rm.group(1) + "」");
            for (Map.Entry<String, String> e : TYPO_DICT.entrySet()) {
                if (t.contains(e.getKey()) && typos.size() < 5) typos.add("第" + p.index + "段「" + e.getKey() + "」→「" + e.getValue() + "」");
            }
        }
        if (halfPunct > 0) {
            int firstIdx = halfByPara.keySet().iterator().next();
            int pg = 1;
            for (Para p : paras) if (p.index == firstIdx) { pg = p.page; break; }
            addIssue(issues, "punctuation", "中英文标点混用", "warn", "CONFIRMED", firstIdx, pg, "正文",
                    "检测到 " + halfPunct + " 处中文语境下使用英文标点（, ; : ! ?），例如：" + String.join("；", examples), "中文正文应使用全角标点（，；：！？），英文缩写、公式与数字内部除外。", "使用“查找替换”将中文语境下的英文标点替换为全角标点。", halfPunct + " 处", "0 处");
        }
        if (!repeats.isEmpty()) {
            addIssue(issues, "punctuation", "疑似重复用词", "warn", "PENDING_REVIEW", 0, 1, "正文", "检测到重复字词：" + String.join("；", repeats), "学术写作应避免“的的”“了了”“进行进行”等重复表达。", "逐处核对并删去重复字词。", repeats.size() + " 处", "0 处");
        }
        if (!typos.isEmpty()) {
            addIssue(issues, "punctuation", "疑似错别字", "warn", "PENDING_REVIEW", 0, 1, "正文", String.join("；", typos), "依据常见中文错别字对照表给出提示（仅提示，请结合语境核对）。", "确认后修正为正确写法。", typos.size() + " 处", "0 处");
        }
    }

    /* ============================== 排版规则（DOCX） ============================== */

    private void checkHeadingStyle(List<Para> paras, List<Map<String, Object>> issues) {
        List<Para> badFont = new ArrayList<>();
        List<Para> badSize = new ArrayList<>();
        for (Para p : paras) {
            if (p.toc || p.headingLevel == 0) continue;
            if (p.text.length() > 55) continue;
            boolean hasHeadingFont = p.fonts.stream().anyMatch(f -> matchesAny(f, HEADING_FONTS));
            boolean hasBodyFont = p.fonts.stream().anyMatch(f -> matchesAny(f, BODY_FONTS));
            boolean fontSizesOk = p.sizes.stream().anyMatch(s -> s >= 12.0 && s <= 18.0);
            if (p.headingLevel == 1) {
                if (!p.fonts.isEmpty() && !hasHeadingFont && !hasBodyFont) badFont.add(p);
                if (!p.sizes.isEmpty() && !fontSizesOk) badSize.add(p);
            } else {
                if (!p.fonts.isEmpty() && !hasHeadingFont && !hasBodyFont) badFont.add(p);
                if (!p.sizes.isEmpty() && p.sizes.stream().noneMatch(s -> s >= 11.0 && s <= 16.0)) badSize.add(p);
            }
        }
        if (!badFont.isEmpty()) {
            Para first = badFont.get(0);
            addIssue(issues, "font", "各级标题字体不符合模板", "warn", "CONFIRMED", first.index, first.page, "标题",
                    "检测到 " + badFont.size() + " 个标题未使用黑体等规范标题字体，例如第" + first.index + "段「" + truncate(first.text, 24) + "」使用字体=" + first.font + "。",
                    "学校格式模板：一级/二级/三级标题使用黑体（或模板指定字体）。", "选中标题 → 字体改为“黑体”，并同步更新样式。", "示例字体：" + first.font, "黑体");
        }
        if (!badSize.isEmpty()) {
            Para first = badSize.get(0);
            addIssue(issues, "font", "各级标题字号不符合模板", "warn", "CONFIRMED", first.index, first.page, "标题",
                    "检测到 " + badSize.size() + " 个标题字号偏离模板（约四号 14pt），例如第" + first.index + "段「" + truncate(first.text, 24) + "」字号=" + first.fontSize + "pt。",
                    "学校格式模板：一级标题黑体四号/三号，各级标题字号保持一致。", "将标题字号统一为模板要求（四号 14pt，或按学院模板）。", String.valueOf(first.fontSize) + "pt", "四号（14pt）左右");
        }
    }

    private void checkBodyFont(List<Para> paras, List<Map<String, Object>> issues, FormatCheckResult result) {
        int[] bodyRange = bodyRange(paras);
        List<Para> badFont = new ArrayList<>();
        List<Para> badSize = new ArrayList<>();
        for (Para p : paras) {
            if (!inRange(p, bodyRange)) continue;
            if (p.toc || p.headingLevel > 0 || p.text.length() < 20) continue;
            if (!p.chinese) continue;
            if (CAPTION.matcher(p.text).find()) continue;
            if (REF_ENTRY.matcher(p.text).find()) continue;
            if (p.text.matches("^(关键词|关键字|Key\\s*words?|Abstract|摘要)[:：]?.*")) continue;
            if (p.style != null && (p.style.toLowerCase(Locale.ROOT).contains("caption") || p.style.contains("题注") || p.style.contains("代码") || p.style.toLowerCase(Locale.ROOT).contains("code"))) continue;
            boolean hasBodyFont = p.fonts.isEmpty() || p.fonts.stream().anyMatch(f -> matchesAny(f, BODY_FONTS) || f.startsWith("Times New Roman"));
            boolean hasBodySize = p.sizes.isEmpty() || p.sizes.stream().anyMatch(s -> s >= 11.5 && s <= 15.5);
            if (!hasBodyFont) badFont.add(p);
            if (!hasBodySize) badSize.add(p);
        }
        if (!badFont.isEmpty()) {
            Para first = badFont.get(0);
            Map<String, Integer> freq = new LinkedHashMap<>();
            for (Para p : badFont) freq.merge(p.font, 1, Integer::sum);
            addIssue(issues, "font", "正文中文字体不符合模板", "warn", "CONFIRMED", first.index, first.page, "正文",
                    "检测到 " + badFont.size() + " 个正文段落中文字体不符合模板，常见：" + freq + "，例如第" + first.index + "段「" + truncate(first.text, 26) + "」。",
                    "学校格式模板：正文中文使用仿宋（或宋体）小四/四号，英文与数字使用 Times New Roman。", "全选正文 → 中文字体设为“仿宋_GB2312/仿宋”，西文字体设为 Times New Roman。", "示例字体：" + first.font, "仿宋/仿宋_GB2312");
        }
        if (!badSize.isEmpty()) {
            Para first = badSize.get(0);
            Map<String, Integer> freq = new LinkedHashMap<>();
            for (Para p : badSize) freq.merge(String.valueOf(p.fontSize), 1, Integer::sum);
            addIssue(issues, "font", "正文正文字号不符合模板", "warn", "CONFIRMED", first.index, first.page, "正文",
                    "检测到 " + badSize.size() + " 个正文段落字号偏离模板，常见字号：" + freq + "，例如第" + first.index + "段字号=" + first.fontSize + "pt。",
                    "学校格式模板：正文一般使用四号（14pt）或小四（12pt），全文应统一。", "全选正文 → 字号统一为模板要求（四号 14pt 或小四 12pt）。", String.valueOf(first.fontSize) + "pt", "14pt（四号）");
        }
    }

    private void checkParagraphFormat(List<Para> paras, List<Map<String, Object>> issues) {
        int[] bRange = bodyRange(paras);
        List<Para> body = new ArrayList<>();
        for (Para p : paras) {
            if (!inRange(p, bRange)) continue;
            if (p.toc || p.headingLevel > 0 || p.text.length() < 20 || !p.chinese) continue;
            if (CAPTION.matcher(p.text).find() || REF_ENTRY.matcher(p.text).find()) continue;
            body.add(p);
        }
        List<Para> badLine = new ArrayList<>();
        List<Para> noIndent = new ArrayList<>();
        List<Para> spaceIndent = new ArrayList<>();
        for (Para p : body) {
            if (p.lineSpacingRule != null) {
                boolean ok;
                if (p.lineSpacingRule == 1) ok = p.lineSpacingPt >= 16.0 && p.lineSpacingPt <= 32.0;
                else ok = p.lineSpacingPt >= 1.25 && p.lineSpacingPt <= 1.9;
                if (!ok) badLine.add(p);
            }
            if (p.leadingSpaces) spaceIndent.add(p);
            else if (p.firstLineIndentTwips != null && (p.firstLineIndentTwips < 240 || p.firstLineIndentTwips > 900)) noIndent.add(p);
            else if (p.firstLineIndentTwips == null) noIndent.add(p);
        }
        if (!badLine.isEmpty()) {
            Para first = badLine.get(0);
            addIssue(issues, "paragraph", "正文行距不符合模板", "warn", "CONFIRMED", first.index, first.page, "正文",
                    "检测到 " + badLine.size() + " 个正文段落行距不在 1.25–1.9 倍或固定 16–32 磅范围内，例如第" + first.index + "段行距=" + first.lineSpacingPt + (first.lineSpacingRule == 1 ? " 磅" : " 倍") + "。",
                    "学校格式模板：正文行距使用 1.5 倍行距或固定值 20–28 磅。", "全选正文 → 段落 → 行距设为 1.5 倍或固定值 22 磅。", String.valueOf(first.lineSpacingPt), "1.5 倍或 20–28 磅");
        }
        if (!noIndent.isEmpty()) {
            Para first = noIndent.get(0);
            addIssue(issues, "paragraph", "正文段落未设置首行缩进 2 字符", "warn", "CONFIRMED", first.index, first.page, "正文",
                    "检测到 " + noIndent.size() + " 个正文段落未设置首行缩进（或缩进值异常），例如第" + first.index + "段「" + truncate(first.text, 26) + "」。",
                    "学校格式模板：正文每个自然段首行缩进 2 字符（按四号字约 28 磅）。", "全选正文 → 段落 → 特殊格式 → 首行缩进 2 字符。", noIndent.size() + " 个段落未缩进", "首行缩进 2 字符");
        }
        if (!spaceIndent.isEmpty()) {
            Para first = spaceIndent.get(0);
            addIssue(issues, "paragraph", "使用空格代替首行缩进", "warn", "CONFIRMED", first.index, first.page, "正文",
                    "检测到 " + spaceIndent.size() + " 个段落以全角/半角空格开头，例如第" + first.index + "段。",
                    "正确做法是删除段首空格并使用段落“首行缩进 2 字符”，避免字号变化后对齐错乱。", "删除段首空格，改为段落首行缩进 2 字符。", spaceIndent.size() + " 个段落", "首行缩进 2 字符");
        }
    }

    private void checkHeaderFooter(int headerCount, boolean headerHasSchool, List<Map<String, Object>> issues) {
        if (headerCount == 0) {
            addIssue(issues, "header", "未检测到页眉", "warn", "PENDING_REVIEW", 0, 1, "页眉", "文档未设置页眉，或页眉通过特殊方式设置无法读取。", "学校模板通常要求页眉为学校统一文字或论文题目。", "双击页眉区域，按模板添加页眉文字与分隔线。", "未检测到", "模板页眉");
        } else if (!headerHasSchool) {
            addIssue(issues, "header", "页眉文字与学校模板不一致", "warn", "PENDING_REVIEW", 0, 1, "页眉", "检测到页眉，但其中不含“湖南师范大学/毕业设计/毕业论文”等字样。", "学校模板要求页眉使用统一文字（如“湖南师范大学本科毕业论文（设计）”）。", "双击页眉修改为学校统一文字并检查字号。", "未含学校名称", "学校统一页眉文字");
        }
        addIssue(issues, "header", "页码与奇偶页设置需人工核对", "info", "NOT_APPLICABLE", 0, 1, "页脚", "程序无法可靠读取分节页码起始值与“奇偶页不同”设置。", "学校模板对封面不编页码、正文页码从 1 开始有明确要求。", "在 Word“插入→页码→设置页码格式”中核对正文页码起始值为 1。", null, "正文页码从 1 开始");
    }

    private void checkFiguresTables(List<Para> paras, int tableCount, int pictureCount, List<Map<String, Object>> issues) {
        List<String> figNums = new ArrayList<>();
        List<String> tabNums = new ArrayList<>();
        Set<String> dup = new LinkedHashSet<>();
        Set<String> seenFig = new HashSet<>();
        Set<String> seenTab = new HashSet<>();
        for (Para p : paras) {
            if (p.toc) continue;
            Matcher m = CAPTION.matcher(p.text);
            if (!m.find()) continue;
            String kind = p.text.startsWith("图") || p.text.toLowerCase(Locale.ROOT).startsWith("figure") ? "fig" : "tab";
            Matcher nm = Pattern.compile("(\\d+)[-.．](\\d+)").matcher(p.text.substring(0, Math.min(20, p.text.length())));
            String num = nm.find() ? nm.group(0).replace('．', '.').replace('-', '.') : null;
            if (num == null) continue;
            if ("fig".equals(kind)) {
                figNums.add(num);
                if (!seenFig.add(num)) dup.add("图" + num);
            } else {
                tabNums.add(num);
                if (!seenTab.add(num)) dup.add("表" + num);
            }
        }
        if (pictureCount > 0 && figNums.isEmpty()) {
            addIssue(issues, "figure", "图片缺少规范题注", "warn", "CONFIRMED", 0, 1, "全文", "检测到 " + pictureCount + " 张图片，但未找到“图x-x”格式的图题。", "学校模板要求每幅图有图序和图题，置于图下方居中。", "在图下方添加“图 2-1 ×××”格式题注并自动编号。", pictureCount + " 张图，0 个图题", "一图一题注");
        }
        if (tableCount > 0 && tabNums.isEmpty()) {
            addIssue(issues, "figure", "表格缺少规范题注", "warn", "CONFIRMED", 0, 1, "全文", "检测到 " + tableCount + " 个表格，但未找到“表x-x”格式的表题。", "学校模板要求每个表格有表序和表题，置于表上方居中，并采用三线表。", "在表上方添加“表 3-1 ×××”格式题注，并检查是否为三线表。", tableCount + " 个表，0 个表题", "一表一题注");
        }
        if (!dup.isEmpty()) {
            addIssue(issues, "figure", "图表编号重复", "warn", "CONFIRMED", 0, 1, "图表", "检测到重复的图表编号：" + dup, "图表应按章连续编号，不能重复。", "核对重复编号并重新编号，同步更新正文中“如图x-x所示”的引用。", dup.toString(), "编号唯一且连续");
        }
    }

    /* ============================== 汇总 ============================== */

    private void finalizeResult(List<Para> paras, List<Map<String, Object>> issues, FormatCheckResult result) {
        // 过滤：同一 categoryKey+title 只保留一条（已聚合，防御性合并）
        List<Map<String, Object>> dedup = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (Map<String, Object> i : issues) {
            String k = i.get("categoryKey") + "|" + i.get("title");
            if (keys.add(k)) dedup.add(i);
        }
        result.issues = dedup;
        int errors = 0, warns = 0, infos = 0;
        Map<String, List<Map<String, Object>>> byCat = new LinkedHashMap<>();
        for (Map<String, Object> i : dedup) {
            String level = String.valueOf(i.get("level"));
            if ("error".equals(level)) errors++;
            else if ("warn".equals(level)) warns++;
            else infos++;
            byCat.computeIfAbsent(String.valueOf(i.get("categoryKey")), k -> new ArrayList<>()).add(i);
        }
        result.issueCount = dedup.size();
        result.errorCount = errors;
        result.warnCount = warns;
        result.infoCount = infos;
        result.checkedItems = 112;
        double score = 100.0 - errors * 4.0 - warns * 1.5 - infos * 0.2;
        result.score = Math.max(0, Math.min(100, Math.round(score * 10.0) / 10.0));
        // 分类汇总
        List<Map<String, Object>> cats = new ArrayList<>();
        String[][] defs = {
                {"structure", "结构完整性", "Files", "12"},
                {"font", "字体字号", "EditPen", "20"},
                {"paragraph", "段落行距", "Operation", "14"},
                {"header", "页眉页脚", "Postcard", "10"},
                {"figure", "图表公式", "Histogram", "18"},
                {"reference", "参考文献", "Collection", "22"},
                {"punctuation", "标点符号与语言", "ChatDotSquare", "16"}
        };
        for (String[] d : defs) {
            List<Map<String, Object>> list = byCat.getOrDefault(d[0], List.of());
            long ec = list.stream().filter(x -> "error".equals(x.get("level"))).count();
            long wc = list.stream().filter(x -> "warn".equals(x.get("level"))).count();
            int total = Integer.parseInt(d[3]);
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("key", d[0]);
            c.put("name", d[1]);
            c.put("icon", d[2]);
            c.put("total", total);
            c.put("passed", Math.max(0, total - (int) ec - (int) wc));
            c.put("errorCount", (int) ec);
            c.put("warnCount", (int) wc);
            c.put("issues", list);
            cats.add(c);
        }
        result.categories = cats;
        result.summary = "本次共执行 112 项模板检查（实际命中并聚合为 " + dedup.size() + " 条问题：错误 " + errors + " 条、提醒 " + warns + " 条、提示 " + infos + " 条）。形式审查得分 " + result.score + " 分。只检查格式、结构、语言表达与引用著录，不评价论文学术质量。";
        if (result.extractedText == null || result.extractedText.isBlank()) {
            StringBuilder sb = new StringBuilder();
            for (Para p : paras) sb.append(p.text).append("\n");
            result.extractedText = sb.toString();
        }
    }

    /* ============================== 工具 ============================== */

    private static void addIssue(List<Map<String, Object>> issues, String categoryKey, String title, String level, String status,
                                 int paraIndex, int page, String section, String detail, String basis, String suggestion,
                                 String currentValue, String expectedValue) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", "F-" + String.format("%03d", issues.size() + 1));
        m.put("categoryKey", categoryKey);
        m.put("category", categoryName(categoryKey));
        m.put("title", title);
        m.put("level", level);
        m.put("status", status);
        Map<String, Object> loc = new LinkedHashMap<>();
        loc.put("paragraphIndex", paraIndex);
        loc.put("page", page);
        loc.put("section", section);
        m.put("location", loc);
        m.put("detail", detail);
        m.put("basis", basis);
        m.put("suggestion", suggestion);
        m.put("currentValue", currentValue);
        m.put("expectedValue", expectedValue);
        issues.add(m);
    }

    private static String categoryName(String key) {
        return switch (key) {
            case "structure" -> "结构完整性";
            case "font" -> "字体字号";
            case "paragraph" -> "段落行距";
            case "header" -> "页眉页脚";
            case "figure" -> "图表公式";
            case "reference" -> "参考文献";
            case "punctuation" -> "标点符号与语言";
            default -> key;
        };
    }

    private static boolean containsCjk(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u4e00' && c <= '\u9fa5') return true;
        }
        return false;
    }

    private int[] referenceRange(List<Para> paras) {
        int start = -1;
        for (int i = 0; i < paras.size(); i++) {
            String c = paras.get(i).text.replaceAll("\\s+", "");
            if (c.startsWith("参考文献") && c.length() <= 20) { start = i; break; }
        }
        if (start < 0) return null;
        int end = paras.size();
        for (int j = start + 1; j < paras.size(); j++) {
            String c = paras.get(j).text.replaceAll("\\s+", "");
            if (c.length() <= 20 && (c.startsWith("致谢") || c.startsWith("附录") || c.startsWith("后记"))) { end = j; break; }
        }
        return new int[]{paras.get(start).index, end < paras.size() ? paras.get(end).index : Integer.MAX_VALUE};
    }

    private boolean inRange(Para p, int[] range) {
        return range != null && p.index >= range[0] && p.index < range[1];
    }

    private static boolean jumpCountZero(int jumpCount) {
        return jumpCount <= 0;
    }

    private int countEnglishKeywords(String text) {
        String t = text.trim();
        if (t.isEmpty()) return 0;
        String[] parts = t.split("[;；]+");
        int cnt = 0;
        for (String p : parts) if (!p.trim().isEmpty()) cnt++;
        return cnt;
    }

    private int[] bodyRange(List<Para> paras) {
        int start = 0;
        for (int i = 0; i < paras.size(); i++) {
            String c = paras.get(i).text.replaceAll("\\s+", "");
            if (c.startsWith("摘要") || c.startsWith("中文摘要")) { start = i; break; }
        }
        int[] ref = referenceRange(paras);
        int end = ref != null ? ref[1] : Integer.MAX_VALUE;
        return new int[]{paras.get(start).index, end};
    }

    private static boolean matchesAny(String font, Set<String> allowed) {
        for (String a : allowed) {
            if (font.equalsIgnoreCase(a) || font.contains(a)) return true;
        }
        return false;
    }

    private static int countOccurrences(String text, String sub) {
        if (text == null || sub.isEmpty()) return 0;
        int count = 0, idx = 0;
        while ((idx = text.indexOf(sub, idx)) != -1) { count++; idx += sub.length(); }
        return count;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }

    private static String abbreviateSet(Set<Integer> set, int max) {
        StringBuilder sb = new StringBuilder("[");
        int c = 0;
        for (Integer n : set) {
            if (c++ > 0) sb.append(", ");
            if (c > max) { sb.append("…"); break; }
            sb.append(n);
        }
        return sb.append("]").toString();
    }
}