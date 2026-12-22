package com.hnnu.thesiseval.user;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "t_user", indexes = {
        @Index(name = "idx_user_username", columnList = "username", unique = true)
})
public class UserEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 64)
    private String realName;

    /** student / teacher / admin */
    @Column(nullable = false, length = 20)
    private String role;

    @Column(length = 64)
    private String userNo;

    @Column(length = 128)
    private String college;

    @Column(length = 128)
    private String extra;

    @Column(nullable = false)
    private Boolean enabled = true;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getUserNo() { return userNo; }
    public void setUserNo(String userNo) { this.userNo = userNo; }
    public String getCollege() { return college; }
    public void setCollege(String college) { this.college = college; }
    public String getExtra() { return extra; }
    public void setExtra(String extra) { this.extra = extra; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}