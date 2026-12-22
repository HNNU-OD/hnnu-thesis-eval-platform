package com.hnnu.thesiseval.review;

import com.hnnu.thesiseval.auth.AuthContext;
import com.hnnu.thesiseval.auth.CurrentUser;
import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.paper.PaperEntity;
import com.hnnu.thesiseval.paper.PaperRepository;
import com.hnnu.thesiseval.paper.PaperService;
import com.hnnu.thesiseval.standard.StandardService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ReviewService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final ReviewRepository reviewRepo;
    private final PaperRepository paperRepo;
    private final PaperService paperService;
    private final StandardService standardService;

    public ReviewService(ReviewRepository reviewRepo, PaperRepository paperRepo, PaperService paperService, StandardService standardService) {
        this.reviewRepo = reviewRepo;
        this.paperRepo = paperRepo;
        this.paperService = paperService;
        this.standardService = standardService;
    }

    public List<Map<String, Object>> list() {
        AuthContext.requireTeacher();
        List<ReviewEntity> all = reviewRepo.findAll();
        all.sort(Comparator.comparing(ReviewEntity::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        List<Map<String, Object>> out = new ArrayList<>();
        for (ReviewEntity r : all) out.add(toDto(r));
        return out;
    }

    public Map<String, Object> getByPaper(Long paperId) {
        AuthContext.requireTeacher();
        ReviewEntity r = reviewRepo.findByPaperId(paperId).orElseThrow(() -> BizException.notFound("该论文暂无评阅记录"));
        return toDto(r);
    }

    public Map<String, Object> save(Long paperId, Map<String, Object> body, boolean finalize) {
        AuthContext.requireTeacherWrite();
        CurrentUser cu = AuthContext.get();
        PaperEntity paper = paperRepo.findById(paperId).orElseThrow(() -> BizException.notFound("论文不存在"));
        if (!"DONE".equals(paper.getStatus())) throw BizException.badRequest("论文尚未完成评测，请等待评测完成后再提交评阅意见");
        ReviewEntity r = reviewRepo.findByPaperId(paperId).orElseGet(() -> {
            ReviewEntity n = new ReviewEntity();
            n.setPaperId(paperId);
            n.setCreatedAt(LocalDateTime.now());
            return n;
        });
        if (Boolean.TRUE.equals(r.getLocked()) && !finalize) {
            throw BizException.conflict("该评阅已确认终评并锁定，如需修改请联系管理员重新打开");
        }
        if (body == null) body = Map.of();

        if (finalize || body.containsKey("conclusion")) {
            String conclusion = str(body.get("conclusion"));
            if (conclusion == null || conclusion.isBlank()) {
                if (finalize) conclusion = r.getConclusion();
                else throw BizException.badRequest("请选择总体结论（文评一致 / 建议修改 / 不同意自动初评）");
            }
            if (conclusion != null && !Set.of("agree", "revise", "disagree").contains(conclusion)) {
                throw BizException.badRequest("总体结论取值不合法，应为 agree / revise / disagree");
            }
            if (conclusion != null) r.setConclusion(conclusion);
        }
        if (body.containsKey("comment")) {
            String comment = str(body.get("comment"));
            r.setComment(comment == null ? "" : comment.trim());
        }
        if (body.containsKey("recommendExcellent")) r.setRecommendExcellent(bool(body.get("recommendExcellent")));
        if (body.containsKey("strengths")) r.setStrengths(str(body.get("strengths")));
        if (body.containsKey("weaknesses")) r.setWeaknesses(str(body.get("weaknesses")));
        if (body.containsKey("suggestions")) r.setSuggestions(str(body.get("suggestions")));
        if (body.containsKey("thesisGroup")) r.setThesisGroup(str(body.get("thesisGroup")));
        if (body.containsKey("dimensionScores") && body.get("dimensionScores") != null) {
            r.setDimensionScoresJson(JsonUtils.toJson(body.get("dimensionScores")));
        }
        if (body.containsKey("finalScore")) {
            Double fs = parseScore(body.get("finalScore"));
            if (fs != null) {
                if (fs < 0 || fs > 100) throw BizException.badRequest("终评分必须在 0–100 之间");
                r.setFinalScore(Math.round(fs * 10.0) / 10.0);
                Map<String, Object> grade = standardService.gradeFor(r.getFinalScore());
                r.setGrade(String.valueOf(grade.get("grade")));
                r.setLevelLabel(String.valueOf(grade.get("label")));
            } else {
                r.setFinalScore(null);
                r.setGrade(null);
                r.setLevelLabel(null);
            }
        }
        if (r.getComment() == null || r.getComment().isBlank()) throw BizException.badRequest("评阅意见不能为空");
        if (finalize) {
            if (r.getFinalScore() == null) throw BizException.badRequest("确认终评前请填写教师终评分（0–100）");
            if (r.getConclusion() == null || r.getConclusion().isBlank()) throw BizException.badRequest("确认终评前请选择总体结论");
            r.setLocked(true);
        }
        if (r.getThesisGroup() == null || r.getThesisGroup().isBlank()) {
            r.setThesisGroup((paper.getMajor() == null || paper.getMajor().isBlank() ? "未填写专业" : paper.getMajor())
                    + "·" + com.hnnu.thesiseval.evaluation.EvaluationPipeline.typeLabel(paper.getThesisType()));
        }
        r.setTeacher(cu.realName());
        r.setTeacherUsername(cu.username());
        r.setTeacherId(cu.id());
        r.setUpdatedAt(LocalDateTime.now());
        reviewRepo.save(r);
        return toDto(r);
    }

    public Map<String, Object> reopen(Long paperId) {
        AuthContext.requireAdmin();
        ReviewEntity r = reviewRepo.findByPaperId(paperId).orElseThrow(() -> BizException.notFound("该论文暂无评阅记录"));
        r.setLocked(false);
        r.setUpdatedAt(LocalDateTime.now());
        reviewRepo.save(r);
        return toDto(r);
    }

    public Map<String, Object> toDto(ReviewEntity r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("paperId", r.getPaperId());
        m.put("conclusion", r.getConclusion());
        m.put("comment", r.getComment());
        m.put("recommendExcellent", Boolean.TRUE.equals(r.getRecommendExcellent()));
        m.put("teacher", r.getTeacher());
        m.put("teacherUsername", r.getTeacherUsername());
        m.put("updatedAt", r.getUpdatedAt() == null ? "" : r.getUpdatedAt().format(FMT));
        m.put("finalScore", r.getFinalScore());
        m.put("grade", r.getGrade());
        m.put("levelLabel", r.getLevelLabel());
        m.put("thesisGroup", r.getThesisGroup());
        m.put("strengths", r.getStrengths());
        m.put("weaknesses", r.getWeaknesses());
        m.put("suggestions", r.getSuggestions());
        m.put("dimensionScores", JsonUtils.fromJson(r.getDimensionScoresJson(), Map.class));
        m.put("locked", Boolean.TRUE.equals(r.getLocked()));
        return m;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static boolean bool(Object o) {
        return Boolean.TRUE.equals(o) || "true".equalsIgnoreCase(String.valueOf(o));
    }

    private static Double parseScore(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.doubleValue();
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) return null;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            throw BizException.badRequest("终评分必须为数字");
        }
    }
}