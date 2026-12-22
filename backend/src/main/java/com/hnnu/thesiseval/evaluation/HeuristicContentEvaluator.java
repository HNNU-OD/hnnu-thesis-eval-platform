package com.hnnu.thesiseval.evaluation;

import com.hnnu.thesiseval.checker.FormatCheckResult;
import com.hnnu.thesiseval.paper.PaperEntity;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 可解释的本地启发式评价器（未配置 LLM 时使用，保证无网/无密钥也能演示完整流程）。
 * 所有分数均由论文文本中可统计的证据特征计算，并明确标注 provider=heuristic-demo，不代表真实学术评价。
 */
@Component
public class HeuristicContentEvaluator {

    public ContentEvaluation evaluate(PaperEntity paper, String text, FormatCheckResult format, List<Map<String, Object>> dimDefs) {
        if (text == null) text = "";
        Features f = extractFeatures(paper, text);
        applyFormat(f, format);
        ContentEvaluation ev = new ContentEvaluation();
        ev.provider = "heuristic-demo";
        ev.model = "rule-based-feature-v1";
        ev.promptVersion = "heuristic-v1";
        ev.confidence = 0.62;

        Map<String, Double> scores = new LinkedHashMap<>();
        scores.put("topic", clamp(66 + (f.hasIntro ? 4 : 0) + (f.hasReq ? 3 : 0) + (f.hasTech ? 3 : 0)
                + (f.hasAbstractCn ? 2 : 0) + (f.hasAbstractEn ? 2 : 0) + f.innovK * 5 + f.charsK * 6, 45, 95));
        scores.put("writing", clamp(60 + f.refK * 9 + f.citeK * 6 + f.charsK * 7 + ((f.hasAbstractCn && f.hasAbstractEn) ? 4 : 0)
                + f.subheadK * 4 + (f.hasAck ? 2 : 0) + (f.hasConclusion ? 2 : 0) - Math.min(8, f.warnCount * 0.4), 45, 95));
        scores.put("logic", clamp(60 + f.structK * 12 + (f.hasIntro ? 2 : 0) + (f.hasConclusion ? 3 : 0)
                + f.subheadK * 5 + ((f.hasReq && f.hasDesign && f.hasImpl && f.hasTest) ? 4 : 0) + f.charsK * 3, 45, 95));
        scores.put("ability", clamp(56 + (f.hasReq ? 3 : 0) + (f.hasDesign ? 4 : 0) + (f.hasImpl ? 4 : 0) + (f.hasTest ? 4 : 0)
                + f.expK * 8 + f.dataK * 4 + f.innovK * 5 + Math.min(4, (f.figCount + f.tabCount) * 0.4) + f.charsK * 4, 45, 95));
        scores.put("norm", clamp(78 + f.refK * 6 + f.citeK * 4 + (f.refCount >= 15 ? 3 : 0)
                - f.formatPenalty * 0.8 + (f.hasAck ? 1 : 0) + (f.hasAbstractCn ? 2 : 0), 45, 96));

        double weighted = 0, weightSum = 0;
        for (Map<String, Object> def : dimDefs) {
            String key = String.valueOf(def.get("key"));
            double w = def.get("weight") instanceof Number n ? n.doubleValue() : 20;
            double score = scores.getOrDefault(key, 70.0);
            weighted += score * w;
            weightSum += w;

            Map<String, Object> dim = new LinkedHashMap<>();
            dim.put("key", key);
            dim.put("name", def.get("name"));
            dim.put("weight", w);
            dim.put("score", (int) Math.round(score));
            dim.put("level", levelOf(score));
            dim.put("reason", reasonFor(key, f, score));
            List<Map<String, Object>> inds = new ArrayList<>();
            Object rawInds = def.get("indicators");
            int idx = 0;
            if (rawInds instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Map<?, ?> defInd) {
                        String name = String.valueOf(defInd.get("name"));
                        double iw = defInd.get("weight") instanceof Number n ? n.doubleValue() : 10;
                        int offset = ((idx * 5 + key.hashCode() % 3) % 5) - 2;
                        int iscore = (int) Math.round(clamp(score + offset, 40, 98));
                        Map<String, Object> ind = new LinkedHashMap<>();
                        ind.put("name", name);
                        ind.put("weight", iw);
                        ind.put("score", iscore);
                        ind.put("evidence", indicatorEvidence(key, name, f, text));
                        ind.put("status", indicatorStatus(key, name, f));
                        inds.add(ind);
                        idx++;
                    }
                }
            }
            dim.put("indicators", inds);
            ev.dimensions.add(dim);
        }
        ev.rawWeightedScore = weightSum <= 0 ? 70 : Math.round(weighted / weightSum * 10.0) / 10.0;

        buildStrengths(ev, f);
        buildWeaknesses(ev, f, paper);
        buildSuggestions(ev, f, paper);
        buildContentIssues(ev, f, text, paper);
        ev.evidence = collectEvidence(f, ev.dimensions);
        ev.overallComment = buildOverallComment(ev, f);
        return ev;
    }

    /* ============================== 特征统计 ============================== */

    static class Features {
        int chars, cjkChars;
        boolean hasAbstractCn, hasAbstractEn, hasIntro, hasTech, hasReq, hasDesign, hasImpl, hasTest, hasConclusion, hasReferences, hasAck, hasAppendix;
        int refCount, citationCount, figCount, tabCount, subHeadCount, chapterCount;
        int expSignals, dataSplitSignals, innovSignals, designSignals;
        double charsK, refK, citeK, expK, dataK, innovK, structK, subheadK;
        int errorCount, warnCount;
        double formatPenalty;
        String techStackHint = "";
    }

    private Features extractFeatures(PaperEntity paper, String text) {
        Features f = new Features();
        f.chars = text.replaceAll("\\s+", "").length();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u4e00' && c <= '\u9fa5') f.cjkChars++;
        }
        String compact = text.replaceAll("\\s+", "");
        f.hasAbstractCn = compact.contains("摘要");
        f.hasAbstractEn = text.toLowerCase(Locale.ROOT).contains("abstract");
        f.hasIntro = containsAny(compact, "绪论", "引言");
        f.hasTech = containsAny(compact, "相关技术", "关键技术", "相关理论", "理论基础", "技术基础");
        f.hasReq = containsAny(compact, "需求分析", "系统需求", "功能需求", "需求获取");
        f.hasDesign = containsAny(compact, "总体设计", "系统设计", "概要设计", "架构设计", "数据库设计");
        f.hasImpl = containsAny(compact, "系统实现", "功能实现", "实现过程", "核心模块实现", "详细实现");
        f.hasTest = containsAny(compact, "系统测试", "测试用例", "测试环境", "功能测试", "实验验证", "实验结果");
        f.hasConclusion = containsAny(compact, "结论", "总结与展望", "结束语");
        f.hasReferences = compact.contains("参考文献");
        f.hasAck = containsAny(compact, "致谢", "后记");
        f.hasAppendix = compact.contains("附录");

        int refStart = text.lastIndexOf("参考文献");
        String bodyText = refStart > 0 ? text.substring(0, refStart) : text;
        String refText = refStart > 0 ? text.substring(refStart) : "";
        Matcher refM = Pattern.compile("(?m)^\\s*[\\[［](\\d+)[\\]］]").matcher(refText);
        while (refM.find()) f.refCount++;
        if (f.refCount == 0 && f.hasReferences) {
            Matcher alt = Pattern.compile("\\[(J|M|C|D|R|S|P|N|EB/OL|DB/OL)\\]").matcher(refText);
            while (alt.find()) f.refCount++;
        }
        Matcher citeM = Pattern.compile("\\[\\d+(?:\\s*[-–—,，、]\\s*\\d+)*\\]").matcher(bodyText);
        while (citeM.find()) f.citationCount++;

        f.figCount = countMatches(text, "(?m)^\\s*图\\s*\\d+([-.．]\\d+)*");
        f.tabCount = countMatches(text, "(?m)^\\s*表\\s*\\d+([-.．]\\d+)*");
        f.subHeadCount = countMatches(text, "(?m)^\\s*\\d+\\.\\d+(\\.\\d+)?[\\s、.．]?\\s*[^\\d\\s]");
        f.chapterCount = countMatches(text, "(?m)^\\s*(第[一二三四五六七八九十]+章|\\d+[\\s、.．]+[^\\d.．\\s])");

        f.expSignals = countKeywords(bodyText, "实验", "测试", "对比", "基线", "消融", "指标", "准确率", "召回率", "F1",
                "精确率", "性能", "响应时间", "吞吐量", "用例", "边界", "异常", "权限", "覆盖率", "误差", "训练集", "验证集", "测试集");
        f.dataSplitSignals = countKeywords(bodyText, "训练集", "测试集", "验证集", "数据划分", "交叉验证", "数据集", "样本");
        f.innovSignals = countKeywords(bodyText, "创新", "改进", "优化", "提出", "贡献", "融合", "首次", "对比实验", "优于");
        f.designSignals = countKeywords(bodyText, "模块", "接口", "数据库", "表结构", "E-R", "架构", "流程图", "界面");

        int present = 0;
        if (f.hasIntro) present++;
        if (f.hasTech) present++;
        if (f.hasReq) present++;
        if (f.hasDesign) present++;
        if (f.hasImpl) present++;
        if (f.hasTest) present++;
        if (f.hasConclusion) present++;
        f.structK = present / 7.0;
        f.charsK = Math.min(1.0, f.cjkChars / 15000.0);
        f.refK = Math.min(1.0, f.refCount / 25.0);
        f.citeK = Math.min(1.0, f.citationCount / 25.0);
        f.expK = Math.min(1.0, f.expSignals / 16.0);
        f.dataK = f.dataSplitSignals > 0 ? 1.0 : 0.0;
        f.innovK = Math.min(1.0, f.innovSignals / 4.0);
        f.subheadK = Math.min(1.0, f.subHeadCount / 15.0);
        f.errorCount = 0; f.warnCount = 0;
        f.formatPenalty = 0;
        return f;
    }

    private void applyFormat(Features f, FormatCheckResult format) {
        if (format == null) return;
        f.errorCount = format.errorCount;
        f.warnCount = format.warnCount;
        f.formatPenalty = Math.min(18, format.errorCount * 2.0 + format.warnCount * 0.7);
    }

    /* ============================== 文案生成 ============================== */

    private String reasonFor(String key, Features f, double score) {
        return switch (key) {
            case "topic" -> "选题与专业方向契合度可从摘要/绪论判断；结构覆盖 " + Math.round(f.structK * 7) + "/7 个核心章节，正文约 " + f.cjkChars
                    + " 字，创新/改进相关表述出现 " + f.innovSignals + " 次，综合评定 " + Math.round(score) + " 分。";
            case "writing" -> "参考文献 " + f.refCount + " 条、正文引用标注约 " + f.citationCount + " 处，二级/三级标题约 " + f.subHeadCount
                    + " 个，摘要" + (f.hasAbstractCn && f.hasAbstractEn ? "中英文齐全" : "不完整") + "，综合评定 " + Math.round(score) + " 分。";
            case "logic" -> "核心章节（绪论/技术/需求/设计/实现/测试/结论）覆盖 " + Math.round(f.structK * 7) + "/7，"
                    + (f.hasReq && f.hasDesign && f.hasImpl && f.hasTest ? "“需求—设计—实现—测试”链路完整" : "“需求—设计—实现—测试”链路存在缺口")
                    + "，综合评定 " + Math.round(score) + " 分。";
            case "ability" -> "实验/测试/指标等证据词出现 " + f.expSignals + " 次，设计相关表述 " + f.designSignals + " 次，图表题注约 "
                    + (f.figCount + f.tabCount) + " 个，数据划分相关词 " + f.dataSplitSignals + " 次，综合评定 " + Math.round(score) + " 分。";
            case "norm" -> "形式审查命中错误 " + f.errorCount + " 条、提醒 " + f.warnCount + " 条，参考文献与引用标注情况见上，综合评定 " + Math.round(score) + " 分。";
            default -> "综合评定 " + Math.round(score) + " 分。";
        };
    }

    private String indicatorEvidence(String key, String name, Features f, String text) {
        List<String> keys = switch (name) {
            case "选题方向契合度" -> List.of("选题", "研究背景", "专业");
            case "研究价值与实践意义" -> List.of("意义", "价值", "应用场景");
            case "文献调研充分性" -> List.of("研究现状", "国内外", "参考文献");
            case "工作量与进度安排" -> List.of("研究内容", "工作量", "安排");
            case "文字表达" -> List.of("摘要", "关键词");
            case "层次体系与结构组织" -> List.of("绪论", "需求分析", "系统设计");
            case "逻辑分析与论证充分性" -> List.of("因此", "结果表明", "分析");
            case "综合应用知识能力" -> List.of("架构", "框架", "设计");
            case "分析解决问题能力" -> List.of("测试", "实验", "问题");
            case "创新能力" -> List.of("创新", "改进", "优化");
            case "行文规范" -> List.of("图", "表", "摘要");
            case "引用与参考文献规范" -> List.of("参考文献", "[1]");
            default -> List.of("摘要");
        };
        String sentence = findSentence(text, keys);
        if (sentence == null) {
            if ("引用与参考文献规范".equals(name)) return "未在正文中识别到规范引用标注；参考文献条目 " + f.refCount + " 条。";
            if ("文献调研充分性".equals(name)) return "参考文献 " + f.refCount + " 条，正文引用 " + f.citationCount + " 处。";
            return "未直接定位到对应原文句子（统计特征：" + name + "相关词出现较少）。";
        }
        return "原文：「" + sentence + "」";
    }

    private String indicatorStatus(String key, String name, Features f) {
        if ("引用与参考文献规范".equals(name)) return f.refCount >= 8 && f.citationCount > 0 ? "FOUND" : (f.refCount > 0 ? "PARTIAL" : "NOT_FOUND");
        if ("文献调研充分性".equals(name)) return f.refCount >= 15 ? "FOUND" : (f.refCount >= 5 ? "PARTIAL" : "NOT_FOUND");
        if ("分析解决问题能力".equals(name) || "创新能力".equals(name)) return f.expSignals >= 8 ? "FOUND" : (f.expSignals >= 3 ? "PARTIAL" : "NOT_FOUND");
        if ("层次体系与结构组织".equals(name)) return f.structK >= 0.85 ? "FOUND" : (f.structK >= 0.5 ? "PARTIAL" : "NOT_FOUND");
        if ("研究价值与实践意义".equals(name)) return f.hasIntro ? "FOUND" : "PARTIAL";
        return "FOUND";
    }

    private void buildStrengths(ContentEvaluation ev, Features f) {
        List<String> sections = new ArrayList<>();
        if (f.hasIntro) sections.add("绪论");
        if (f.hasTech) sections.add("相关技术");
        if (f.hasReq) sections.add("需求分析");
        if (f.hasDesign) sections.add("系统设计");
        if (f.hasImpl) sections.add("系统实现");
        if (f.hasTest) sections.add("系统测试");
        if (f.hasConclusion) sections.add("结论");
        if (f.structK >= 0.85) addPoint(ev.strengths, "章节结构完整，覆盖" + String.join("、", sections) + "等核心部分。", "检测到 " + sections.size() + "/7 个核心章节标题", "目录/各章标题");
        if (f.refCount >= 15) addPoint(ev.strengths, "文献调研较充分，参考文献 " + f.refCount + " 条、正文引用标注约 " + f.citationCount + " 处。", "参考文献 " + f.refCount + " 条，正文 [n] 引用 " + f.citationCount + " 处", "参考文献/正文");
        if (f.expSignals >= 8) addPoint(ev.strengths, "实验与测试证据较充分，能围绕指标、用例与对比展开说明。", "实验/测试/指标/用例等证据词出现 " + f.expSignals + " 次", "测试/实验章节");
        if (f.charsK >= 0.75) addPoint(ev.strengths, "工作量较饱满，正文篇幅约 " + f.cjkChars + " 字。", "正文中文字符约 " + f.cjkChars + " 字", "全文");
        if (f.innovSignals >= 2) addPoint(ev.strengths, "论文能够说明改进思路或创新点。", "创新/改进/优化/提出等表述出现 " + f.innovSignals + " 次", "摘要/绪论/结论");
        if (f.figCount + f.tabCount >= 6) addPoint(ev.strengths, "图表使用较规范，能支撑系统设计与实验结果说明。", "识别到图题 " + f.figCount + " 个、表题 " + f.tabCount + " 个", "全文");
        if (ev.strengths.isEmpty()) {
            Map<String, Object> best = ev.dimensions.stream().max(Comparator.comparingDouble(d -> ((Number) d.get("score")).doubleValue())).orElse(null);
            addPoint(ev.strengths, "在“" + (best == null ? "综合" : best.get("name")) + "”维度相对表现较好。", best == null ? "" : String.valueOf(best.get("reason")), "全文");
        }
    }

    private void buildWeaknesses(ContentEvaluation ev, Features f, PaperEntity paper) {
        List<String> missing = new ArrayList<>();
        if (!f.hasIntro) missing.add("绪论");
        if (!f.hasReq) missing.add("需求分析");
        if (!f.hasDesign) missing.add("系统设计");
        if (!f.hasImpl) missing.add("系统实现");
        if (!f.hasTest) missing.add("系统测试/实验");
        if (!f.hasConclusion) missing.add("结论");
        if (!missing.isEmpty()) addPoint(ev.weaknesses, "章节结构不完整，未检测到：" + String.join("、", missing) + "。", "核心章节覆盖 " + Math.round(f.structK * 7) + "/7", "全文");
        if (f.refCount < 10) addPoint(ev.weaknesses, "参考文献数量偏少（" + f.refCount + " 条），文献调研支撑不足。", "仅识别到 " + f.refCount + " 条参考文献", "参考文献");
        if (f.citationCount < 5) addPoint(ev.weaknesses, "正文引用标注不足（约 " + f.citationCount + " 处），部分论述缺少文献依据。", "正文 [n] 引用约 " + f.citationCount + " 处", "正文");
        if (f.expSignals < 6) addPoint(ev.weaknesses, "实验与测试证据不足，缺少可核对的用例、指标或对比结果。", "实验/测试/指标等证据词仅 " + f.expSignals + " 次", "测试/实验章节");
        if ("ALGORITHM".equals(paper.getThesisType()) && f.dataSplitSignals == 0) addPoint(ev.weaknesses, "算法实验类论文未说明数据集来源与训练/验证/测试集划分。", "未检测到训练集/测试集/验证集/数据划分等表述", "实验章节");
        if (f.figCount + f.tabCount < 3) addPoint(ev.weaknesses, "图表支撑偏少，系统设计与实验结果的可视化说明不足。", "仅识别到图表题注约 " + (f.figCount + f.tabCount) + " 个", "全文");
        if (f.formatPenalty >= 6) addPoint(ev.weaknesses, "格式与行文规范问题较多，形式审查命中错误 " + f.errorCount + " 条、提醒 " + f.warnCount + " 条。", "形式审查得分与问题清单", "见形式审查报告");
        if (f.charsK < 0.5) addPoint(ev.weaknesses, "论文篇幅偏短（正文约 " + f.cjkChars + " 字），工作量可能不饱满。", "正文中文字符约 " + f.cjkChars + " 字", "全文");
        if (f.innovSignals < 1) addPoint(ev.weaknesses, "未清晰说明本文的改进点、创新点或与已有工作的差异。", "未检测到创新/改进/优化等表述", "摘要/绪论/结论");
        if (ev.weaknesses.isEmpty()) addPoint(ev.weaknesses, "未发现明显硬伤，但创新点凝练与对比实验深度仍有提升空间。", "各维度均达到基本要求", "全文");
    }

    private void buildSuggestions(ContentEvaluation ev, Features f, PaperEntity paper) {
        if (!f.hasTest) addSuggestion(ev, "专业能力", "缺少系统测试/实验章节", "补充测试环境、测试用例（覆盖正常、异常、边界、权限场景）与测试结果表，并给出分析。", "HIGH");
        if (f.expSignals < 6) addSuggestion(ev, "专业能力", "实验证据不足", "补充基线对比、评价指标、参数设置与结果分析；算法类论文补充消融实验与误差分析。", "HIGH");
        if ("ALGORITHM".equals(paper.getThesisType()) && f.dataSplitSignals == 0) addSuggestion(ev, "专业能力", "数据划分未说明", "明确数据集来源、样本量、训练/验证/测试集划分比例与随机种子，说明如何避免数据泄漏。", "HIGH");
        if (f.refCount < 10) addSuggestion(ev, "写作安排", "参考文献不足", "补充近 5 年相关领域的期刊/会议文献，保证正文与文后列表一一对应。", "MEDIUM");
        if (f.innovSignals < 1) addSuggestion(ev, "选题意义", "创新点不明确", "在摘要、绪论末尾和结论中明确本文相对已有工作的改进点与贡献。", "MEDIUM");
        if (f.figCount + f.tabCount < 3) addSuggestion(ev, "学术规范", "图表偏少", "补充系统架构图、功能模块图、数据库 E-R 图、关键流程图与测试结果表。", "LOW");
        if (f.formatPenalty >= 6) addSuggestion(ev, "学术规范", "格式问题较多", "先按形式审查报告逐条修正字体字号、行距缩进、图表题注与参考文献格式。", "MEDIUM");
        if (ev.suggestions.isEmpty()) addSuggestion(ev, "逻辑构建", "进一步强化论证闭环", "在结论中逐条回应绪论提出的研究目标，并补充局限性说明。", "LOW");
    }

    private void buildContentIssues(ContentEvaluation ev, Features f, String text, PaperEntity paper) {
        if (!f.hasTest) addContentIssue(ev, "需求与测试对应", "HIGH", "PENDING_REVIEW", "全文/测试章节", "", "未找到系统测试或实验验证章节，无法核对需求是否有对应测试证据（论文没写不等于系统没做，请人工复核）。", "补充测试章节或提供可核对的测试证据。", "评价指标：成果与验证");
        else if (f.expSignals < 6) addContentIssue(ev, "证据不足", "MEDIUM", "PENDING_REVIEW", "测试/实验章节", findSentence(text, List.of("测试", "实验")), "检测到测试/实验章节，但用例、指标、对比等证据词偏少（" + f.expSignals + " 次），结论可能缺少数据支撑。", "补充测试用例表、对比基线、评价指标与结果分析。", "评价指标：成果与验证");
        if (f.refCount < 8) addContentIssue(ev, "引用不足", "MEDIUM", "CONFIRMED", "参考文献", "", "参考文献仅 " + f.refCount + " 条，正文引用约 " + f.citationCount + " 处，文献调研不足以支撑研究现状与方案选择。", "补充近 5 年相关文献并在正文中规范引用。", "评价指标：写作与规范");
        if (f.refCount > 0 && f.citationCount == 0) addContentIssue(ev, "引用与文献不对应", "HIGH", "PENDING_REVIEW", "正文/参考文献", "", "文后列有参考文献但正文未识别到 [n] 引用标注，可能未建立一一对应关系。", "在正文对应位置补充引用标注。", "GB/T 7714-2015");
        if ("ALGORITHM".equals(paper.getThesisType()) && f.dataSplitSignals == 0) addContentIssue(ev, "实验设计缺陷", "HIGH", "PENDING_REVIEW", "实验章节", "", "算法实验类论文未说明数据集来源、划分与防泄漏措施，结果可复现性存疑。", "补充数据集来源、划分比例、随机种子与防泄漏说明。", "题型加评：算法实验类");
        if (f.hasReq && f.hasImpl && f.designSignals < 4) addContentIssue(ev, "需求—设计—实现对应不足", "MEDIUM", "PENDING_REVIEW", "设计/实现章节", "", "识别到需求与实现章节，但模块、接口、数据库等设计要素表述较少（" + f.designSignals + " 次），需求是否被设计覆盖需人工复核。", "补充需求—模块—测试追踪矩阵，明确每条关键需求的实现与验证位置。", "题型加评：系统开发类");
        String conflict = detectTechConflict(text);
        if (!conflict.isEmpty()) addContentIssue(ev, "技术栈不一致", "LOW", "PENDING_REVIEW", "设计/实现章节", conflict, "文中同时多次出现可能冲突的技术栈表述（" + conflict + "），请核对是否为笔误或对比说明。", "统一全文技术选型表述，或说明对比对象与本文实际选型。", "评价指标：写作与规范");
        if (f.innovSignals == 0) addContentIssue(ev, "创新点不明确", "MEDIUM", "PENDING_REVIEW", "摘要/结论", "", "全文未识别到创新、改进或贡献的明确表述，难以判断论文相对已有工作的增量。", "在摘要与结论中凝练 1–2 条可核对的改进点。", "评价指标：选题与任务");
        if (ev.contentIssues.isEmpty()) addContentIssue(ev, "待复核", "LOW", "PENDING_REVIEW", "全文", "", "未发现明显内容硬伤；仍建议教师复核实验数据与系统演示的一致性。", "按教师意见进一步打磨。", "评价标准");
    }

    private String detectTechConflict(String text) {
        String[][] groups = {
                {"MySQL", "PostgreSQL", "Oracle", "SQL Server"},
                {"Vue", "React", "Angular"},
                {"Spring Boot", "Django", "Flask", "Express"},
                {"PyTorch", "TensorFlow", "PaddlePaddle"}
        };
        for (String[] group : groups) {
            List<String> found = new ArrayList<>();
            for (String g : group) {
                int c = countOccurrences(text, g);
                if (c >= 2) found.add(g + "(" + c + ")");
            }
            if (found.size() >= 2) return String.join(" / ", found);
        }
        return "";
    }

    private List<Map<String, Object>> collectEvidence(Features f, List<Map<String, Object>> dims) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> d : dims) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("dimension", d.get("name"));
            e.put("quote", d.get("reason"));
            e.put("location", "全文/章节统计");
            e.put("source", "heuristic-demo");
            list.add(e);
        }
        return list;
    }

    private String buildOverallComment(ContentEvaluation ev, Features f) {
        double s = ev.rawWeightedScore;
        String level = s >= 90 ? "优秀" : s >= 80 ? "良好" : s >= 70 ? "中等" : s >= 60 ? "及格" : "待改进";
        String strength = ev.strengths.isEmpty() ? "论文基本成型" : ev.strengths.get(0).get("point").toString();
        String weakness = ev.weaknesses.isEmpty() ? "暂未发现明显问题" : ev.weaknesses.get(0).get("point").toString();
        return "【自动初评，供教师复核，非最终成绩】加权得分 " + String.format("%.1f", s) + " 分（" + level + "）。主要优点：" + strength
                + " 主要不足：" + weakness + " 建议教师结合原文批注与答辩情况确认或更正评分。";
    }

    /* ============================== 工具 ============================== */

    private void addPoint(List<Map<String, Object>> list, String point, String evidence, String location) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("point", point);
        m.put("evidence", evidence);
        m.put("location", location);
        list.add(m);
    }

    private void addSuggestion(ContentEvaluation ev, String dim, String issue, String suggestion, String priority) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dimension", dim);
        m.put("issue", issue);
        m.put("suggestion", suggestion);
        m.put("priority", priority);
        ev.suggestions.add(m);
    }

    private void addContentIssue(ContentEvaluation ev, String type, String severity, String status, String location, String quote, String reason, String suggestion, String basis) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", "C-" + String.format("%03d", ev.contentIssues.size() + 1));
        m.put("type", type);
        m.put("severity", severity);
        m.put("status", status);
        m.put("location", location);
        m.put("quote", quote == null ? "" : quote);
        m.put("reason", reason);
        m.put("suggestion", suggestion);
        m.put("basis", basis);
        ev.contentIssues.add(m);
    }

    private static String levelOf(double score) {
        if (score >= 90) return "优秀";
        if (score >= 80) return "良好";
        if (score >= 70) return "中等";
        if (score >= 60) return "及格";
        return "待改进";
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static boolean containsAny(String text, String... keys) {
        for (String k : keys) if (text.contains(k)) return true;
        return false;
    }

    private static int countKeywords(String text, String... keys) {
        // 统计“命中多少个不同关键词”，避免同一章节反复出现某个词导致分数虚高
        int count = 0;
        for (String k : keys) if (text.contains(k)) count++;
        return count;
    }

    private static int countOccurrences(String text, String sub) {
        if (text == null || sub == null || sub.isEmpty()) return 0;
        int count = 0, idx = 0;
        while ((idx = text.indexOf(sub, idx)) != -1) { count++; idx += sub.length(); }
        return count;
    }

    private static int countMatches(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        int c = 0;
        while (m.find()) c++;
        return c;
    }

    private static String findSentence(String text, List<String> keywords) {
        if (text == null || text.isEmpty()) return null;
        String[] sentences = text.split("[\\n。！？!?]");
        for (String s : sentences) {
            String t = s.trim();
            if (t.length() < 12 || t.length() > 160) continue;
            for (String k : keywords) {
                if (t.contains(k)) {
                    return t.length() <= 70 ? t : t.substring(0, 70) + "…";
                }
            }
        }
        return null;
    }
}