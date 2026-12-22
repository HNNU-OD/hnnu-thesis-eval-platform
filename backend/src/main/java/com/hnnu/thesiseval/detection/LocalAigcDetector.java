package com.hnnu.thesiseval.detection;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OnnxValue;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import com.hnnu.thesiseval.config.AppProperties;
import com.hnnu.thesiseval.standard.StandardService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.LongBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * 本地 AIGC 疑似度检测：使用 ONNX Runtime 在 JVM 内加载中文 BERT 量化分类模型
 * （yuchuantian/AIGC_detector_zhv3 · int8 ONNX，标签 0=人类 / 1=AI），不调用任何外部接口。
 *
 * 对长论文按 token 切窗并均匀抽样，逐窗推理后按 token 数加权汇总文档级疑似概率，并返回疑似段落的概率。
 */
@Component
public class LocalAigcDetector {
    private static final Logger log = LoggerFactory.getLogger(LocalAigcDetector.class);
    public static final String MODEL_NAME = "yuchuantian/AIGC_detector_zhv3 (int8 ONNX)";
    private static final int MAX_SEQ_LENGTH = 512;

    private final AppProperties props;
    private final StandardService standardService;
    private final Object inferLock = new Object();

    private OrtSession session;
    private OrtEnvironment env;
    private BertWordPieceTokenizer tokenizer;
    private List<String> inputNames = new ArrayList<>();
    private volatile boolean loaded = false;
    private volatile String loadError = "模型尚未初始化";

    public LocalAigcDetector(AppProperties props, StandardService standardService) {
        this.props = props;
        this.standardService = standardService;
    }

    @PostConstruct
    public void init() {
        ensureLoaded();
    }

    @PreDestroy
    public void close() {
        if (session != null) {
            try { session.close(); } catch (Exception ignored) { }
        }
    }

    private synchronized void ensureLoaded() {
        if (loaded) return;
        AppProperties.Aigc cfg = props.getAigc();
        if (!cfg.isEnabled()) {
            loadError = "AIGC 本地检测已关闭（app.aigc.enabled=false）";
            return;
        }
        try {
            Path modelPath = resolvePath(cfg.getModelPath());
            Path vocabPath = resolvePath(cfg.getVocabPath());
            if (modelPath == null || !Files.isRegularFile(modelPath)) {
                loadError = "未找到本地 AIGC 模型文件：" + cfg.getModelPath() + "，请先运行 backend/scripts/download-aigc-model.ps1 下载模型";
                log.warn(loadError);
                return;
            }
            if (vocabPath == null || !Files.isRegularFile(vocabPath)) {
                loadError = "未找到 AIGC 词表文件：" + cfg.getVocabPath();
                log.warn(loadError);
                return;
            }
            this.tokenizer = BertWordPieceTokenizer.load(vocabPath);
            this.env = OrtEnvironment.getEnvironment();
            OrtSession.SessionOptions opts = new OrtSession.SessionOptions();
            opts.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
            this.session = env.createSession(modelPath.toString(), opts);
            this.inputNames = new ArrayList<>(session.getInputNames());
            this.loaded = true;
            log.info("本地 AIGC 检测模型加载成功：{}，输入={}，词表={}，路径={}", MODEL_NAME, inputNames, tokenizer.encode("测试").size(), modelPath.toAbsolutePath());
        } catch (Throwable e) {
            loadError = "本地 AIGC 模型加载失败：" + e.getClass().getSimpleName() + ": " + e.getMessage();
            log.warn(loadError);
        }
    }

    private Path resolvePath(String configured) {
        if (configured == null || configured.isBlank()) return null;
        Path p = Path.of(configured);
        List<Path> candidates = new ArrayList<>();
        if (p.isAbsolute()) candidates.add(p);
        else {
            candidates.add(p.toAbsolutePath().normalize());
            candidates.add(Path.of("backend").resolve(p).toAbsolutePath().normalize());
            String fileName = p.getFileName() == null ? configured : p.getFileName().toString();
            candidates.add(Path.of("models", "aigc-zh-v3", fileName).toAbsolutePath().normalize());
            candidates.add(Path.of("backend", "models", "aigc-zh-v3", fileName).toAbsolutePath().normalize());
        }
        for (Path c : candidates) {
            if (Files.isRegularFile(c)) return c;
        }
        return candidates.get(0);
    }

    public boolean isAvailable() {
        ensureLoaded();
        return loaded;
    }

    public Map<String, Object> detect(String text) {
        AppProperties.Aigc cfg = props.getAigc();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("method", "LOCAL_CHINESE_BERT_CLASSIFIER");
        out.put("provider", "local-onnx-aigc");
        out.put("model", MODEL_NAME);
        out.put("threshold", readThreshold());
        out.put("notice", "AIGC 疑似度由本地中文检测模型给出，仅反映文本统计与语义特征，不等于 AI 生成认定；请教师结合作者说明、修改记录与原文复核。");

        ensureLoaded();
        if (!loaded) {
            out.put("available", false);
            out.put("aigc", null);
            out.put("note", loadError);
            out.put("chunks", List.of());
            return out;
        }
        if (text == null || text.isBlank()) {
            out.put("available", true);
            out.put("aigc", 0.0);
            out.put("probability", 0.0);
            out.put("chunks", List.of());
            out.put("note", "正文为空，未执行检测");
            return out;
        }

        String source = text.length() > cfg.getMaxChars() ? text.substring(0, cfg.getMaxChars()) : text;
        List<Integer> tokenIds = tokenizer.encode(source);
        if (tokenIds.isEmpty()) {
            out.put("available", true);
            out.put("aigc", 0.0);
            out.put("probability", 0.0);
            out.put("chunks", List.of());
            return out;
        }

        int chunkLen = Math.max(32, Math.min(MAX_SEQ_LENGTH - 2, cfg.getChunkTokens()));
        int stride = Math.max(16, Math.min(chunkLen, cfg.getStrideTokens()));
        int maxChunks = Math.max(1, cfg.getMaxChunks());

        List<int[]> allWindows = new ArrayList<>();
        if (tokenIds.size() <= chunkLen) {
            allWindows.add(new int[]{0, tokenIds.size()});
        } else {
            for (int s = 0; s < tokenIds.size(); s += stride) {
                int e = Math.min(tokenIds.size(), s + chunkLen);
                allWindows.add(new int[]{s, e});
                if (e >= tokenIds.size()) break;
            }
        }
        List<int[]> windows = new ArrayList<>();
        if (allWindows.size() <= maxChunks || maxChunks == 1) {
            if (maxChunks == 1) windows.add(allWindows.get(0));
            else windows.addAll(allWindows);
        } else {
            for (int k = 0; k < maxChunks; k++) {
                int idx = (int) Math.round(k * (allWindows.size() - 1.0) / (maxChunks - 1));
                int[] w = allWindows.get(idx);
                if (windows.isEmpty() || windows.get(windows.size() - 1)[0] != w[0]) windows.add(w);
            }
        }

        double weightedSum = 0;
        long totalWeight = 0;
        double maxProb = 0;
        List<Map<String, Object>> chunks = new ArrayList<>();
        int totalTokens = tokenIds.size();
        double threshold = readThreshold();

        for (int ci = 0; ci < windows.size(); ci++) {
            int[] w = windows.get(ci);
            List<Integer> sub = tokenIds.subList(w[0], w[1]);
            double prob = infer(sub);
            int weight = sub.size();
            weightedSum += prob * weight;
            totalWeight += weight;
            maxProb = Math.max(maxProb, prob);
            int from = (int) ((long) w[0] * source.length() / totalTokens);
            int to = (int) Math.min(source.length(), (long) w[1] * source.length() / totalTokens);
            String excerpt = source.substring(Math.max(0, from), Math.max(Math.max(0, from), to)).replaceAll("\\s+", " ").trim();
            if (excerpt.length() > 90) excerpt = excerpt.substring(0, 90) + "…";

            Map<String, Object> chunk = new LinkedHashMap<>();
            chunk.put("index", ci + 1);
            chunk.put("positionPercent", Math.round(w[0] * 1000.0 / totalTokens) / 10.0);
            chunk.put("tokens", weight);
            chunk.put("aiProbability", round4(prob));
            chunk.put("percent", round1(prob * 100));
            chunk.put("flagged", prob * 100 >= threshold);
            chunk.put("excerpt", excerpt);
            chunks.add(chunk);
        }

        double avgProb = totalWeight == 0 ? 0 : weightedSum / totalWeight;
        out.put("available", true);
        out.put("aigc", round1(avgProb * 100));
        out.put("probability", round4(avgProb));
        out.put("maxChunkProbability", round4(maxProb));
        out.put("chunks", chunks);
        out.put("totalTokens", totalTokens);
        out.put("totalWindows", allWindows.size());
        out.put("sampledChunks", windows.size());
        out.put("chunkTokens", chunkLen);
        out.put("note", "对全文抽取 " + windows.size() + " 个窗口（共 " + tokenIds.size() + " 个 token）逐窗推理后加权汇总；疑似度 ≥ 阈值窗口标记为需复核。");
        return out;
    }

    private double infer(List<Integer> tokens) {
        int seq = tokens.size() + 2;
        long[][] arrays = new long[3][seq];
        int cls = tokenizer.clsId(), sep = tokenizer.sepId(), pad = tokenizer.padId();
        arrays[0][0] = cls;
        for (int i = 0; i < tokens.size(); i++) arrays[0][i + 1] = tokens.get(i);
        arrays[0][seq - 1] = sep;

        long[] mask = new long[seq];
        Arrays.fill(mask, 1L);
        long[] typeIds = new long[seq];

        Map<String, OnnxTensor> feeds = new LinkedHashMap<>();
        List<OnnxTensor> opened = new ArrayList<>();
        synchronized (inferLock) {
            try {
                for (String name : inputNames) {
                    long[] data;
                    if ("attention_mask".equals(name)) data = mask;
                    else if ("token_type_ids".equals(name)) data = typeIds;
                    else data = arrays[0];
                    OnnxTensor t = OnnxTensor.createTensor(env, LongBuffer.wrap(data), new long[]{1, seq});
                    opened.add(t);
                    feeds.put(name, t);
                }
                try (OrtSession.Result result = session.run(feeds)) {
                    OnnxValue first = result.get(0);
                    if (first == null || !(first instanceof OnnxTensor tensor)) return 0.0;
                    float[] logits = extractLogits(tensor.getValue());
                    if (logits == null || logits.length == 0) return 0.0;
                    if (logits.length == 1) {
                        return sigmoid(logits[0]);
                    }
                    // 二分类 softmax 取 label=1（AI）的概率
                    float max = Math.max(logits[0], logits[1]);
                    double e0 = Math.exp(logits[0] - max);
                    double e1 = Math.exp(logits[1] - max);
                    return e1 / (e0 + e1);
                }
            } catch (Throwable e) {
                log.warn("AIGC 模型推理失败：{}: {}", e.getClass().getSimpleName(), e.getMessage());
                return 0.0;
            } finally {
                for (OnnxTensor t : opened) {
                    try { t.close(); } catch (Exception ignored) { }
                }
            }
        }
    }

    private float[] extractLogits(Object value) {
        if (value instanceof float[][] arr && arr.length > 0) return arr[0];
        if (value instanceof float[] arr) return arr;
        if (value instanceof double[][] arr && arr.length > 0) {
            float[] out = new float[arr[0].length];
            for (int i = 0; i < out.length; i++) out[i] = (float) arr[0][i];
            return out;
        }
        return null;
    }

    private double readThreshold() {
        try {
            Object std = standardService.get();
            if (std instanceof Map<?, ?> stdMap && stdMap.get("thresholds") instanceof Map<?, ?> th && th.get("aigc") instanceof Number n) {
                return n.doubleValue();
            }
        } catch (Exception ignored) { }
        return 40.0;
    }

    private static double sigmoid(double x) {
        return 1.0 / (1.0 + Math.exp(-x));
    }

    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }
    private static double round4(double v) { return Math.round(v * 10000.0) / 10000.0; }
}