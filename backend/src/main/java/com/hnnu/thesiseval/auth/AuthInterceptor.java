package com.hnnu.thesiseval.auth;

import com.hnnu.thesiseval.user.UserEntity;
import com.hnnu.thesiseval.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final TokenService tokenService;
    private final UserRepository userRepository;

    public AuthInterceptor(TokenService tokenService, UserRepository userRepository) {
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        String token = extractToken(request);
        TokenService.TokenPayload payload = tokenService.parse(token);
        UserEntity user = userRepository.findById(payload.userId()).orElse(null);
        if (user == null) throw com.hnnu.thesiseval.common.BizException.unauthorized("账号不存在");
        if (Boolean.FALSE.equals(user.getEnabled())) throw com.hnnu.thesiseval.common.BizException.forbidden("账号已被停用，请联系管理员");
        AuthContext.set(new CurrentUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole(),
                user.getUserNo(), user.getCollege(), user.getExtra()));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }

    public static String extractToken(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7).trim();
        }
        String token = request.getParameter("token");
        if (token != null && !token.isBlank()) return token;
        token = request.getParameter("access_token");
        return token;
    }
}