package com.hnnu.thesiseval.review;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_review", indexes = {
        @Index(name = "idx_review_paper", columnList = "paperId", unique = true)
})
public class ReviewEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long paperId;

    /** agree / revise / disagree */
    @Column(length = 16)
    private String conclusion;

    @Lob
    private String comment;

    private Boolean recommendExcellent = false;
    @Column(length = 64)
    private String teacher;
    @Column(length = 64)
    private String teacherUsername;
    private Long teacherId;

    /** 教师确认或更正的终评分（0-100），作为回归校准的监督标签 */
    private Double finalScore;
    @Column(length = 16)
    private String grade;
    @Column(length = 32)
    private String levelLabel;

    @Column(length = 128)
    private String thesisGroup;

    @Lob
    private String strengths;
    @Lob
    private String weaknesses;
    @Lob
    private String suggestions;
    @Lob
    private String dimensionScoresJson;

    private Boolean locked = false;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public String getConclusion() { return conclusion; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Boolean getRecommendExcellent() { return recommendExcellent; }
    public void setRecommendExcellent(Boolean recommendExcellent) { this.recommendExcellent = recommendExcellent; }
    public String getTeacher() { return teacher; }
    public void setTeacher(String teacher) { this.teacher = teacher; }
    public String getTeacherUsername() { return teacherUsername; }
    public void setTeacherUsername(String teacherUsername) { this.teacherUsername = teacherUsername; }
    public Long getTeacherId() { return teacherId; }
    public void setTeacherId(Long teacherId) { this.teacherId = teacherId; }
    public Double getFinalScore() { return finalScore; }
    public void setFinalScore(Double finalScore) { this.finalScore = finalScore; }
    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }
    public String getLevelLabel() { return levelLabel; }
    public void setLevelLabel(String levelLabel) { this.levelLabel = levelLabel; }
    public String getThesisGroup() { return thesisGroup; }
    public void setThesisGroup(String thesisGroup) { this.thesisGroup = thesisGroup; }
    public String getStrengths() { return strengths; }
    public void setStrengths(String strengths) { this.strengths = strengths; }
    public String getWeaknesses() { return weaknesses; }
    public void setWeaknesses(String weaknesses) { this.weaknesses = weaknesses; }
    public String getSuggestions() { return suggestions; }
    public void setSuggestions(String suggestions) { this.suggestions = suggestions; }
    public String getDimensionScoresJson() { return dimensionScoresJson; }
    public void setDimensionScoresJson(String dimensionScoresJson) { this.dimensionScoresJson = dimensionScoresJson; }
    public Boolean getLocked() { return locked; }
    public void setLocked(Boolean locked) { this.locked = locked; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}