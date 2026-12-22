package com.hnnu.thesiseval.standard;

import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.common.JsonUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 评价标准：质量五要素（含指标）、格式检测分类、合格线与等级区间。
 * 存储于 t_app_config（config_key = standards），首次访问自动写入默认值。
 */
@Service
public class StandardService {
    public static final String CONFIG_KEY = "standards";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final AppConfigRepository repo;

    public StandardService(AppConfigRepository repo) {
        this.repo = repo;
    }

    public static Map<String, Object> defaults() {
        Map<String, Object> root = new LinkedHashMap<>();

        Map<String, Object> weights = new LinkedHashMap<>();
        weights.put("topic", 15);
        weights.put("writing", 15);
        weights.put("logic", 20);
        weights.put("ability", 30);
        weights.put("norm", 20);
        root.put("weights", weights);

        Map<String, Object> thresholds = new LinkedHashMap<>();
        thresholds.put("similarity", 20);
        thresholds.put("aigc", 40);
        thresholds.put("perTenThousand", 5);
        thresholds.put("qualityPass", 60);
        thresholds.put("excellent", 90);
        root.put("thresholds", thresholds);

        root.put("dimensions", defaultDimensions());

        List<Map<String, Object>> bands = new ArrayList<>();
        bands.add(band(90, "A", "优秀"));
        bands.add(band(85, "B+", "良好"));
        bands.add(band(80, "B", "良好"));
        bands.add(band(75, "C", "中等"));
        bands.add(band(60, "D", "及格"));
        bands.add(band(0, "F", "不及格"));
        root.put("gradeBands", bands);

        root.put("formatCategories", defaultFormatCategories());
        root.put("rulesVersion", "2026-v1");
        root.put("updatedAt", LocalDateTime.now().format(FMT));
        return root;
    }

    private static Map<String, Object> band(int min, String grade, String label) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("min", min);
        m.put("grade", grade);
        m.put("label", label);
        return m;
    }

    private static List<Map<String, Object>> defaultDimensions() {
        List<Map<String, Object>> dims = new ArrayList<>();
        dims.add(dim("topic", "选题意义", 15, "是否符合专业培养目标，是否具有理论或实践价值",
                ind("选题方向契合度", 8), ind("研究价值与实践意义", 7)));
        dims.add(dim("writing", "写作安排", 15, "工作量是否饱满、文献调研是否充分、文字表达是否规范",
                ind("文献调研充分性", 6), ind("工作量与进度安排", 5), ind("文字表达", 4)));
        dims.add(dim("logic", "逻辑构建", 20, "结构是否完整、层次分明，论点论据论证是否严谨",
                ind("层次体系与结构组织", 10), ind("逻辑分析与论证充分性", 10)));
        dims.add(dim("ability", "专业能力", 30, "综合运用专业知识、分析解决问题与创新能力",
                ind("综合应用知识能力", 10), ind("分析解决问题能力", 12), ind("创新能力", 8)));
        dims.add(dim("norm", "学术规范", 20, "行文规范（图表、公式、缩略词）与引用、参考文献规范",
                ind("行文规范", 10), ind("引用与参考文献规范", 10)));
        return dims;
    }

    private static Map<String, Object> dim(String key, String name, int weight, String desc, Map<String, Object>... indicators) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("name", name);
        m.put("weight", weight);
        m.put("desc", desc);
        m.put("indicators", new ArrayList<>(Arrays.asList(indicators)));
        return m;
    }

    private static Map<String, Object> ind(String name, int weight) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("weight", weight);
        return m;
    }

    private static List<Map<String, Object>> defaultFormatCategories() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(cat("structure", "结构完整性", "Files", "封面、中英文摘要、目录、正文、参考文献、致谢、附录等必备部分", 12,
                sample("error", "缺少“附录”章节", "全文", "学校模板要求包含附录（代码清单/原始数据），当前未检测到该章节标题。", "在致谢前新增“附录”一级标题，按学校模板样式设置。"),
                sample("warn", "英文摘要与中文摘要关键词数量不一致", "摘要页", "中文关键词与英文关键词数量不一致。", "补齐英文关键词，与中文一一对应。")));
        list.add(cat("font", "字体字号", "EditPen", "各级标题、正文、摘要、图表标题的字体与字号", 20,
                sample("error", "二级标题字体不符合模板", "正文", "模板要求各级标题使用黑体，正文使用仿宋。", "选中该标题 → 字体改为“黑体”、字号“四号”。"),
                sample("warn", "表格内文字字号偏大", "表格", "模板要求表格内文字使用五号或小四。", "全选表格文字，字号改为模板要求字号。")));
        list.add(cat("paragraph", "段落行距", "Operation", "行距、段前段后间距、首行缩进 2 字符、对齐方式", 14,
                sample("error", "正文行距不统一", "正文", "模板要求 1.5 倍行距或固定值 20–28 磅。", "全选正文 → 段落 → 行距设为模板要求值。"),
                sample("warn", "首行缩进使用了空格而非“首行缩进 2 字符”", "正文", "检测到段首使用全角空格代替首行缩进。", "删除段首空格，段落设置首行缩进 2 字符。")));
        list.add(cat("header", "页眉页脚", "Postcard", "页眉文字、页脚页码、奇偶页不同、封面不编页码", 10,
                sample("error", "页眉文字与学校模板不一致", "页眉", "页眉应为学校统一文字。", "双击页眉修改为学校统一文字。"),
                sample("warn", "正文页码未从 1 开始", "页脚", "正文页码应单独设置起始值 1。", "正文节取消“链接到前一节”，页码 → 设置起始值 1。")));
        list.add(cat("figure", "图表公式", "Histogram", "图题表题位置、编号连续性、三线表、公式编号、图表来源", 18,
                sample("error", "图题位置错误", "图表", "图题应位于图下方，表题位于表上方。", "将图题移至图片下方居中。"),
                sample("warn", "公式未编号", "公式", "独立公式应右侧编号。", "公式居中，右侧用制表位添加编号。")));
        list.add(cat("reference", "参考文献", "Collection", "GB/T 7714-2015 著录格式、正文引用与文后列表一一对应", 22,
                sample("error", "参考文献著录格式不规范", "参考文献", "缺少文献类型标识（如 [J]、[M]、[EB/OL]）。", "按 GB/T 7714-2015 补全文献类型标识。"),
                sample("warn", "正文引用序号与文后列表不对应", "正文", "正文引用序号在文后列表中缺失，或文献未在正文引用。", "核对引用序号，补充缺失文献或修正角标。")));
        list.add(cat("punctuation", "标点符号与语言", "ChatDotSquare", "中英文标点混用、全半角、数字用法、错别字与重复表达", 16,
                sample("warn", "中英文标点混用", "正文", "中文语境下使用了英文标点。", "替换为中文全角标点。"),
                sample("warn", "疑似错别字或重复词", "正文", "检测到重复字词或常见错别字。", "核对并修正。")));
        return list;
    }

    private static Map<String, Object> cat(String key, String name, String icon, String desc, int total, Map<String, Object>... issues) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("name", name);
        m.put("icon", icon);
        m.put("desc", desc);
        m.put("total", total);
        m.put("issues", new ArrayList<>(Arrays.asList(issues)));
        return m;
    }

    private static Map<String, Object> sample(String level, String title, String page, String detail, String fix) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("level", level);
        m.put("title", title);
        m.put("page", page);
        m.put("detail", detail);
        m.put("fix", fix);
        return m;
    }

    public Map<String, Object> get() {
        AppConfigEntity e = repo.findById(CONFIG_KEY).orElse(null);
        if (e == null || e.getConfigValue() == null || e.getConfigValue().isBlank()) {
            Map<String, Object> def = defaults();
            saveRaw(def);
            return def;
        }
        Map<String, Object> saved = JsonUtils.fromJson(e.getConfigValue(), Map.class);
        if (saved == null) return defaults();
        Map<String, Object> merged = defaults();
        merged.putAll(saved);
        // 如果保存过旧版缺字段，至少保证 weights/thresholds/dimensions/formatCategories 存在
        return merged;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> save(Map<String, Object> body) {
        if (body == null) throw BizException.badRequest("请求体不能为空");
        Map<String, Object> current = get();
        Map<String, Object> next = new LinkedHashMap<>(current);

        if (body.get("weights") instanceof Map<?, ?> w) {
            Map<String, Object> weights = new LinkedHashMap<>();
            double total = 0;
            for (String key : List.of("topic", "writing", "logic", "ability", "norm")) {
                Object v = w.get(key);
                if (v == null || !(v instanceof Number)) throw BizException.badRequest("权重 " + key + " 必须为数字");
                double d = ((Number) v).doubleValue();
                if (d < 0) throw BizException.badRequest("权重不能为负数");
                weights.put(key, v);
                total += d;
            }
            if (Math.abs(total - 100) > 0.01) throw BizException.badRequest("五要素权重合计必须为 100%，当前为 " + total + "%");
            next.put("weights", weights);
        }
        if (body.get("thresholds") instanceof Map<?, ?> t) {
            Map<String, Object> thresholds = new LinkedHashMap<>((Map<String, Object>) current.get("thresholds"));
            for (String key : thresholds.keySet()) {
                if (t.get(key) != null) {
                    Object v = t.get(key);
                    if (!(v instanceof Number)) throw BizException.badRequest("合格线 " + key + " 必须为数字");
                    thresholds.put(key, v);
                }
            }
            next.put("thresholds", thresholds);
        }
        if (body.get("dimensions") instanceof List<?> dims && !dims.isEmpty()) {
            next.put("dimensions", dims);
        }
        if (body.get("gradeBands") instanceof List<?> bands && !bands.isEmpty()) {
            next.put("gradeBands", bands);
        }
        next.put("updatedAt", LocalDateTime.now().format(FMT));
        // 同步 dimensions 权重到 weights（若前端只传 dimensions）
        next.put("weights", weightsFromDimensions(next));
        saveRaw(next);
        return next;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> weightsFromDimensions(Map<String, Object> std) {
        Map<String, Object> weights = new LinkedHashMap<>();
        if (std.get("dimensions") instanceof List<?> dims) {
            for (Object o : dims) {
                if (o instanceof Map<?, ?> d && d.get("key") != null && d.get("weight") instanceof Number n) {
                    weights.put(String.valueOf(d.get("key")), n);
                }
            }
        }
        if (weights.isEmpty() && std.get("weights") instanceof Map<?, ?> w) {
            for (Map.Entry<?, ?> e : w.entrySet()) weights.put(String.valueOf(e.getKey()), e.getValue());
        }
        return weights;
    }

    @Transactional
    public Map<String, Object> reset() {
        Map<String, Object> def = defaults();
        saveRaw(def);
        return def;
    }

    private void saveRaw(Map<String, Object> value) {
        AppConfigEntity e = new AppConfigEntity(CONFIG_KEY, JsonUtils.toJson(value));
        e.setUpdatedAt(LocalDateTime.now());
        repo.save(e);
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> dimensions() {
        Object d = get().get("dimensions");
        return d instanceof List<?> list ? (List<Map<String, Object>>) list : defaultDimensions();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Double> weightMap() {
        Map<String, Double> map = new LinkedHashMap<>();
        Object w = get().get("weights");
        if (w instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (e.getValue() instanceof Number n) map.put(String.valueOf(e.getKey()), n.doubleValue());
            }
        }
        if (map.isEmpty()) {
            map.put("topic", 15.0); map.put("writing", 15.0); map.put("logic", 20.0);
            map.put("ability", 30.0); map.put("norm", 20.0);
        }
        return map;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> gradeFor(double score) {
        List<Map<String, Object>> bands;
        Object b = get().get("gradeBands");
        if (b instanceof List<?> list && !list.isEmpty()) bands = (List<Map<String, Object>>) b;
        else bands = List.of(band(90, "A", "优秀"), band(85, "B+", "良好"), band(80, "B", "良好"),
                band(75, "C", "中等"), band(60, "D", "及格"), band(0, "F", "不及格"));
        for (Map<String, Object> band : bands) {
            double min = band.get("min") instanceof Number n ? n.doubleValue() : 0;
            if (score >= min) {
                Map<String, Object> res = new LinkedHashMap<>(band);
                res.put("score", Math.round(score * 10.0) / 10.0);
                return res;
            }
        }
        Map<String, Object> last = bands.get(bands.size() - 1);
        Map<String, Object> res = new LinkedHashMap<>(last);
        res.put("score", Math.round(score * 10.0) / 10.0);
        return res;
    }

    public double threshold(String key, double fallback) {
        Object t = get().get("thresholds");
        if (t instanceof Map<?, ?> m && m.get(key) instanceof Number n) return n.doubleValue();
        return fallback;
    }
}