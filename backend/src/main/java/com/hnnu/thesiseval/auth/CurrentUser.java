package com.hnnu.thesiseval.auth;

public record CurrentUser(Long id, String username, String realName, String role, String userNo, String college, String extra) {
    public boolean isStudent() {
        return "student".equals(role);
    }

    public boolean isTeacher() {
        return "teacher".equals(role);
    }

    public boolean isAdmin() {
        return "admin".equals(role);
    }
}