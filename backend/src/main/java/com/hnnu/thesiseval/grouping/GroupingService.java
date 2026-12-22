package com.hnnu.thesiseval.grouping;

import com.hnnu.thesiseval.auth.AuthContext;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.evaluation.EvaluationPipeline;
import com.hnnu.thesiseval.paper.ContentReportEntity;
import com.hnnu.thesiseval.paper.ContentReportRepository;
import com.hnnu.thesiseval.paper.PaperEntity;
import com.hnnu.thesiseval.paper.PaperRepository;
import com.hnnu.thesiseval.regression.RegressionService;
import com.hnnu.thesiseval.review.ReviewEntity;
import com.hnnu.thesiseval.review.ReviewRepository;
import com.hnnu.thesiseval.standard.StandardService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 分组分等级：按“专业 + 题型 + 模板”分组（同专业、同题型、同标准），
 * 组内按有效成绩排序；等级由绝对分数线决定，组内名次仅作参考，不替代达标判断。
 */
@Service
public class GroupingService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final PaperRepository paperRepo;
    private final ContentReportRepository contentRepo;
    private final ReviewRepository reviewRepo;
    private final StandardService standardService;

    public GroupingService(PaperRepository paperRepo, ContentReportRepository contentRepo, ReviewRepository reviewRepo, StandardService standardService) {
        this.paperRepo = paperRepo;
        this.contentRepo = contentRepo;
        this.reviewRepo = reviewRepo;
        this.standardService = standardService;
    }

    public Map<String, Object> grouping(String majorFilter, String typeFilter, String templateFilter) {
        AuthContext.requireTeacher();
        List<PaperEntity> papers = paperRepo.findByStatusOrderByUploadTimeDesc("DONE");
        Map<String, List<Row>> groups = new LinkedHashMap<>();
        double excellentLine = standardService.threshold("excellent", 90);
        for (PaperEntity p : papers) {
            if (majorFilter != null && !majorFilter.isBlank() && !majorFilter.equals(p.getMajor())) continue;
            if (typeFilter != null && !typeFilter.isBlank() && !typeFilter.equalsIgnoreCase(p.getThesisType())) continue;
            if (templateFilter != null && !templateFilter.isBlank() && !String.valueOf(p.getTemplate()).contains(templateFilter)) continue;
            ReviewEntity review = reviewRepo.findByPaperId(p.getId()).orElse(null);
            ContentReportEntity report = contentRepo.findFirstByPaperIdOrderByVersionNoDesc(p.getId()).orElse(null);
            boolean teacherFinal = review != null && review.getFinalScore() != null;
            double effective = teacherFinal ? review.getFinalScore() : (p.getQualityScore() == null ? 0 : p.getQualityScore());
            String major = p.getMajor() == null || p.getMajor().isBlank() ? "未填写专业" : p.getMajor();
            String type = p.getThesisType() == null ? "DESIGN" : p.getThesisType();
            String key = major + "·" + EvaluationPipeline.typeLabel(type);
            Row row = new Row();
            row.p = p;
            row.review = review;
            row.report = report;
            row.effective = effective;
            row.teacherFinal = teacherFinal;
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
        }
        List<Map<String, Object>> groupList = new ArrayList<>();
        for (Map.Entry<String, List<Row>> e : groups.entrySet()) {
            List<Row> rows = e.getValue();
            rows.sort(Comparator.comparingDouble((Row r) -> r.effective).reversed().thenComparing(r -> r.p.getId()));
            int n = rows.size();
            double sum = 0;
            Map<String, Integer> dist = new LinkedHashMap<>();
            List<Map<String, Object>> paperList = new ArrayList<>();
            int rank = 0;
            for (Row r : rows) {
                rank++;
                sum += r.effective;
                Map<String, Object> gradeInfo = standardService.gradeFor(r.effective);
                String grade = String.valueOf(gradeInfo.get("grade"));
                dist.merge(grade, 1, Integer::sum);
                Map<String, Object> m = new LinkedHashMap<>();
                PaperEntity p = r.p;
                m.put("paperId", p.getId());
                m.put("title", p.getTitle());
                m.put("author", p.getAuthor());
                m.put("studentNo", p.getStudentNo());
                m.put("major", p.getMajor());
                m.put("thesisType", p.getThesisType());
                m.put("thesisTypeLabel", EvaluationPipeline.typeLabel(p.getThesisType()));
                m.put("template", p.getTemplate());
                m.put("effectiveScore", round1(r.effective));
                m.put("scoreSource", r.teacherFinal ? "TEACHER_FINAL" : "AI_CALIBRATED");
                m.put("teacherConfirmed", r.teacherFinal);
                m.put("aiCalibratedScore", p.getQualityScore());
                m.put("rawWeightedScore", p.getRawWeightedScore());
                m.put("grade", grade);
                m.put("levelLabel", gradeInfo.get("label"));
                m.put("rank", rank);
                m.put("groupSize", n);
                m.put("percentile", n <= 1 ? 100.0 : Math.round((1.0 - (rank - 1.0) / n) * 1000.0) / 10.0);
                m.put("excellentCandidate", r.effective >= excellentLine);
                m.put("recommendExcellent", r.review != null && Boolean.TRUE.equals(r.review.getRecommendExcellent()));
                m.put("teacher", r.review == null ? null : r.review.getTeacher());
                m.put("locked", r.review != null && Boolean.TRUE.equals(r.review.getLocked()));
                m.put("reviewConclusion", r.review == null ? null : r.review.getConclusion());
                m.put("reviewFinalScore", r.review == null ? null : r.review.getFinalScore());
                if (r.review != null && r.review.getThesisGroup() != null && !r.review.getThesisGroup().isBlank()) {
                    m.put("assignedGroup", r.review.getThesisGroup());
                }
                Map<String, Object> basis = new LinkedHashMap<>();
                basis.put("dimensionScores", dimScores(r.report));
                basis.put("scoreFormula", "有效成绩 = " + (r.teacherFinal ? "教师终评分" : "AI 五维得分经回归校准后的分数") + "；等级按绝对分数线判定（不按组内名次分配）。");
                basis.put("gradeRule", gradeInfo);
                if (r.report != null) {
                    basis.put("calibrationMode", r.report.getCalibrationMode());
                    basis.put("strengths", topPoints(r.report.getStrengthsJson(), 2));
                    basis.put("weaknesses", topPoints(r.report.getWeaknessesJson(), 2));
                    basis.put("overallComment", r.report.getOverallComment());
                    basis.put("examined", "见 /api/papers/" + p.getId() + "/content-report 的证据列表");
                }
                m.put("scoreBasis", basis);
                paperList.add(m);
            }
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("groupId", e.getKey());
            g.put("major", rows.get(0).p.getMajor());
            g.put("thesisType", rows.get(0).p.getThesisType());
            g.put("thesisTypeLabel", EvaluationPipeline.typeLabel(rows.get(0).p.getThesisType()));
            g.put("template", rows.get(0).p.getTemplate());
            g.put("count", n);
            g.put("avgScore", round1(sum / n));
            g.put("gradeDistribution", dist);
            g.put("papers", paperList);
            groupList.add(g);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("generatedAt", LocalDateTime.now().format(FMT));
        out.put("principle", "同一分组内为同专业、同题型、同评价标准的论文；等级由绝对分数区间决定，组内排名与百分位仅供教师参考，不能替代达标判断。");
        out.put("excellentThreshold", excellentLine);
        out.put("gradeBands", standardService.get().get("gradeBands"));
        out.put("groups", groupList);
        return out;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> dimScores(ContentReportEntity report) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (report == null) return out;
        List<Map<String, Object>> dims = JsonUtils.fromJson(report.getDimensionsJson(), List.class);
        if (dims != null) {
            for (Map<String, Object> d : dims) {
                out.put(String.valueOf(d.get("name")), d.get("score"));
            }
        }
        return out;
    }

    private List<Object> topPoints(String json, int max) {
        List<Map<String, Object>> list = JsonUtils.fromJson(json, List.class);
        List<Object> out = new ArrayList<>();
        if (list == null) return out;
        for (Map<String, Object> m : list) {
            if (out.size() >= max) break;
            out.add(m.get("point"));
        }
        return out;
    }

    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }

    private static class Row {
        PaperEntity p;
        ReviewEntity review;
        ContentReportEntity report;
        double effective;
        boolean teacherFinal;
    }
}