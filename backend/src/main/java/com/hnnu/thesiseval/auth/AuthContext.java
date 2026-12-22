package com.hnnu.thesiseval.auth;

import com.hnnu.thesiseval.common.BizException;

public final class AuthContext {
    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private AuthContext() {}

    public static void set(CurrentUser user) {
        HOLDER.set(user);
    }

    public static CurrentUser get() {
        CurrentUser u = HOLDER.get();
        if (u == null) throw BizException.unauthorized("未登录或登录已失效");
        return u;
    }

    public static CurrentUser getOrNull() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static void requireAdmin() {
        if (!get().isAdmin()) throw BizException.forbidden("仅管理人员可执行该操作");
    }

    public static void requireTeacher() {
        CurrentUser u = get();
        if (!u.isTeacher() && !u.isAdmin()) throw BizException.forbidden("仅教师或管理人员可执行该操作");
    }

    public static void requireTeacherWrite() {
        if (!get().isTeacher()) throw BizException.forbidden("仅教师可提交评阅意见");
    }
}