package com.hnnu.thesiseval.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.hnnu.thesiseval.checker.FormatCheckResult;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.config.AppProperties;
import com.hnnu.thesiseval.paper.PaperEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class ContentEvaluationService {
    private static final Logger log = LoggerFactory.getLogger(ContentEvaluationService.class);
    private final LlmClient llmClient;
    private final HeuristicContentEvaluator heuristic;
    private final RubricPromptBuilder promptBuilder;
    private final AppProperties props;

    public ContentEvaluationService(LlmClient llmClient, HeuristicContentEvaluator heuristic,
                                    RubricPromptBuilder promptBuilder, AppProperties props) {
        this.llmClient = llmClient;
        this.heuristic = heuristic;
        this.promptBuilder = promptBuilder;
        this.props = props;
    }

    public ContentEvaluation evaluate(PaperEntity paper, String text, FormatCheckResult format,
                                      List<Map<String, Object>> dimDefs, String thesisTypeLabel) {
        if (llmClient.isAvailable()) {
            try {
                String clipped = clipText(text, props.getLlm().getMaxChars());
                String userPrompt = promptBuilder.buildUserPrompt(paper, clipped, format, dimDefs, thesisTypeLabel);
                String raw = llmClient.chat(promptBuilder.buildSystemPrompt(), userPrompt);
                ContentEvaluation ev = parseLlm(raw, dimDefs);
                ev.provider = "llm";
                ev.model = llmClient.modelName();
                ev.promptVersion = RubricPromptBuilder.PROMPT_VERSION;
                ev.rawResponse = raw;
                return ev;
            } catch (Exception e) {
                log.warn("LLM 评价失败，回退本地启发式评价：{}", e.getMessage());
                ContentEvaluation ev = heuristic.evaluate(paper, text, format, dimDefs);
                ev.provider = "llm-fallback";
                ev.overallComment = "【LLM 调用失败，已回退本地启发式初评：" + truncate(e.getMessage(), 120) + "】" + ev.overallComment;
                return ev;
            }
        }
        ContentEvaluation ev = heuristic.evaluate(paper, text, format, dimDefs);
        ev.provider = "heuristic-demo";
        return ev;
    }

    private String clipText(String text, int maxChars) {
        if (text == null) return "";
        if (text.length() <= maxChars) return text;
        int head = (int) (maxChars * 0.72);
        int tail = maxChars - head;
        return text.substring(0, head) + "\n……（中间部分因长度省略）……\n" + text.substring(text.length() - tail);
    }

    public ContentEvaluation parseLlm(String raw, List<Map<String, Object>> dimDefs) {
        JsonNode root = JsonUtils.parseTree(LlmClient.extractJson(raw));
        if (root == null || !root.isObject()) throw new IllegalStateException("LLM 返回内容不是合法 JSON");
        ContentEvaluation ev = new ContentEvaluation();
        ev.rawResponse = raw;
        ev.confidence = 0.8;

        Map<String, JsonNode> byKey = new HashMap<>();
        JsonNode dimsNode = root.path("dimensions");
        if (dimsNode.isArray()) {
            for (JsonNode d : dimsNode) {
                if (d.hasNonNull("key")) byKey.put(d.get("key").asText(), d);
            }
        }
        double weighted = 0, weightSum = 0;
        for (Map<String, Object> def : dimDefs) {
            String key = String.valueOf(def.get("key"));
            String name = String.valueOf(def.get("name"));
            double w = def.get("weight") instanceof Number n ? n.doubleValue() : 20;
            JsonNode node = byKey.get(key);
            double score = node != null && node.has("score") ? node.get("score").asDouble(70) : 70;
            score = Math.max(0, Math.min(100, score));
            Map<String, Object> dim = new LinkedHashMap<>();
            dim.put("key", key);
            dim.put("name", name);
            dim.put("weight", w);
            dim.put("score", (int) Math.round(score));
            dim.put("level", levelOf(score));
            dim.put("reason", node != null && node.hasNonNull("reason") ? node.get("reason").asText() : "模型未给出理由，请教师复核。");
            List<Map<String, Object>> inds = new ArrayList<>();
            Map<String, JsonNode> indByName = new HashMap<>();
            if (node != null && node.path("indicators").isArray()) {
                for (JsonNode ind : node.path("indicators")) {
                    if (ind.hasNonNull("name")) indByName.put(ind.get("name").asText(), ind);
                }
            }
            Object rawInds = def.get("indicators");
            int idx = 0;
            if (rawInds instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Map<?, ?> defInd) {
                        String iname = String.valueOf(defInd.get("name"));
                        double iw = defInd.get("weight") instanceof Number n ? n.doubleValue() : 10;
                        JsonNode in = indByName.get(iname);
                        Map<String, Object> ind = new LinkedHashMap<>();
                        ind.put("name", iname);
                        ind.put("weight", iw);
                        double iscore = in != null && in.has("score") ? Math.max(0, Math.min(100, in.get("score").asDouble(score))) : score;
                        ind.put("score", (int) Math.round(iscore));
                        ind.put("evidence", in != null && in.hasNonNull("evidence") ? in.get("evidence").asText() : "未在返回结果中找到该指标证据，请教师复核原文。");
                        String status = in != null && in.hasNonNull("status") ? in.get("status").asText().toUpperCase(Locale.ROOT) : "PARTIAL";
                        if (!Set.of("FOUND", "PARTIAL", "NOT_FOUND").contains(status)) status = "PARTIAL";
                        ind.put("status", status);
                        inds.add(ind);
                        idx++;
                    }
                }
            }
            dim.put("indicators", inds);
            ev.dimensions.add(dim);
            weighted += score * w;
            weightSum += w;
        }
        ev.rawWeightedScore = weightSum <= 0 ? 70 : Math.round(weighted / weightSum * 10.0) / 10.0;

        ev.strengths = pickList(root.path("strengths"), List.of("point", "evidence", "location"), 5);
        ev.weaknesses = pickList(root.path("weaknesses"), List.of("point", "evidence", "location"), 5);
        ev.suggestions = pickList(root.path("suggestions"), List.of("dimension", "issue", "suggestion", "priority"), 6);
        ev.contentIssues = pickList(root.path("contentIssues"),
                List.of("type", "severity", "status", "location", "quote", "reason", "suggestion", "basis"), 8);
        int c = 1;
        for (Map<String, Object> issue : ev.contentIssues) {
            issue.putIfAbsent("id", "C-" + String.format("%03d", c++));
            Object st = issue.get("status");
            if (st == null || !Set.of("CONFIRMED", "PENDING_REVIEW").contains(String.valueOf(st).toUpperCase(Locale.ROOT))) {
                issue.put("status", "PENDING_REVIEW");
            }
        }
        if (ev.strengths.isEmpty()) ev.strengths.add(point("模型未返回明确优势，请教师结合原文确认。", "", "全文"));
        if (ev.weaknesses.isEmpty()) ev.weaknesses.add(point("模型未返回明确不足，请教师结合原文确认。", "", "全文"));
        String oc = root.path("overallComment").asText("");
        if (oc.isBlank()) oc = "五维加权得分 " + ev.rawWeightedScore + " 分，请教师结合证据复核。";
        ev.overallComment = oc;
        for (Map<String, Object> d : ev.dimensions) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("dimension", d.get("name"));
            e.put("quote", d.get("reason"));
            e.put("location", "模型评阅依据");
            e.put("source", "llm");
            ev.evidence.add(e);
        }
        return ev;
    }

    private List<Map<String, Object>> pickList(JsonNode node, List<String> fields, int max) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (node == null || !node.isArray()) return list;
        for (JsonNode item : node) {
            if (list.size() >= max) break;
            if (!item.isObject()) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            for (String f : fields) {
                if (item.hasNonNull(f)) m.put(f, item.get(f).asText());
            }
            if (!m.isEmpty()) list.add(m);
        }
        return list;
    }

    private Map<String, Object> point(String p, String e, String loc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("point", p); m.put("evidence", e); m.put("location", loc);
        return m;
    }

    private static String levelOf(double score) {
        if (score >= 90) return "优秀";
        if (score >= 80) return "良好";
        if (score >= 70) return "中等";
        if (score >= 60) return "及格";
        return "待改进";
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}