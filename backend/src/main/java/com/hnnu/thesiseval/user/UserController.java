package com.hnnu.thesiseval.user;

import com.hnnu.thesiseval.auth.AuthContext;
import com.hnnu.thesiseval.common.BizException;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    public static final Map<String, String> ROLE_NAMES = Map.of("student", "学生", "teacher", "教师", "admin", "管理人员");

    private final UserRepository userRepository;

    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public static Map<String, Object> toDto(UserEntity u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("realName", u.getRealName());
        m.put("role", u.getRole());
        m.put("roleName", ROLE_NAMES.getOrDefault(u.getRole(), u.getRole()));
        m.put("userNo", u.getUserNo());
        m.put("college", u.getCollege());
        m.put("extra", u.getExtra());
        m.put("enabled", !Boolean.FALSE.equals(u.getEnabled()));
        return m;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        AuthContext.requireAdmin();
        return userRepository.findAllByOrderByIdAsc().stream().map(UserController::toDto).toList();
    }

    @PutMapping("/{id}/enabled")
    public Map<String, Object> setEnabled(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        AuthContext.requireAdmin();
        UserEntity user = userRepository.findById(id).orElseThrow(() -> BizException.notFound("账号不存在"));
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        if (!enabled && user.getId().equals(AuthContext.get().id())) {
            throw BizException.badRequest("不能停用当前登录的管理员账号");
        }
        user.setEnabled(enabled);
        userRepository.save(user);
        return toDto(user);
    }
}