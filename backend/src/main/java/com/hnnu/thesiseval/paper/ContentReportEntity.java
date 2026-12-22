package com.hnnu.thesiseval.paper;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 内容质量评价报告（仅教师/管理员可见）：LLM/启发式五维评分 + 证据 + 回归校准结果。
 */
@Entity
@Table(name = "t_content_report", indexes = {
        @Index(name = "idx_content_paper", columnList = "paperId")
})
public class ContentReportEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long paperId;

    private Integer versionNo = 1;
    private LocalDateTime createdAt = LocalDateTime.now();

    /** llm / heuristic-demo / llm-fallback */
    @Column(length = 64)
    private String provider;
    @Column(length = 128)
    private String model;
    @Column(length = 64)
    private String promptVersion;

    @Lob
    private String dimensionsJson;
    @Lob
    private String contentIssuesJson;
    @Lob
    private String strengthsJson;
    @Lob
    private String weaknessesJson;
    @Lob
    private String suggestionsJson;
    @Lob
    private String evidenceJson;
    @Lob
    private String overallComment;
    @Lob
    private String rawResponse;

    private Double rawWeightedScore;
    private Double calibratedScore;
    private Double confidence;
    @Column(length = 512)
    private String calibrationMode;
    @Lob
    private String calibrationMetaJson;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getPromptVersion() { return promptVersion; }
    public void setPromptVersion(String promptVersion) { this.promptVersion = promptVersion; }
    public String getDimensionsJson() { return dimensionsJson; }
    public void setDimensionsJson(String dimensionsJson) { this.dimensionsJson = dimensionsJson; }
    public String getContentIssuesJson() { return contentIssuesJson; }
    public void setContentIssuesJson(String contentIssuesJson) { this.contentIssuesJson = contentIssuesJson; }
    public String getStrengthsJson() { return strengthsJson; }
    public void setStrengthsJson(String strengthsJson) { this.strengthsJson = strengthsJson; }
    public String getWeaknessesJson() { return weaknessesJson; }
    public void setWeaknessesJson(String weaknessesJson) { this.weaknessesJson = weaknessesJson; }
    public String getSuggestionsJson() { return suggestionsJson; }
    public void setSuggestionsJson(String suggestionsJson) { this.suggestionsJson = suggestionsJson; }
    public String getEvidenceJson() { return evidenceJson; }
    public void setEvidenceJson(String evidenceJson) { this.evidenceJson = evidenceJson; }
    public String getOverallComment() { return overallComment; }
    public void setOverallComment(String overallComment) { this.overallComment = overallComment; }
    public String getRawResponse() { return rawResponse; }
    public void setRawResponse(String rawResponse) { this.rawResponse = rawResponse; }
    public Double getRawWeightedScore() { return rawWeightedScore; }
    public void setRawWeightedScore(Double rawWeightedScore) { this.rawWeightedScore = rawWeightedScore; }
    public Double getCalibratedScore() { return calibratedScore; }
    public void setCalibratedScore(Double calibratedScore) { this.calibratedScore = calibratedScore; }
    public Double getConfidence() { return confidence; }
    public void setConfidence(Double confidence) { this.confidence = confidence; }
    public String getCalibrationMode() { return calibrationMode; }
    public void setCalibrationMode(String calibrationMode) { this.calibrationMode = calibrationMode; }
    public String getCalibrationMetaJson() { return calibrationMetaJson; }
    public void setCalibrationMetaJson(String calibrationMetaJson) { this.calibrationMetaJson = calibrationMetaJson; }
}