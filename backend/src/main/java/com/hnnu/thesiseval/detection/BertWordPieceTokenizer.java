package com.hnnu.thesiseval.detection;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.*;

/**
 * BERT WordPiece 分词器（Java 本地实现，不依赖 Python）：
 * 对应 bert-base-chinese / chinese-roberta-wwm-ext 的 BertTokenizer（do_lower_case=true）。
 */
public class BertWordPieceTokenizer {
    private final Map<String, Integer> vocab = new HashMap<>();
    private int padId = 0;
    private int unkId = 100;
    private int clsId = 101;
    private int sepId = 102;

    public static BertWordPieceTokenizer load(Path vocabPath) throws IOException {
        BertWordPieceTokenizer t = new BertWordPieceTokenizer();
        List<String> lines = Files.readAllLines(vocabPath, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String token = lines.get(i).trim();
            if (token.isEmpty()) continue;
            t.vocab.putIfAbsent(token, i);
        }
        t.padId = t.vocab.getOrDefault("[PAD]", 0);
        t.unkId = t.vocab.getOrDefault("[UNK]", 100);
        t.clsId = t.vocab.getOrDefault("[CLS]", 101);
        t.sepId = t.vocab.getOrDefault("[SEP]", 102);
        if (t.vocab.size() < 1000) throw new IOException("词表内容异常：" + vocabPath);
        return t;
    }

    public int padId() { return padId; }
    public int unkId() { return unkId; }
    public int clsId() { return clsId; }
    public int sepId() { return sepId; }

    /** 返回不含 [CLS]/[SEP] 的 token id 序列 */
    public List<Integer> encode(String text) {
        List<Integer> ids = new ArrayList<>();
        if (text == null || text.isEmpty()) return ids;
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC);
        for (String token : basicTokenize(normalized)) {
            if (vocab.containsKey(token)) {
                ids.add(vocab.get(token));
                continue;
            }
            if (token.length() > 100) {
                ids.add(unkId);
                continue;
            }
            List<Integer> sub = new ArrayList<>();
            int start = 0;
            boolean bad = false;
            while (start < token.length()) {
                int end = token.length();
                Integer cur = null;
                while (start < end) {
                    String piece = token.substring(start, end);
                    if (start > 0) piece = "##" + piece;
                    Integer id = vocab.get(piece);
                    if (id != null) {
                        cur = id;
                        break;
                    }
                    end--;
                }
                if (cur == null) {
                    bad = true;
                    break;
                }
                sub.add(cur);
                start = end;
            }
            if (bad) ids.add(unkId);
            else ids.addAll(sub);
        }
        return ids;
    }

    private List<String> basicTokenize(String text) {
        List<String> tokens = new ArrayList<>();
        StringBuilder buf = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            int step = Character.charCount(cp);
            i += step;
            if (cp == 0 || cp == 0xFFFD || cp == 0x200B || cp == 0x200C || cp == 0x200D || cp == 0xFEFF) continue;
            int type = Character.getType(cp);
            if (type == Character.CONTROL || type == Character.FORMAT) continue;
            if (Character.isWhitespace(cp)) {
                flush(buf, tokens);
                continue;
            }
            if (isCjk(cp)) {
                flush(buf, tokens);
                tokens.add(new String(Character.toChars(cp)));
                continue;
            }
            if (Character.isLetterOrDigit(cp)) {
                buf.appendCodePoint(Character.toLowerCase(cp));
                continue;
            }
            // 标点与符号：单独成词（中英文标点均如此）
            flush(buf, tokens);
            tokens.add(new String(Character.toChars(cp)));
        }
        flush(buf, tokens);
        return tokens;
    }

    private static void flush(StringBuilder buf, List<String> tokens) {
        if (buf.length() > 0) {
            tokens.add(buf.toString());
            buf.setLength(0);
        }
    }

    private static boolean isCjk(int cp) {
        return (cp >= 0x4E00 && cp <= 0x9FFF)
                || (cp >= 0x3400 && cp <= 0x4DBF)
                || (cp >= 0x20000 && cp <= 0x2A6DF)
                || (cp >= 0x2A700 && cp <= 0x2B73F)
                || (cp >= 0x2B740 && cp <= 0x2B81F)
                || (cp >= 0x2B820 && cp <= 0x2CEAF)
                || (cp >= 0xF900 && cp <= 0xFAFF)
                || (cp >= 0x2F800 && cp <= 0x2FA1F);
    }
}