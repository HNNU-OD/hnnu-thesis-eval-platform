package com.hnnu.thesiseval.regression;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_calibration_model")
public class CalibrationModelEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime trainedAt = LocalDateTime.now();
    private Integer sampleCount;
    @Column(length = 32)
    private String mode;
    @Lob
    private String featureNamesJson;
    @Lob
    private String coefficientsJson;
    private Double intercept;
    private Double r2;
    private Double mae;
    private Boolean active = false;
    @Column(length = 512)
    private String note;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDateTime getTrainedAt() { return trainedAt; }
    public void setTrainedAt(LocalDateTime trainedAt) { this.trainedAt = trainedAt; }
    public Integer getSampleCount() { return sampleCount; }
    public void setSampleCount(Integer sampleCount) { this.sampleCount = sampleCount; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getFeatureNamesJson() { return featureNamesJson; }
    public void setFeatureNamesJson(String featureNamesJson) { this.featureNamesJson = featureNamesJson; }
    public String getCoefficientsJson() { return coefficientsJson; }
    public void setCoefficientsJson(String coefficientsJson) { this.coefficientsJson = coefficientsJson; }
    public Double getIntercept() { return intercept; }
    public void setIntercept(Double intercept) { this.intercept = intercept; }
    public Double getR2() { return r2; }
    public void setR2(Double r2) { this.r2 = r2; }
    public Double getMae() { return mae; }
    public void setMae(Double mae) { this.mae = mae; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}