package com.hnnu.thesiseval.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.config.AppProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * 轻量 HMAC-SHA256 Token（JWT 风格 header.payload.signature），避免引入额外依赖。
 */
@Service
public class TokenService {
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();
    private final AppProperties props;

    public TokenService(AppProperties props) {
        this.props = props;
    }

    public String createToken(Long userId, String username, String role) {
        long now = System.currentTimeMillis() / 1000;
        long exp = now + props.getTokenExpireHours() * 3600;
        ObjectNode payload = JsonUtils.objectNode();
        payload.put("uid", userId);
        payload.put("uname", username);
        payload.put("role", role);
        payload.put("iat", now);
        payload.put("exp", exp);
        String header = ENC.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String body = ENC.encodeToString(JsonUtils.toJson(payload).getBytes(StandardCharsets.UTF_8));
        String sign = sign(header + "." + body);
        return header + "." + body + "." + sign;
    }

    public TokenPayload parse(String token) {
        if (token == null || token.isBlank()) throw BizException.unauthorized("未登录");
        String[] parts = token.split("\\.");
        if (parts.length != 3) throw BizException.unauthorized("登录凭证格式错误");
        String expected = sign(parts[0] + "." + parts[1]);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw BizException.unauthorized("登录凭证无效，请重新登录");
        }
        try {
            JsonNode node = JsonUtils.mapper().readTree(DEC.decode(parts[1]));
            long exp = node.path("exp").asLong(0);
            if (exp < System.currentTimeMillis() / 1000) throw BizException.unauthorized("登录已过期，请重新登录");
            return new TokenPayload(node.path("uid").asLong(), node.path("uname").asText(), node.path("role").asText());
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw BizException.unauthorized("登录凭证解析失败");
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.getTokenSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return ENC.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Token 签名失败", e);
        }
    }

    public record TokenPayload(Long userId, String username, String role) {}
}