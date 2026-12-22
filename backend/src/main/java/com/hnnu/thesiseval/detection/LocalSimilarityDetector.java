package com.hnnu.thesiseval.detection;

import com.hnnu.thesiseval.config.AppProperties;
import com.hnnu.thesiseval.paper.PaperEntity;
import com.hnnu.thesiseval.paper.PaperRepository;
import com.hnnu.thesiseval.standard.StandardService;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 本地文字复制比检测：把论文规范化后切成字符 shingle，生成长整型指纹（与 SimHash / MinHash 同源的 n-gram 指纹思路），
 * 与平台内已上传论文逐篇比对，统计当前论文被覆盖的窗口比例，并回溯连续命中的重复片段。
 *
 * 注意：只与本地平台论文库比对，不联网、不包含知网/万方等外部库；结果是“平台内文字重合度”，不是官方查重率。
 */
@Component
public class LocalSimilarityDetector {
    private static final long BASE = 1315423911L;

    private final PaperRepository paperRepo;
    private final AppProperties props;
    private final StandardService standardService;

    public LocalSimilarityDetector(PaperRepository paperRepo, AppProperties props, StandardService standardService) {
        this.paperRepo = paperRepo;
        this.props = props;
        this.standardService = standardService;
    }

    public Map<String, Object> detect(String text, Long selfPaperId) {
        AppProperties.Similarity cfg = props.getSimilarity();
        int k = Math.max(5, cfg.getShingleLength());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("method", "LOCAL_NGRAM_FINGERPRINT");
        out.put("methodLabel", "本地字符指纹比对（" + k + "-gram 滑窗指纹）");
        out.put("corpusScope", "本平台已上传论文库（不含互联网、知网/万方等外部库）");
        out.put("shingleLength", k);
        out.put("threshold", readThreshold());
        out.put("disclaimer", "文字复制比表示与平台内论文库的字符指纹重合度，不等于知网等官方查重结果；仅供教师参考，需人工复核。");

        NormalizedText query = normalize(text);
        int n = query.norm.length();
        if (n < k * 2) {
            out.put("similarity", 0.0);
            out.put("corpusSize", 0);
            out.put("totalWindows", Math.max(0, n - k + 1));
            out.put("matchedWindows", 0);
            out.put("matches", List.of());
            return out;
        }

        int total = n - k + 1;
        long[] queryHashes = rollingHashes(query.norm, k);
        boolean[] covered = new boolean[total];
        List<Map<String, Object>> matches = new ArrayList<>();
        int corpusSize = 0;

        for (PaperEntity other : paperRepo.findAll()) {
            if (other == null || Objects.equals(other.getId(), selfPaperId)) continue;
            String otherText = other.getExtractedText();
            if (otherText == null || otherText.length() < 80) continue;
            NormalizedText ot = normalize(otherText);
            if (ot.norm.length() < k) continue;
            corpusSize++;

            Set<Long> otherSet = new HashSet<>();
            for (long h : rollingHashes(ot.norm, k)) otherSet.add(h);

            boolean[] localMatched = new boolean[total];
            int matched = 0;
            for (int i = 0; i < total; i++) {
                if (otherSet.contains(queryHashes[i])) {
                    localMatched[i] = true;
                    covered[i] = true;
                    matched++;
                }
            }
            // 至少连续命中几个窗口才认为是有效重合，过滤偶然的单窗口碰撞
            if (matched < 3) continue;
            List<Map<String, Object>> passages = extractPassages(localMatched, query, k, cfg);
            if (passages.isEmpty()) continue;

            double pct = round1(matched * 100.0 / total);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("paperId", other.getId());
            m.put("title", other.getTitle());
            m.put("author", other.getAuthor());
            m.put("studentNo", other.getStudentNo());
            m.put("similarity", pct);
            m.put("matchedWindows", matched);
            m.put("totalWindows", total);
            m.put("passages", passages);
            matches.add(m);
        }

        int union = 0;
        for (boolean b : covered) if (b) union++;
        double similarity = round1(union * 100.0 / total);
        matches.sort((a, b) -> Double.compare(((Number) b.get("similarity")).doubleValue(), ((Number) a.get("similarity")).doubleValue()));
        if (matches.size() > cfg.getMaxMatches()) matches = new ArrayList<>(matches.subList(0, cfg.getMaxMatches()));

        out.put("similarity", similarity);
        out.put("corpusSize", corpusSize);
        out.put("totalWindows", total);
        out.put("matchedWindows", union);
        out.put("matches", matches);
        return out;
    }

    private Double readThreshold() {
        try {
            Object std = standardService.get();
            if (std instanceof Map<?, ?> stdMap && stdMap.get("thresholds") instanceof Map<?, ?> th && th.get("similarity") instanceof Number n) {
                return n.doubleValue();
            }
        } catch (Exception ignored) { }
        return 20.0;
    }

    /** 只保留字母、数字、汉字并小写化，同时记录每个规范化字符在原文中的位置 */
    private NormalizedText normalize(String text) {
        if (text == null || text.isEmpty()) return new NormalizedText("", "", new int[0]);
        StringBuilder sb = new StringBuilder(text.length());
        int[] mapping = new int[text.length()];
        int m = 0;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            int step = Character.charCount(cp);
            if (cp == '\u200B' || cp == '\u200C' || cp == '\u200D' || cp == '\uFEFF') {
                i += step;
                continue;
            }
            if (Character.isLetterOrDigit(cp)) {
                int lower = Character.toLowerCase(cp);
                int before = sb.length();
                sb.appendCodePoint(lower);
                for (int k = before; k < sb.length(); k++) {
                    if (m < mapping.length) mapping[m++] = i;
                }
            }
            i += step;
        }
        return new NormalizedText(text, sb.toString(), Arrays.copyOf(mapping, Math.min(m, sb.length())));
    }

    private long[] rollingHashes(String s, int k) {
        int n = s.length();
        int total = n - k + 1;
        long[] out = new long[Math.max(0, total)];
        if (total <= 0) return out;
        long pow = 1;
        long h = 0;
        for (int i = 0; i < k; i++) {
            h = h * BASE + (s.charAt(i) + 1);
            if (i < k - 1) pow *= BASE;
        }
        out[0] = h;
        for (int i = 1; i < total; i++) {
            long outChar = s.charAt(i - 1) + 1;
            long inChar = s.charAt(i + k - 1) + 1;
            h = (h - outChar * pow) * BASE + inChar;
            out[i] = h;
        }
        return out;
    }

    private List<Map<String, Object>> extractPassages(boolean[] matched, NormalizedText qt, int k, AppProperties.Similarity cfg) {
        int total = matched.length;
        List<int[]> runs = new ArrayList<>();
        int i = 0;
        while (i < total) {
            if (!matched[i]) {
                i++;
                continue;
            }
            int start = i;
            int end = i;
            while (end + 1 < total && matched[end + 1]) end++;
            int startChar = start;
            int endChar = end + k - 1;
            int length = endChar - startChar + 1;
            if (length >= cfg.getMinPassageLength()) runs.add(new int[]{startChar, endChar, length});
            i = end + 1;
        }
        runs.sort((a, b) -> Integer.compare(b[2], a[2]));
        List<Map<String, Object>> passages = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int[] run : runs) {
            if (passages.size() >= cfg.getMaxPassagesPerMatch()) break;
            int s = Math.max(0, Math.min(run[0], qt.mapping.length - 1));
            int e = Math.max(0, Math.min(run[1], qt.mapping.length - 1));
            int origStart = qt.mapping[s];
            int origEnd = qt.mapping[e] + 1;
            String snippet = qt.original.substring(origStart, Math.min(qt.original.length(), origEnd))
                    .replaceAll("\\s+", " ").trim();
            if (snippet.length() > cfg.getMaxPassageChars()) {
                snippet = snippet.substring(0, cfg.getMaxPassageChars()) + "…";
            }
            if (snippet.length() < 8 || !seen.add(snippet)) continue;
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("length", run[2]);
            p.put("text", snippet);
            passages.add(p);
        }
        return passages;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static class NormalizedText {
        final String original;
        final String norm;
        final int[] mapping;

        NormalizedText(String original, String norm, int[] mapping) {
            this.original = original;
            this.norm = norm;
            this.mapping = mapping;
        }
    }
}