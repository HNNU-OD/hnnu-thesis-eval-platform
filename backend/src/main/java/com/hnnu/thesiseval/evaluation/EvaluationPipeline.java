package com.hnnu.thesiseval.evaluation;

import com.hnnu.thesiseval.checker.FormatCheckResult;
import com.hnnu.thesiseval.checker.FormatCheckerService;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.detection.LocalAigcDetector;
import com.hnnu.thesiseval.detection.LocalSimilarityDetector;
import com.hnnu.thesiseval.paper.ContentReportEntity;
import com.hnnu.thesiseval.paper.ContentReportRepository;
import com.hnnu.thesiseval.paper.FormatReportEntity;
import com.hnnu.thesiseval.paper.FormatReportRepository;
import com.hnnu.thesiseval.paper.PaperEntity;
import com.hnnu.thesiseval.paper.PaperRepository;
import com.hnnu.thesiseval.regression.RegressionService;
import com.hnnu.thesiseval.standard.StandardService;
import com.hnnu.thesiseval.storage.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 评测流水线：形式审查（FormatChecker）→ 内容评价（LLM 或启发式）→ 回归校准 → 评级。
 */
@Service
public class EvaluationPipeline {
    private static final Logger log = LoggerFactory.getLogger(EvaluationPipeline.class);
    private final PaperRepository paperRepo;
    private final FormatReportRepository formatRepo;
    private final ContentReportRepository contentRepo;
    private final FileStorageService storage;
    private final FormatCheckerService formatChecker;
    private final ContentEvaluationService contentService;
    private final RegressionService regressionService;
    private final StandardService standardService;
    private final LocalSimilarityDetector similarityDetector;
    private final LocalAigcDetector aigcDetector;

    public EvaluationPipeline(PaperRepository paperRepo, FormatReportRepository formatRepo, ContentReportRepository contentRepo,
                              FileStorageService storage, FormatCheckerService formatChecker, ContentEvaluationService contentService,
                              RegressionService regressionService, StandardService standardService,
                              LocalSimilarityDetector similarityDetector, LocalAigcDetector aigcDetector) {
        this.paperRepo = paperRepo;
        this.formatRepo = formatRepo;
        this.contentRepo = contentRepo;
        this.storage = storage;
        this.formatChecker = formatChecker;
        this.contentService = contentService;
        this.regressionService = regressionService;
        this.standardService = standardService;
        this.similarityDetector = similarityDetector;
        this.aigcDetector = aigcDetector;
    }

    @Async
    public void runAsync(Long paperId) {
        try {
            evaluateNow(paperId);
        } catch (Exception e) {
            log.error("评测论文 {} 失败", paperId, e);
            paperRepo.findById(paperId).ifPresent(p -> {
                p.setStatus("FAILED");
                p.setErrorMessage(truncate(e.getMessage(), 900));
                p.setEvaluatedAt(LocalDateTime.now());
                paperRepo.save(p);
            });
        }
    }

    public void evaluateNow(Long paperId) {
        PaperEntity paper = paperRepo.findById(paperId).orElseThrow();
        Path file = storage.resolve(paper.getStoredName());
        long t0 = System.currentTimeMillis();

        // 1. 形式审查
        FormatCheckResult format = formatChecker.check(file, paper.getFileName());
        paper.setExtractedText(format.extractedText);

        FormatReportEntity fr = new FormatReportEntity();
        fr.setPaperId(paperId);
        fr.setVersionNo(formatRepo.findFirstByPaperIdOrderByVersionNoDesc(paperId).map(x -> x.getVersionNo() + 1).orElse(1));
        fr.setCreatedAt(LocalDateTime.now());
        fr.setCheckedItems(format.checkedItems);
        fr.setIssueCount(format.issueCount);
        fr.setErrorCount(format.errorCount);
        fr.setWarnCount(format.warnCount);
        fr.setScore(format.score);
        fr.setSummary(format.summary);
        fr.setCategoriesJson(JsonUtils.toJson(format.categories));
        fr.setIssuesJson(JsonUtils.toJson(format.issues));
        formatRepo.save(fr);

        paper.setFormatErrors(format.errorCount + format.warnCount);
        paper.setFormatChecked(format.checkedItems);

        // 1.5 本地检测：平台内文字复制比 + 本地中文 AIGC 疑似度（全部在本机完成，不调用外部服务）
        try {
            Map<String, Object> simDetail = similarityDetector.detect(format.extractedText, paperId);
            paper.setSimilarityDetailJson(JsonUtils.toJson(simDetail));
            if (simDetail.get("similarity") instanceof Number n) {
                paper.setSimilarity(Math.round(n.doubleValue() * 10.0) / 10.0);
            }
        } catch (Exception e) {
            log.warn("论文 {} 本地文字复制比检测失败：{}", paperId, e.getMessage());
        }
        try {
            Map<String, Object> aigcDetail = aigcDetector.detect(format.extractedText);
            paper.setAigcDetailJson(JsonUtils.toJson(aigcDetail));
            if (aigcDetail.get("aigc") instanceof Number n) {
                paper.setAigc(Math.round(n.doubleValue() * 10.0) / 10.0);
            } else {
                paper.setAigc(null);
            }
        } catch (Exception e) {
            log.warn("论文 {} 本地 AIGC 检测失败：{}", paperId, e.getMessage());
        }

        // 2. 论文类型判定
        if (paper.getThesisType() == null || paper.getThesisType().isBlank()) {
            paper.setThesisType(inferType(paper.getTitle(), format.extractedText));
        }
        String typeLabel = typeLabel(paper.getThesisType());

        // 3. 内容评价
        List<Map<String, Object>> dimDefs = standardService.dimensions();
        ContentEvaluation ev = contentService.evaluate(paper, format.extractedText, format, dimDefs, typeLabel);

        // 4. 回归校准
        RegressionService.Prediction pred = regressionService.predict(ev.dimensionScores());
        Map<String, Object> grade = standardService.gradeFor(pred.score());

        // 5. 保存内容报告
        ContentReportEntity cr = new ContentReportEntity();
        cr.setPaperId(paperId);
        cr.setVersionNo(contentRepo.findFirstByPaperIdOrderByVersionNoDesc(paperId).map(x -> x.getVersionNo() + 1).orElse(1));
        cr.setCreatedAt(LocalDateTime.now());
        cr.setProvider(ev.provider);
        cr.setModel(ev.model);
        cr.setPromptVersion(ev.promptVersion);
        cr.setDimensionsJson(JsonUtils.toJson(ev.dimensions));
        cr.setContentIssuesJson(JsonUtils.toJson(ev.contentIssues));
        cr.setStrengthsJson(JsonUtils.toJson(ev.strengths));
        cr.setWeaknessesJson(JsonUtils.toJson(ev.weaknesses));
        cr.setSuggestionsJson(JsonUtils.toJson(ev.suggestions));
        cr.setEvidenceJson(JsonUtils.toJson(ev.evidence));
        cr.setOverallComment(ev.overallComment);
        cr.setRawResponse(truncate(ev.rawResponse, 20000));
        cr.setRawWeightedScore(ev.rawWeightedScore);
        cr.setCalibratedScore(pred.score());
        cr.setConfidence(pred.confidence());
        cr.setCalibrationMode(pred.mode());
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("mode", pred.mode());
        meta.put("featureNames", RegressionService.FEATURES);
        meta.put("coefficients", pred.coefficients());
        meta.put("intercept", pred.intercept());
        meta.put("rawWeightedScore", pred.rawWeighted());
        meta.put("calibratedScore", pred.score());
        meta.put("confidence", pred.confidence());
        meta.put("finalScore", grade.get("score"));
        meta.put("grade", grade.get("grade"));
        meta.put("levelLabel", grade.get("label"));
        meta.put("explanation", "calibrated = clamp(intercept + Σ coefficient_i × dimension_i, 0, 100)；未训练回归模型时系数来自评价标准权重先验。");
        cr.setCalibrationMetaJson(JsonUtils.toJson(meta));
        contentRepo.save(cr);

        // 6. 更新论文汇总
        paper.setQualityScore((int) Math.round(pred.score()));
        paper.setQualityGrade(String.valueOf(grade.get("grade")));
        paper.setQualityLevel(String.valueOf(grade.get("label")));
        paper.setRawWeightedScore(pred.rawWeighted());
        paper.setCalibrationMode(pred.mode());
        paper.setStatus("DONE");
        paper.setErrorMessage(null);
        paper.setEvaluatedAt(LocalDateTime.now());
        paperRepo.save(paper);
        log.info("论文 {} 评测完成：形式问题 {} 条，内容初评 {} 分，校准 {} 分（{}），等级 {}，耗时 {} ms",
                paperId, format.issueCount, ev.rawWeightedScore, pred.score(), pred.mode(), grade.get("grade"), System.currentTimeMillis() - t0);
    }

    public static String inferType(String title, String text) {
        String t = (title == null ? "" : title) + " " + (text == null ? "" : text.substring(0, Math.min(2500, text.length())));
        String lower = t.toLowerCase(Locale.ROOT);
        String[] algo = {"算法", "模型", "检测", "识别", "预测", "分割", "分类", "数据集", "对比实验", "基线", "消融", "准确率", "召回率"};
        int hits = 0;
        for (String k : algo) if (lower.contains(k.toLowerCase(Locale.ROOT))) hits++;
        return hits >= 2 ? "ALGORITHM" : "DESIGN";
    }

    public static String typeLabel(String type) {
        if (type == null) return "系统开发类";
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "ALGORITHM" -> "算法实验类";
            case "DESIGN" -> "系统开发类";
            default -> "其他";
        };
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}