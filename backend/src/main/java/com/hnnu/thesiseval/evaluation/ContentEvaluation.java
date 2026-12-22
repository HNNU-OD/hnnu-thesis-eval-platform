package com.hnnu.thesiseval.evaluation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ContentEvaluation {
    public String provider;
    public String model;
    public String promptVersion = "rubric-2026-v1";
    public String overallComment = "";
    public String rawResponse;
    public double confidence = 0.7;
    public double rawWeightedScore;
    public List<Map<String, Object>> dimensions = new ArrayList<>();
    public List<Map<String, Object>> contentIssues = new ArrayList<>();
    public List<Map<String, Object>> strengths = new ArrayList<>();
    public List<Map<String, Object>> weaknesses = new ArrayList<>();
    public List<Map<String, Object>> suggestions = new ArrayList<>();
    public List<Map<String, Object>> evidence = new ArrayList<>();

    public Map<String, Double> dimensionScores() {
        Map<String, Double> map = new LinkedHashMap<>();
        for (Map<String, Object> d : dimensions) {
            Object key = d.get("key");
            Object score = d.get("score");
            if (key != null && score instanceof Number n) map.put(String.valueOf(key), n.doubleValue());
        }
        return map;
    }
}