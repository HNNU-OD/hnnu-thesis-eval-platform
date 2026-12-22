package com.hnnu.thesiseval.paper;

import com.hnnu.thesiseval.checker.TextExtractor;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从论文文档（封面/题名页）中自动提取基本信息：
 * 题目、作者、学号、学院、专业、指导教师。
 * 支持 .docx 表格型封面（如“题目（中文）：｜xxx”“学    号：｜xxx”）以及纯文本型封面（.doc/.pdf）。
 */
@Service
public class PaperMetaExtractor {

    private static final List<String> KNOWN_MAJORS = List.of(
            "计算机科学与技术", "软件工程", "数据科学与大数据技术", "人工智能", "通信工程", "电子信息工程"
    );

    private static final Pattern STUDENT_NO = Pattern.compile("[A-Za-z0-9]{6,20}");
    private static final Pattern GRADE_PREFIX = Pattern.compile("^\\d{4}\\s*级");
    private static final Pattern CLASS_SUFFIX = Pattern.compile("\\d*班$");

    private final TextExtractor textExtractor;

    public PaperMetaExtractor(TextExtractor textExtractor) {
        this.textExtractor = textExtractor;
    }

    public Map<String, Object> extract(Path file) {
        TextExtractor.ExtractResult result = textExtractor.extract(file);
        Map<String, String> values = new LinkedHashMap<>();
        values.put("title", "");
        values.put("author", "");
        values.put("studentNo", "");
        values.put("college", "");
        values.put("major", "");
        values.put("advisor", "");

        List<String> lines = result.lines() == null ? List.of() : result.lines();
        int limit = Math.min(lines.size(), 140);
        for (int i = 0; i < limit; i++) {
            String line = lines.get(i);
            if (line == null || line.isBlank()) continue;
            String[] kv = splitKeyValue(line);
            if (kv == null) continue;
            apply(kv[0], kv[1], values);
        }

        // 表格/PDF 文本行可能被拆分或合并，未识别的字段再按整段文本正则兜底
        if (result.text() != null && !result.text().isBlank()) {
            String head = result.text().length() > 8000 ? result.text().substring(0, 8000) : result.text();
            fillMissingByRegex(head, values);
        }

        // 题目兜底：取封面表格之后、摘要之前最像题目的短行
        if (values.get("title").isBlank()) {
            String guess = guessTitle(lines, limit);
            if (!guess.isBlank()) values.put("title", guess);
        }

        values.put("major", normalizeMajor(values.get("major")));
        values.put("title", cleanValue(values.get("title"), 80));
        values.put("author", cleanValue(values.get("author"), 30));
        values.put("college", cleanCollege(values.get("college")));
        values.put("advisor", cleanValue(values.get("advisor"), 30));
        values.put("studentNo", cleanStudentNo(values.get("studentNo")));

        List<String> found = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        Map<String, String> labels = Map.of(
                "title", "论文题目", "author", "作者姓名", "studentNo", "学号",
                "college", "学院", "major", "专业", "advisor", "指导教师"
        );
        for (String key : values.keySet()) {
            if (values.get(key) == null || values.get(key).isBlank()) missing.add(labels.get(key));
            else found.add(labels.get(key));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.putAll(values);
        out.put("foundFields", found);
        out.put("missingFields", missing);
        if (!result.supported()) {
            out.put("notice", result.warning() == null ? "未能解析文档内容，请手动填写论文信息" : result.warning());
        } else if (found.isEmpty()) {
            out.put("notice", "未从文档中识别到封面信息，请手动填写");
        } else if (missing.isEmpty()) {
            out.put("notice", "已从文档封面自动填充论文信息，请核对后提交");
        } else {
            out.put("notice", "已自动填充部分信息，其余字段请手动补充");
        }
        return out;
    }

    /** 将一行拆为“归一化字段名 + 字段值”，无法匹配时返回 null */
    private String[] splitKeyValue(String line) {
        String trimmed = line.trim();
        int pipe = trimmed.indexOf('|');
        if (pipe > 0) {
            String left = normalizeKey(trimmed.substring(0, pipe));
            String right = trimmed.substring(pipe + 1).trim();
            if (!right.isBlank() && isKnownLabel(left)) return new String[]{left, right};
        }
        int colon = indexOfColon(trimmed);
        if (colon > 0) {
            String left = normalizeKey(trimmed.substring(0, colon));
            String right = trimmed.substring(colon + 1).trim();
            if (!right.isBlank() && isKnownLabel(left)) return new String[]{left, right};
        }
        return null;
    }

    private static int indexOfColon(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ':' || c == '：') return i;
        }
        return -1;
    }

    private static String normalizeKey(String s) {
        if (s == null) return "";
        return s.replaceAll("[\\s\\u3000_]+", "")
                .replace('（', '(').replace('）', ')')
                .replace('：', ':').replace(":", "")
                .trim();
    }

    private static boolean isKnownLabel(String key) {
        return labelField(key) != null;
    }

    /** 返回字段 key；无法识别返回 null */
    private static String labelField(String key) {
        if (key.isEmpty()) return null;
        if (key.contains("指导教师") || key.contains("指导老师") || key.equals("导师") || key.equals("指导教师姓名")) return "advisor";
        if (key.contains("学号") || key.contains("学籍号")) return "studentNo";
        if (key.contains("学生姓名") || key.contains("作者姓名") || key.equals("姓名") || key.equals("学生")) return "author";
        if (key.contains("学院") || key.contains("院系") || key.contains("院(系)")) return "college";
        if (key.contains("专业")) {
            // 避开“专业代码”这类不是专业名称的标签
            if (key.contains("代码")) return null;
            return "major";
        }
        if (key.contains("外文") || key.contains("英文")) return null;
        if (key.contains("题目") || key.equals("论文名称") || key.equals("设计名称")) return "title";
        return null;
    }

    private void apply(String key, String rawValue, Map<String, String> values) {
        String field = labelField(key);
        if (field == null) return;
        String current = values.get(field);
        if (current != null && !current.isBlank()) return; // 首次出现优先（封面通常在第一页）

        List<String> parts = new ArrayList<>();
        for (String p : rawValue.split("\\|")) {
            String t = p.trim();
            if (!t.isBlank()) parts.add(t);
        }
        String value = parts.isEmpty() ? rawValue.trim() : String.join(" ", parts);
        value = value.replaceAll("^[\\s:：]+", "").trim();
        // 题目（外文）等内容不应写进中文题目
        if (field.equals("title") && value.matches("^[\\x00-\\x7F\\sA-Za-z0-9,.\\-:;'\"!?()]+$")) return;
        if (value.isBlank()) return;
        if (field.equals("studentNo")) {
            Matcher m = STUDENT_NO.matcher(value);
            if (m.find()) value = m.group();
        }
        values.put(field, value);
    }

    private void fillMissingByRegex(String text, Map<String, String> values) {
        String compact = text.replace('\u3000', ' ');
        fillByRegex(compact, values, "title",
                "(?:题目\\s*[（(]?中文[)）]?|中文题目|论文题目|题目)\\s*[:：]\\s*\\|?\\s*([^\\n|]{2,80})");
        fillByRegex(compact, values, "author",
                "(?:学生姓名|作者姓名|姓名)\\s*[:：]\\s*\\|?\\s*([^\\n|]{2,20})");
        fillByRegex(compact, values, "studentNo",
                "(?:学\\s*号|学籍号)\\s*[:：]\\s*\\|?\\s*([A-Za-z0-9]{6,20})");
        fillByRegex(compact, values, "college",
                "(?:学\\s*院|所属学院|院系)\\s*[:：]\\s*\\|?\\s*([^\\n|]{2,40})");
        fillByRegex(compact, values, "major",
                "(?:专业班级|专业年级|专\\s*业)\\s*[:：]\\s*\\|?\\s*([^\\n|]{2,40})");
        fillByRegex(compact, values, "advisor",
                "(?:指导教师|指导老师|导\\s*师)\\s*[:：]\\s*\\|?\\s*([^\\n|]{2,30})");
    }

    private void fillByRegex(String text, Map<String, String> values, String field, String regex) {
        String current = values.get(field);
        if (current != null && !current.isBlank()) return;
        try {
            Matcher m = Pattern.compile(regex).matcher(text);
            if (m.find()) {
                String v = m.group(1).trim();
                // 去掉同一行后面紧跟的其他字段标签
                v = v.replaceAll("\\s+(?:学\\s*号|指导教师|学\\s*院|专\\s*业|题目)\\s*[:：].*$", "").trim();
                if (!v.isBlank()) values.put(field, v);
            }
        } catch (Exception ignored) {
        }
    }

    private String guessTitle(List<String> lines, int limit) {
        for (int i = 0; i < limit; i++) {
            String s = lines.get(i).trim();
            if (s.length() < 6 || s.length() > 60) continue;
            if (s.contains("|") || s.contains("：") || s.contains(":")) continue;
            if (s.matches(".*(本科毕业|毕业设计|毕业论文|诚信声明|原创性声明|摘要|Abstract|关键词|Key\\s*words|专业代码|年\\s*月|大学|学院).*")) continue;
            if (s.matches(".*\\d{4}\\s*年.*")) continue;
            if (s.matches(".*[。；;].*")) continue;
            return s;
        }
        return "";
    }

    private static String cleanValue(String v, int maxLen) {
        if (v == null) return "";
        String s = v.replace('\u3000', ' ').replaceAll("\\s+", " ").trim();
        s = s.replaceAll("[\\s:：|]+$", "").trim();
        if (s.length() > maxLen) s = s.substring(0, maxLen).trim();
        return s;
    }

    private static String cleanCollege(String v) {
        String s = cleanValue(v, 40);
        if (s.isBlank()) return "";
        // 有些封面把学院和专业写在同一单元格：信息科学与工程学院 软件工程
        int idx = s.indexOf(' ');
        if (idx > 0 && s.substring(0, idx).endsWith("学院")) {
            return s.substring(0, idx);
        }
        return s;
    }

    private static String cleanStudentNo(String v) {
        if (v == null) return "";
        Matcher m = STUDENT_NO.matcher(v.replaceAll("\\s+", ""));
        return m.find() ? m.group() : "";
    }

    private static String normalizeMajor(String v) {
        String s = cleanValue(v, 40);
        if (s.isBlank()) return "";
        s = GRADE_PREFIX.matcher(s).replaceFirst("");
        s = CLASS_SUFFIX.matcher(s).replaceFirst("");
        s = s.replaceAll("\\s+", "").trim();
        for (String known : KNOWN_MAJORS) {
            if (s.contains(known)) return known;
        }
        return s;
    }
}