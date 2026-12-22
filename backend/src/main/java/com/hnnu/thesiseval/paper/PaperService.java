package com.hnnu.thesiseval.paper;

import com.hnnu.thesiseval.auth.AuthContext;
import com.hnnu.thesiseval.auth.CurrentUser;
import com.hnnu.thesiseval.checker.FormatCheckResult;
import com.hnnu.thesiseval.checker.FormatCheckerService;
import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.evaluation.EvaluationPipeline;
import com.hnnu.thesiseval.standard.StandardService;
import com.hnnu.thesiseval.storage.FileStorageService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class PaperService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter FMT_SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final PaperRepository paperRepo;
    private final FormatReportRepository formatRepo;
    private final ContentReportRepository contentRepo;
    private final FileStorageService storage;
    private final FormatCheckerService formatChecker;
    private final EvaluationPipeline pipeline;
    private final StandardService standardService;

    public PaperService(PaperRepository paperRepo, FormatReportRepository formatRepo, ContentReportRepository contentRepo,
                        FileStorageService storage, FormatCheckerService formatChecker, EvaluationPipeline pipeline,
                        StandardService standardService) {
        this.paperRepo = paperRepo;
        this.formatRepo = formatRepo;
        this.contentRepo = contentRepo;
        this.storage = storage;
        this.formatChecker = formatChecker;
        this.pipeline = pipeline;
        this.standardService = standardService;
    }

    /* ============================== 权限 ============================== */

    public boolean isOwner(PaperEntity paper, CurrentUser cu) {
        if (cu.isStudent()) {
            String no = cu.userNo() != null && !cu.userNo().isBlank() ? cu.userNo() : cu.username();
            if (paper.getStudentNo() != null && paper.getStudentNo().equals(no)) return true;
            return paper.getUploaderId() != null && paper.getUploaderId().equals(cu.id());
        }
        return true;
    }

    public PaperEntity requireVisible(Long id) {
        CurrentUser cu = AuthContext.get();
        PaperEntity paper = paperRepo.findById(id).orElseThrow(() -> BizException.notFound("论文不存在"));
        if (!isOwner(paper, cu)) throw BizException.forbidden("无权访问该论文");
        return paper;
    }

    /* ============================== 列表 / 详情 ============================== */

    public List<Map<String, Object>> list() {
        CurrentUser cu = AuthContext.get();
        List<PaperEntity> papers;
        if (cu.isStudent()) {
            String no = cu.userNo() != null && !cu.userNo().isBlank() ? cu.userNo() : cu.username();
            Map<Long, PaperEntity> merged = new LinkedHashMap<>();
            for (PaperEntity p : paperRepo.findByStudentNoOrderByUploadTimeDesc(no)) merged.put(p.getId(), p);
            for (PaperEntity p : paperRepo.findByUploaderIdOrderByUploadTimeDesc(cu.id())) merged.putIfAbsent(p.getId(), p);
            papers = new ArrayList<>(merged.values());
            papers.sort(Comparator.comparing(PaperEntity::getUploadTime, Comparator.nullsLast(Comparator.reverseOrder())));
        } else {
            papers = paperRepo.findAllByOrderByUploadTimeDesc();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (PaperEntity p : papers) out.add(toDto(p, cu));
        return out;
    }

    public Map<String, Object> detail(Long id) {
        return toDto(requireVisible(id), AuthContext.get());
    }

    public Map<String, Object> toDto(PaperEntity p, CurrentUser cu) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("title", p.getTitle());
        m.put("author", p.getAuthor());
        m.put("studentNo", p.getStudentNo());
        m.put("college", p.getCollege());
        m.put("major", p.getMajor());
        m.put("advisor", p.getAdvisor());
        m.put("fileName", p.getFileName());
        m.put("fileSize", p.getFileSize());
        m.put("uploadTime", p.getUploadTime() == null ? "" : p.getUploadTime().format(FMT));
        m.put("status", p.getStatus());
        m.put("template", p.getTemplate());
        m.put("thesisType", p.getThesisType());
        m.put("thesisTypeLabel", EvaluationPipeline.typeLabel(p.getThesisType()));
        m.put("formatErrors", p.getFormatErrors());
        m.put("formatChecked", p.getFormatChecked());
        m.put("errorMessage", p.getErrorMessage());
        m.put("evaluatedAt", p.getEvaluatedAt() == null ? null : p.getEvaluatedAt().format(FMT_SEC));
        if (cu.isStudent()) {
            // 学生端只返回形式审查相关字段，内容分数与评语由教师端复核后另行公布
            m.put("similarity", null);
            m.put("aigc", null);
            m.put("qualityScore", null);
            m.put("qualityGrade", "");
            m.put("qualityLevel", null);
            m.put("dimensions", null);
            m.put("rawWeightedScore", null);
            m.put("calibrationMode", null);
        } else {
            m.put("similarity", p.getSimilarity());
            m.put("aigc", p.getAigc());
            m.put("qualityScore", p.getQualityScore());
            m.put("qualityGrade", p.getQualityGrade() == null ? "" : p.getQualityGrade());
            m.put("qualityLevel", p.getQualityLevel());
            m.put("dimensions", null);
            m.put("rawWeightedScore", p.getRawWeightedScore());
            m.put("calibrationMode", p.getCalibrationMode());
        }
        return m;
    }

    /* ============================== 上传 ============================== */

    public Map<String, Object> create(MultipartFile file, String title, String author, String studentNo, String college,
                                      String major, String advisor, String template, String thesisType, String modules) {
        CurrentUser cu = AuthContext.get();
        if (title == null || title.isBlank()) throw BizException.badRequest("论文题目不能为空");
        if (file == null || file.isEmpty()) throw BizException.badRequest("请上传论文文件（.doc / .docx / .pdf）");
        String originalName = file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename();
        originalName = originalName.replace('\\', '/');
        int slash = originalName.lastIndexOf('/');
        if (slash >= 0) originalName = originalName.substring(slash + 1);
        String stored = storage.validateAndStore(file, originalName);
        Path storedPath = storage.resolve(stored);

        PaperEntity p = new PaperEntity();
        p.setTitle(title.trim());
        if (cu.isStudent()) {
            p.setAuthor(author == null || author.isBlank() ? cu.realName() : author.trim());
            p.setStudentNo(cu.userNo() != null && !cu.userNo().isBlank() ? cu.userNo() : cu.username());
            p.setCollege(college == null || college.isBlank() ? cu.college() : college.trim());
            p.setMajor(major == null || major.isBlank() ? cu.extra() : major.trim());
        } else {
            p.setAuthor(author == null ? "" : author.trim());
            p.setStudentNo(studentNo == null ? "" : studentNo.trim());
            p.setCollege(college == null ? "" : college.trim());
            p.setMajor(major == null ? "" : major.trim());
        }
        p.setAdvisor(advisor == null ? "" : advisor.trim());
        p.setFileName(originalName);
        p.setStoredName(stored);
        p.setFileHash(storage.sha256(storedPath));
        p.setFileSize(file.getSize());
        p.setTemplate(template == null || template.isBlank() ? "湖南师范大学 2026 届本科毕业论文（设计）通用模板" : template.trim());
        String type = normalizeType(thesisType);
        p.setThesisType(type);
        p.setUploaderId(cu.id());
        p.setUploadTime(LocalDateTime.now());
        p.setStatus("PENDING");
        p.setModules(modules == null || modules.isBlank() ? "format,quality" : modules);
        paperRepo.save(p);
        return toDto(p, cu);
    }

    private String normalizeType(String type) {
        if (type == null || type.isBlank()) return null;
        String t = type.trim().toUpperCase(Locale.ROOT);
        if (t.equals("DESIGN") || t.equals("ALGORITHM") || t.equals("OTHER")) return t;
        if (type.contains("算法") || type.contains("实验")) return "ALGORITHM";
        if (type.contains("系统") || type.contains("开发")) return "DESIGN";
        return null;
    }

    /* ============================== 评测 ============================== */

    public Map<String, Object> startEvaluate(Long id) {
        PaperEntity p = requireVisible(id);
        if ("EVALUATING".equals(p.getStatus())) return toDto(p, AuthContext.get());
        p.setStatus("EVALUATING");
        p.setErrorMessage(null);
        paperRepo.save(p);
        pipeline.runAsync(id);
        return toDto(p, AuthContext.get());
    }

    public Map<String, Object> formatReport(Long id) {
        requireVisible(id);
        FormatReportEntity fr = formatRepo.findFirstByPaperIdOrderByVersionNoDesc(id)
                .orElseThrow(() -> BizException.notFound("该论文尚未生成形式审查报告，请先执行检测"));
        return toFormatReportView(fr, id);
    }

    public Map<String, Object> runFormatCheck(Long id) {
        PaperEntity p = requireVisible(id);
        Path file = storage.resolve(p.getStoredName());
        FormatCheckResult result = formatChecker.check(file, p.getFileName());
        FormatReportEntity fr = new FormatReportEntity();
        fr.setPaperId(id);
        fr.setVersionNo(formatRepo.findFirstByPaperIdOrderByVersionNoDesc(id).map(x -> x.getVersionNo() + 1).orElse(1));
        fr.setCreatedAt(LocalDateTime.now());
        fr.setCheckedItems(result.checkedItems);
        fr.setIssueCount(result.issueCount);
        fr.setErrorCount(result.errorCount);
        fr.setWarnCount(result.warnCount);
        fr.setScore(result.score);
        fr.setSummary(result.summary);
        fr.setCategoriesJson(JsonUtils.toJson(result.categories));
        fr.setIssuesJson(JsonUtils.toJson(result.issues));
        formatRepo.save(fr);
        p.setExtractedText(result.extractedText);
        p.setFormatErrors(result.errorCount + result.warnCount);
        p.setFormatChecked(result.checkedItems);
        paperRepo.save(p);
        return toFormatReportView(fr, id);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toFormatReportView(FormatReportEntity fr, Long paperId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("paperId", paperId);
        m.put("versionNo", fr.getVersionNo());
        m.put("checkedAt", fr.getCreatedAt() == null ? null : fr.getCreatedAt().format(FMT_SEC));
        m.put("scope", "FORMAT_ONLY");
        m.put("notice", "形式审查仅检查格式、结构、语言表达与引用著录，不评价论文学术质量；结果以教师复核意见为准。");
        m.put("checkedItems", fr.getCheckedItems());
        m.put("issueCount", fr.getIssueCount());
        m.put("errorCount", fr.getErrorCount());
        m.put("warnCount", fr.getWarnCount());
        m.put("score", fr.getScore());
        m.put("summary", fr.getSummary());
        m.put("categories", JsonUtils.fromJson(fr.getCategoriesJson(), List.class));
        m.put("issues", JsonUtils.fromJson(fr.getIssuesJson(), List.class));
        return m;
    }

    public Map<String, Object> quality(Long id) {
        AuthContext.requireTeacher();
        PaperEntity p = paperRepo.findById(id).orElseThrow(() -> BizException.notFound("论文不存在"));
        if (!"DONE".equals(p.getStatus())) throw BizException.badRequest("该论文尚未完成评测，暂无质量报告");
        ContentReportEntity cr = contentRepo.findFirstByPaperIdOrderByVersionNoDesc(id)
                .orElseThrow(() -> BizException.notFound("该论文暂无内容评价报告"));
        return buildQualityView(p, cr);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> buildQualityView(PaperEntity p, ContentReportEntity cr) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("paperId", p.getId());
        m.put("versionNo", cr.getVersionNo());
        m.put("checkedAt", cr.getCreatedAt() == null ? null : cr.getCreatedAt().format(FMT_SEC));
        m.put("provider", cr.getProvider());
        m.put("model", cr.getModel());
        m.put("promptVersion", cr.getPromptVersion());
        m.put("dimensions", JsonUtils.fromJson(cr.getDimensionsJson(), List.class));
        m.put("overallComment", cr.getOverallComment());
        m.put("strengths", JsonUtils.fromJson(cr.getStrengthsJson(), List.class));
        m.put("weaknesses", JsonUtils.fromJson(cr.getWeaknessesJson(), List.class));
        m.put("suggestions", JsonUtils.fromJson(cr.getSuggestionsJson(), List.class));
        m.put("contentIssues", JsonUtils.fromJson(cr.getContentIssuesJson(), List.class));
        m.put("evidence", JsonUtils.fromJson(cr.getEvidenceJson(), List.class));
        m.put("rawWeightedScore", cr.getRawWeightedScore());
        m.put("calibratedScore", cr.getCalibratedScore());
        m.put("score", cr.getCalibratedScore());
        m.put("confidence", cr.getConfidence());
        m.put("calibrationMode", cr.getCalibrationMode());
        m.put("calibrationMeta", JsonUtils.fromJson(cr.getCalibrationMetaJson(), Map.class));
        m.put("qualityScore", p.getQualityScore());
        m.put("qualityGrade", p.getQualityGrade());
        m.put("qualityLevel", p.getQualityLevel());
        m.put("thesisType", p.getThesisType());
        m.put("thesisTypeLabel", EvaluationPipeline.typeLabel(p.getThesisType()));
        m.put("similarity", p.getSimilarity());
        m.put("aigc", p.getAigc());
        Map<String, Object> detection = new LinkedHashMap<>();
        detection.put("similarity", JsonUtils.fromJson(p.getSimilarityDetailJson(), Map.class));
        detection.put("aigc", JsonUtils.fromJson(p.getAigcDetailJson(), Map.class));
        m.put("detectionDetail", detection);

        Map<String, Object> basis = new LinkedHashMap<>();
        basis.put("rubric", "湖南师范大学本科毕业论文抽检五要素：选题意义 15% / 写作安排 15% / 逻辑构建 20% / 专业能力 30% / 学术规范 20%（可由管理员在评价标准中调整）");
        basis.put("bandAnchors", List.of(
                Map.of("level", "优", "rule", "90–100：关键要求均有充分、可核对的验证或贡献"),
                Map.of("level", "良", "rule", "80–89：关键要求均有清楚证据"),
                Map.of("level", "中", "rule", "70–79：达到基本要求"),
                Map.of("level", "低于基本要求", "rule", "60–69 及以下：部分基本要求未达到")));
        basis.put("evidencePolicy", "每条指标需给出原文证据或“未找到”说明；论文未写不等于未完成，证据不足标记为待复核（PENDING_REVIEW），不直接认定未完成或造假。");
        basis.put("gradeBands", standardService.get().get("gradeBands"));
        basis.put("scoreFormula", "五维得分 → 线性回归/权重先验校准 → 百分制终评分 → 按绝对分数区间定级；组内排名仅作参考，不替代达标判断。");
        basis.put("aiDisclaimer", "自动评价及本地查重/AIGC 检测仅作为教师评阅辅助，最终评阅结论、评分与评优由教师确认；本地检测结果不替代知网等权威查重，也不作为学术不端认定依据。");
        m.put("scoringBasis", basis);
        return m;
    }

    public Map<String, Object> contentReport(Long id) {
        AuthContext.requireTeacher();
        PaperEntity p = paperRepo.findById(id).orElseThrow(() -> BizException.notFound("论文不存在"));
        if (!"DONE".equals(p.getStatus())) throw BizException.badRequest("该论文尚未完成评测，暂无内容评价报告");
        ContentReportEntity cr = contentRepo.findFirstByPaperIdOrderByVersionNoDesc(id)
                .orElseThrow(() -> BizException.notFound("该论文暂无内容评价报告"));
        Map<String, Object> view = buildQualityView(p, cr);
        view.put("rawResponse", cr.getRawResponse());
        return view;
    }

    public List<Map<String, Object>> reportHistory(Long id) {
        requireVisible(id);
        List<Map<String, Object>> list = new ArrayList<>();
        for (FormatReportEntity fr : formatRepo.findByPaperIdOrderByVersionNoDesc(id)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("versionNo", fr.getVersionNo());
            m.put("checkedAt", fr.getCreatedAt() == null ? null : fr.getCreatedAt().format(FMT_SEC));
            m.put("issueCount", fr.getIssueCount());
            m.put("errorCount", fr.getErrorCount());
            m.put("warnCount", fr.getWarnCount());
            m.put("score", fr.getScore());
            list.add(m);
        }
        return list;
    }

    public Path filePath(Long id) {
        PaperEntity p = requireVisible(id);
        return storage.resolve(p.getStoredName());
    }

    public PaperEntity entity(Long id) {
        return paperRepo.findById(id).orElseThrow(() -> BizException.notFound("论文不存在"));
    }
}