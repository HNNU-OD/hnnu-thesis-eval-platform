package com.hnnu.thesiseval.paper;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * 形式审查报告（学生端可见）：只涉及格式、结构、语言表达、引用著录等形式问题，不含内容评分。
 */
@Entity
@Table(name = "t_format_report", indexes = {
        @Index(name = "idx_format_paper", columnList = "paperId")
})
public class FormatReportEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long paperId;

    private Integer versionNo = 1;
    private LocalDateTime createdAt = LocalDateTime.now();

    private Integer checkedItems;
    private Integer issueCount;
    private Integer errorCount;
    private Integer warnCount;
    private Double score;

    @Lob
    private String summary;

    @Lob
    private String categoriesJson;

    @Lob
    private String issuesJson;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Integer getCheckedItems() { return checkedItems; }
    public void setCheckedItems(Integer checkedItems) { this.checkedItems = checkedItems; }
    public Integer getIssueCount() { return issueCount; }
    public void setIssueCount(Integer issueCount) { this.issueCount = issueCount; }
    public Integer getErrorCount() { return errorCount; }
    public void setErrorCount(Integer errorCount) { this.errorCount = errorCount; }
    public Integer getWarnCount() { return warnCount; }
    public void setWarnCount(Integer warnCount) { this.warnCount = warnCount; }
    public Double getScore() { return score; }
    public void setScore(Double score) { this.score = score; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getCategoriesJson() { return categoriesJson; }
    public void setCategoriesJson(String categoriesJson) { this.categoriesJson = categoriesJson; }
    public String getIssuesJson() { return issuesJson; }
    public void setIssuesJson(String issuesJson) { this.issuesJson = issuesJson; }
}