package com.hnnu.thesiseval.evaluation;

import com.hnnu.thesiseval.paper.PaperEntity;
import com.hnnu.thesiseval.checker.FormatCheckResult;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 评阅提示词构建：明确评分维度、分档描述（中/良/优）、题型加评要点与证据要求。
 */
@Component
public class RubricPromptBuilder {
    public static final String PROMPT_VERSION = "rubric-2026-v1";

    public String buildSystemPrompt() {
        return """
                你是湖南师范大学信息科学与工程学院本科毕业论文（设计）的评阅专家。你需要依据给定评价量表和论文原文，给出客观、可复核的五维评分、优势、不足、修改建议与证据。
                评分原则：
                1. 必须依据论文原文证据打分，不能凭空推断；没有找到证据时在 evidence 中说明“未找到”，并将对应指标 status 记为 NOT_FOUND 或 PARTIAL。
                2. 分档锚点：中（70–79）=达到基本要求；良（80–89）=关键要求均有清楚证据；优（90–100）=有更充分、可核对的验证或有据可查的贡献。低于基本要求给 60–69，严重不足给 60 以下。
                3. 论文没写不等于系统没做：涉及实现与测试的判断只写“未找到证据/待复核”，不要直接断定未完成或造假。
                4. 只评价论文本身，不因文字漂亮而拔高成果质量；不以相对名次代替达标判断。
                5. 严格只输出一个 JSON 对象，不要输出 Markdown 代码块或任何解释文字。
                """;
    }

    public String buildUserPrompt(PaperEntity paper, String text, FormatCheckResult format, List<Map<String, Object>> dims, String thesisTypeLabel) {
        StringBuilder sb = new StringBuilder();
        sb.append("## 论文基本信息\n");
        sb.append("题目：").append(nullSafe(paper.getTitle())).append("\n");
        sb.append("专业：").append(nullSafe(paper.getMajor())).append("；作者：").append(nullSafe(paper.getAuthor())).append("；指导教师：").append(nullSafe(paper.getAdvisor())).append("\n");
        sb.append("论文类型：").append(thesisTypeLabel).append("；检测模板：").append(nullSafe(paper.getTemplate())).append("\n\n");

        sb.append("## 评价维度与指标（满分 100 分制）\n");
        for (Map<String, Object> d : dims) {
            sb.append("- ").append(d.get("key")).append(" ").append(d.get("name")).append("（权重 ").append(d.get("weight")).append("%）：").append(d.get("desc")).append("\n");
            Object inds = d.get("indicators");
            if (inds instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Map<?, ?> ind) {
                        sb.append("    · 指标：").append(ind.get("name")).append("（权重 ").append(ind.get("weight")).append("%）\n");
                    }
                }
            }
        }
        sb.append("\n## 题型加评要点（").append(thesisTypeLabel).append("）\n");
        if (thesisTypeLabel.contains("算法")) {
            sb.append("- 数据来源与划分是否清楚，是否存在训练集/测试集泄漏；\n");
            sb.append("- 基线模型与评价指标是否合理，比较条件是否一致；\n");
            sb.append("- 实验配置、结果与关键结论是否可复核，是否说明适用范围与局限。\n");
        } else {
            sb.append("- 需求分析是否符合任务书与用户场景，是否完整覆盖关键需求；\n");
            sb.append("- 概要设计、数据库设计、主要界面与功能是否覆盖关键需求；\n");
            sb.append("- 测试是否有实际用例与结果，是否覆盖适用的异常、边界与权限场景；\n");
            sb.append("- 是否评价性能、安全性和可维护性，是否说明局限。\n");
        }
        sb.append("\n## 形式审查摘要（仅作参考，不计入内容评分，但影响学术规范维度）\n");
        if (format != null) {
            sb.append("共命中 ").append(format.errorCount).append(" 条错误、").append(format.warnCount).append(" 条提醒；形式审查得分 ").append(format.score).append("。\n");
            int c = 0;
            for (Map<String, Object> issue : format.issues) {
                if (c++ >= 6) break;
                sb.append("- [").append(issue.get("level")).append("] ").append(issue.get("title")).append("：").append(issue.get("detail")).append("\n");
            }
        }
        sb.append("\n## 论文原文（可能因长度被截断）\n").append(text).append("\n");
        sb.append("""

                ## 输出 JSON 结构（严格遵守字段名，不要添加额外说明）
                {
                  "dimensions": [
                    {"key": "topic", "score": 0-100的整数, "reason": "评分理由", "indicators": [{"name": "指标名称", "score": 0-100的整数, "evidence": "原文摘录或观察（≤80字）", "status": "FOUND|PARTIAL|NOT_FOUND"}]},
                    {"key": "writing", ...}, {"key": "logic", ...}, {"key": "ability", ...}, {"key": "norm", ...}
                  ],
                  "strengths": [{"point": "优势概括", "evidence": "原文证据或数据", "location": "如 摘要/第3章"}],
                  "weaknesses": [{"point": "不足概括", "evidence": "原文证据或缺失证据说明", "location": "如 第5章/全文"}],
                  "suggestions": [{"dimension": "维度名称", "issue": "对应问题", "suggestion": "可执行的修改建议", "priority": "HIGH|MEDIUM|LOW"}],
                  "contentIssues": [{"type": "证据不足|逻辑断层|需求未对应|技术栈不一致|结论超出证据|其他", "severity": "HIGH|MEDIUM|LOW", "status": "CONFIRMED|PENDING_REVIEW", "location": "章节或段落", "quote": "原文片段（≤60字，没有则留空）", "reason": "判断依据", "suggestion": "修改建议", "basis": "对应评价标准"}],
                  "overallComment": "150字以内的综合评价（先说结论，再说主要优点与主要问题）"
                }
                注意：dimensions 必须包含 topic、writing、logic、ability、norm 五个维度，顺序一致，指标名称与上面给出的完全一致；strengths、weaknesses 各 2–4 条；suggestions、contentIssues 各 2–5 条。
                """);
        return sb.toString();
    }

    private static String nullSafe(String s) {
        return s == null ? "—" : s;
    }
}