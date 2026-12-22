package com.hnnu.thesiseval.regression;

import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.config.AppProperties;
import com.hnnu.thesiseval.paper.ContentReportEntity;
import com.hnnu.thesiseval.paper.ContentReportRepository;
import com.hnnu.thesiseval.paper.PaperEntity;
import com.hnnu.thesiseval.paper.PaperRepository;
import com.hnnu.thesiseval.review.ReviewEntity;
import com.hnnu.thesiseval.review.ReviewRepository;
import com.hnnu.thesiseval.standard.StandardService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 回归校准：把 LLM/启发式输出的五维得分回归映射为最终成绩。
 * 参考 Stanford paperreview.ai 的做法（多维打分 → 线性回归 → 总分）；
 * 未积累足够教师终评分时使用权重先验（加权平均），样本达到阈值后用岭回归重新拟合。
 */
@Service
public class RegressionService {
    public static final List<String> FEATURES = List.of("topic", "writing", "logic", "ability", "norm");
    /** 岭回归特征中心：五维得分先减去 75 分再进入线性部分，使截距表示“各维均为 75 分”时的基准成绩 */
    private static final double FEATURE_CENTER = 75.0;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final CalibrationModelRepository modelRepo;
    private final ReviewRepository reviewRepo;
    private final PaperRepository paperRepo;
    private final ContentReportRepository contentRepo;
    private final StandardService standardService;
    private final AppProperties props;

    public RegressionService(CalibrationModelRepository modelRepo, ReviewRepository reviewRepo, PaperRepository paperRepo,
                             ContentReportRepository contentRepo, StandardService standardService, AppProperties props) {
        this.modelRepo = modelRepo;
        this.reviewRepo = reviewRepo;
        this.paperRepo = paperRepo;
        this.contentRepo = contentRepo;
        this.standardService = standardService;
        this.props = props;
    }

    public Map<String, Object> activeModelView() {
        CalibrationModelEntity e = modelRepo.findFirstByActiveTrueOrderByIdDesc().orElse(null);
        if (e != null) return toModelView(e);
        Map<String, Object> prior = new LinkedHashMap<>();
        Map<String, Double> w = standardService.weightMap();
        double sum = w.values().stream().mapToDouble(Double::doubleValue).sum();
        List<Double> coeffs = new ArrayList<>();
        for (String f : FEATURES) coeffs.add(round4((w.getOrDefault(f, 0.0)) / (sum <= 0 ? 100.0 : sum)));
        prior.put("mode", "PRIOR_WEIGHTED");
        prior.put("sampleCount", 0);
        prior.put("featureNames", FEATURES);
        prior.put("coefficients", coeffs);
        prior.put("intercept", 0.0);
        prior.put("r2", null);
        prior.put("mae", null);
        prior.put("active", true);
        prior.put("trainedAt", null);
        prior.put("note", "尚未使用教师终评分训练回归模型，当前按评价标准权重先验线性加权（权重合计归一化为 1）。");
        return prior;
    }

    private Map<String, Object> toModelView(CalibrationModelEntity e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("mode", e.getMode());
        m.put("sampleCount", e.getSampleCount());
        m.put("featureNames", JsonUtils.fromJson(e.getFeatureNamesJson(), List.class));
        m.put("coefficients", JsonUtils.fromJson(e.getCoefficientsJson(), List.class));
        m.put("intercept", e.getIntercept());
        m.put("r2", e.getR2());
        m.put("mae", e.getMae());
        m.put("active", e.getActive());
        m.put("trainedAt", e.getTrainedAt() == null ? null : e.getTrainedAt().format(FMT));
        m.put("note", e.getNote());
        return m;
    }

    public List<Map<String, Object>> history() {
        return modelRepo.findAllByOrderByIdDesc().stream().map(this::toModelView).toList();
    }

    public record Prediction(double score, double rawWeighted, String mode, List<Double> coefficients,
                             double intercept, double confidence) {}

    public Prediction predict(Map<String, Double> dimScores) {
        List<Double> x = new ArrayList<>();
        for (String f : FEATURES) x.add(dimScores.getOrDefault(f, 60.0));
        CalibrationModelEntity e = modelRepo.findFirstByActiveTrueOrderByIdDesc().orElse(null);
        List<Double> coeffs = new ArrayList<>();
        double intercept;
        String mode;
        if (e != null) {
            List<Double> saved = JsonUtils.fromJson(e.getCoefficientsJson(), List.class);
            if (saved != null && saved.size() == FEATURES.size()) {
                for (Object o : saved) coeffs.add(((Number) o).doubleValue());
                intercept = e.getIntercept() == null ? 0 : e.getIntercept();
                mode = e.getMode();
            } else {
                coeffs = priorCoeffs();
                intercept = 0;
                mode = "PRIOR_WEIGHTED";
            }
        } else {
            coeffs = priorCoeffs();
            intercept = 0;
            mode = "PRIOR_WEIGHTED";
        }
        boolean centered = "RIDGE_REGRESSION".equals(mode);
        double linear = intercept;
        for (int i = 0; i < FEATURES.size(); i++) {
            double feature = centered ? x.get(i) - FEATURE_CENTER : x.get(i);
            linear += coeffs.get(i) * feature;
        }
        double calibrated = clamp(linear, 0, 100);
        double raw = 0;
        Map<String, Double> w = standardService.weightMap();
        double totalW = w.values().stream().mapToDouble(Double::doubleValue).sum();
        for (String f : FEATURES) raw += dimScores.getOrDefault(f, 60.0) * w.getOrDefault(f, 0.0);
        raw = totalW <= 0 ? calibrated : raw / totalW;
        double spread = x.stream().mapToDouble(v -> Math.abs(v - x.stream().mapToDouble(Double::doubleValue).average().orElse(60))).average().orElse(0);
        double confidence = clamp(0.92 - spread / 120.0 - ("PRIOR_WEIGHTED".equals(mode) ? 0.05 : 0.0), 0.5, 0.95);
        return new Prediction(round1(calibrated), round1(raw), mode, coeffs, intercept, round2(confidence));
    }

    private List<Double> priorCoeffs() {
        Map<String, Double> w = standardService.weightMap();
        double sum = w.values().stream().mapToDouble(Double::doubleValue).sum();
        List<Double> coeffs = new ArrayList<>();
        for (String f : FEATURES) coeffs.add(sum <= 0 ? 0.2 : w.getOrDefault(f, 0.0) / sum);
        return coeffs;
    }

    /**
     * 使用已填写教师终评分（finalScore）的论文作为监督样本，岭回归拟合 5 维分数 → 终评分。
     */
    @Transactional
    public Map<String, Object> train(Integer minSamples) {
        int min = minSamples == null || minSamples < 3 ? props.getRegression().getMinSamples() : minSamples;
        List<double[]> xs = new ArrayList<>();
        List<Double> ys = new ArrayList<>();
        for (ReviewEntity r : reviewRepo.findAll()) {
            if (r.getFinalScore() == null) continue;
            PaperEntity paper = paperRepo.findById(r.getPaperId()).orElse(null);
            if (paper == null || !"DONE".equals(paper.getStatus())) continue;
            ContentReportEntity report = contentRepo.findFirstByPaperIdOrderByVersionNoDesc(paper.getId()).orElse(null);
            if (report == null) continue;
            Map<String, Double> dims = parseDims(report.getDimensionsJson());
            if (dims == null || dims.size() < FEATURES.size()) continue;
            double[] row = new double[FEATURES.size() + 1];
            for (int i = 0; i < FEATURES.size(); i++) row[i] = dims.getOrDefault(FEATURES.get(i), 60.0) - FEATURE_CENTER;
            row[FEATURES.size()] = 1.0; // intercept
            xs.add(row);
            ys.add(r.getFinalScore());
        }
        if (xs.size() < min) {
            throw BizException.badRequest("可用于训练的教师终评分样本仅 " + xs.size() + " 份，至少需要 " + min + " 份。请先在教师端填写并确认终评分。");
        }
        int n = xs.size();
        int p = FEATURES.size() + 1;
        double[][] xtx = new double[p][p];
        double[] xty = new double[p];
        for (int i = 0; i < n; i++) {
            double[] x = xs.get(i);
            for (int a = 0; a < p; a++) {
                xty[a] += x[a] * ys.get(i);
                for (int b = 0; b < p; b++) xtx[a][b] += x[a] * x[b];
            }
        }
        double baseLambda = props.getRegression().getRidgeLambda();
        // 小样本时自动加强正则，避免五维高度共线导致系数震荡甚至为负；
        // 惩罚项同时把系数向评价标准权重先验收缩：λ‖β - prior‖²
        double lambda = baseLambda * Math.max(1.0, 30.0 / n);
        List<Double> prior = priorCoeffs();
        for (int a = 0; a < FEATURES.size(); a++) {
            xtx[a][a] += lambda;
            xty[a] += lambda * prior.get(a);
        }
        double[] beta = solve(xtx, xty);
        double intercept = beta[FEATURES.size()];
        List<Double> coeffs = new ArrayList<>();
        for (int i = 0; i < FEATURES.size(); i++) coeffs.add(round4(beta[i]));
        double meanY = ys.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double sse = 0, sst = 0, mae = 0;
        for (int i = 0; i < n; i++) {
            double pred = intercept;
            for (int a = 0; a < FEATURES.size(); a++) pred += beta[a] * xs.get(i)[a];
            double err = ys.get(i) - pred;
            sse += err * err;
            mae += Math.abs(err);
            sst += (ys.get(i) - meanY) * (ys.get(i) - meanY);
        }
        double r2 = sst <= 1e-9 ? 1.0 : 1.0 - sse / sst;
        mae = mae / n;

        modelRepo.findAll().forEach(m -> { if (Boolean.TRUE.equals(m.getActive())) { m.setActive(false); modelRepo.save(m); } });
        CalibrationModelEntity model = new CalibrationModelEntity();
        model.setTrainedAt(LocalDateTime.now());
        model.setSampleCount(n);
        model.setMode("RIDGE_REGRESSION");
        model.setFeatureNamesJson(JsonUtils.toJson(FEATURES));
        model.setCoefficientsJson(JsonUtils.toJson(coeffs));
        model.setIntercept(round4(intercept));
        model.setR2(round4(r2));
        model.setMae(round4(mae));
        model.setActive(true);
        model.setNote("使用 " + n + " 份教师终评分样本进行岭回归（λ=" + round4(lambda)
                + "，特征以 75 分为中心，系数向评价标准权重先验收缩）；特征为五维得分，输出为百分制终评分。");
        modelRepo.save(model);
        return toModelView(model);
    }

    private Map<String, Double> parseDims(String json) {
        try {
            List<Map<String, Object>> list = JsonUtils.fromJson(json, List.class);
            if (list == null) return null;
            Map<String, Double> dims = new LinkedHashMap<>();
            for (Map<String, Object> d : list) {
                Object key = d.get("key");
                Object score = d.get("score");
                if (key != null && score instanceof Number num) dims.put(String.valueOf(key), num.doubleValue());
            }
            return dims;
        } catch (Exception e) {
            return null;
        }
    }

    /** 高斯消元（部分主元）求解 Ax=b */
    private double[] solve(double[][] A, double[] b) {
        int n = b.length;
        double[][] a = new double[n][n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(A[i], 0, a[i], 0, n);
            a[i][n] = b[i];
        }
        for (int col = 0; col < n; col++) {
            int pivot = col;
            for (int r = col + 1; r < n; r++) if (Math.abs(a[r][col]) > Math.abs(a[pivot][col])) pivot = r;
            double[] tmp = a[col]; a[col] = a[pivot]; a[pivot] = tmp;
            if (Math.abs(a[col][col]) < 1e-12) throw BizException.badRequest("训练样本存在共线性或数据异常，无法拟合回归模型");
            for (int r = 0; r < n; r++) {
                if (r == col) continue;
                double factor = a[r][col] / a[col][col];
                for (int c = col; c <= n; c++) a[r][c] -= factor * a[col][c];
            }
        }
        double[] x = new double[n];
        for (int i = 0; i < n; i++) x[i] = a[i][n] / a[i][i];
        return x;
    }

    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }
    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }
    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static double round4(double v) { return Math.round(v * 10000.0) / 10000.0; }
}