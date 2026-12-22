package com.hnnu.thesiseval.auth;

import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.user.UserController;
import com.hnnu.thesiseval.user.UserEntity;
import com.hnnu.thesiseval.user.UserRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthController(UserRepository userRepository, TokenService tokenService) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", "UP");
        m.put("service", "hnnu-thesis-eval-backend");
        return m;
    }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@RequestBody LoginRequest req) {
        if (req == null || req.username() == null || req.username().isBlank()) throw BizException.badRequest("请输入账号");
        if (req.password() == null || req.password().isBlank()) throw BizException.badRequest("请输入密码");
        if (req.role() == null || !UserController.ROLE_NAMES.containsKey(req.role())) throw BizException.badRequest("请选择登录角色");
        UserEntity user = userRepository.findByUsername(req.username().trim())
                .orElseThrow(() -> BizException.unauthorized("账号或密码错误"));
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            throw BizException.unauthorized("账号或密码错误");
        }
        if (!user.getRole().equals(req.role())) {
            throw BizException.forbidden("所选角色与账号身份不符，该账号属于「" + UserController.ROLE_NAMES.get(user.getRole()) + "」");
        }
        if (Boolean.FALSE.equals(user.getEnabled())) {
            throw BizException.forbidden("账号已被停用，请联系管理员");
        }
        String token = tokenService.createToken(user.getId(), user.getUsername(), user.getRole());
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("user", UserController.toDto(user));
        res.put("token", token);
        return res;
    }

    @GetMapping("/auth/me")
    public Map<String, Object> me() {
        CurrentUser cu = AuthContext.get();
        UserEntity user = userRepository.findById(cu.id()).orElseThrow(() -> BizException.unauthorized("账号不存在"));
        return UserController.toDto(user);
    }

    public record LoginRequest(String username, String password, String role) {}
}