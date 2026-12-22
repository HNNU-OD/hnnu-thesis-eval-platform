package com.hnnu.thesiseval.checker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FormatCheckResult {
    public int checkedItems = 112;
    public int issueCount;
    public int errorCount;
    public int warnCount;
    public int infoCount;
    public double score;
    public String summary;
    public String extractedText = "";
    public boolean supported = true;
    public String warning;
    public List<Map<String, Object>> issues = new ArrayList<>();
    public List<Map<String, Object>> categories = new ArrayList<>();

    public Map<String, Object> toReportView() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("checkedItems", checkedItems);
        m.put("issueCount", issueCount);
        m.put("errorCount", errorCount);
        m.put("warnCount", warnCount);
        m.put("infoCount", infoCount);
        m.put("score", score);
        m.put("summary", summary);
        m.put("supported", supported);
        m.put("warning", warning);
        m.put("categories", categories);
        m.put("issues", issues);
        return m;
    }
}