package com.hnnu.thesiseval.paper;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_paper", indexes = {
        @Index(name = "idx_paper_student", columnList = "studentNo"),
        @Index(name = "idx_paper_status", columnList = "status")
})
public class PaperEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(length = 64)
    private String author;

    @Column(length = 64)
    private String studentNo;

    @Column(length = 128)
    private String college;

    @Column(length = 128)
    private String major;

    @Column(length = 128)
    private String advisor;

    @Column(length = 512)
    private String fileName;

    @Column(length = 256)
    private String storedName;

    @Column(length = 64)
    private String fileHash;

    private Long fileSize;

    @Column(length = 255)
    private String template;

    /** DESIGN 系统开发类 / ALGORITHM 算法实验类 / OTHER 其他 */
    @Column(length = 32)
    private String thesisType;

    private Long uploaderId;

    private LocalDateTime uploadTime = LocalDateTime.now();

    /** PENDING / EVALUATING / DONE / FAILED */
    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(length = 128)
    private String modules;

    private Double similarity;
    private Double aigc;
    private Integer formatErrors;
    private Integer formatChecked;
    private Integer qualityScore;
    @Column(length = 16)
    private String qualityGrade;
    @Column(length = 32)
    private String qualityLevel;

    private Double rawWeightedScore;
    @Column(length = 32)
    private String calibrationMode;

    @Lob
    @Column(name = "extracted_text")
    private String extractedText;

    /** 本地文字复制比检测详情的 JSON（命中来源与重复片段） */
    @Lob
    @Column(name = "similarity_detail")
    private String similarityDetailJson;

    /** 本地 AIGC 疑似度检测详情的 JSON（模型信息与疑似段落） */
    @Lob
    @Column(name = "aigc_detail")
    private String aigcDetailJson;

    @Column(length = 1000)
    private String errorMessage;

    private LocalDateTime evaluatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getStudentNo() { return studentNo; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }
    public String getCollege() { return college; }
    public void setCollege(String college) { this.college = college; }
    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }
    public String getAdvisor() { return advisor; }
    public void setAdvisor(String advisor) { this.advisor = advisor; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getStoredName() { return storedName; }
    public void setStoredName(String storedName) { this.storedName = storedName; }
    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public String getTemplate() { return template; }
    public void setTemplate(String template) { this.template = template; }
    public String getThesisType() { return thesisType; }
    public void setThesisType(String thesisType) { this.thesisType = thesisType; }
    public Long getUploaderId() { return uploaderId; }
    public void setUploaderId(Long uploaderId) { this.uploaderId = uploaderId; }
    public LocalDateTime getUploadTime() { return uploadTime; }
    public void setUploadTime(LocalDateTime uploadTime) { this.uploadTime = uploadTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getModules() { return modules; }
    public void setModules(String modules) { this.modules = modules; }
    public Double getSimilarity() { return similarity; }
    public void setSimilarity(Double similarity) { this.similarity = similarity; }
    public Double getAigc() { return aigc; }
    public void setAigc(Double aigc) { this.aigc = aigc; }
    public Integer getFormatErrors() { return formatErrors; }
    public void setFormatErrors(Integer formatErrors) { this.formatErrors = formatErrors; }
    public Integer getFormatChecked() { return formatChecked; }
    public void setFormatChecked(Integer formatChecked) { this.formatChecked = formatChecked; }
    public Integer getQualityScore() { return qualityScore; }
    public void setQualityScore(Integer qualityScore) { this.qualityScore = qualityScore; }
    public String getQualityGrade() { return qualityGrade; }
    public void setQualityGrade(String qualityGrade) { this.qualityGrade = qualityGrade; }
    public String getQualityLevel() { return qualityLevel; }
    public void setQualityLevel(String qualityLevel) { this.qualityLevel = qualityLevel; }
    public Double getRawWeightedScore() { return rawWeightedScore; }
    public void setRawWeightedScore(Double rawWeightedScore) { this.rawWeightedScore = rawWeightedScore; }
    public String getCalibrationMode() { return calibrationMode; }
    public void setCalibrationMode(String calibrationMode) { this.calibrationMode = calibrationMode; }
    public String getExtractedText() { return extractedText; }
    public void setExtractedText(String extractedText) { this.extractedText = extractedText; }
    public String getSimilarityDetailJson() { return similarityDetailJson; }
    public void setSimilarityDetailJson(String similarityDetailJson) { this.similarityDetailJson = similarityDetailJson; }
    public String getAigcDetailJson() { return aigcDetailJson; }
    public void setAigcDetailJson(String aigcDetailJson) { this.aigcDetailJson = aigcDetailJson; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(LocalDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
}