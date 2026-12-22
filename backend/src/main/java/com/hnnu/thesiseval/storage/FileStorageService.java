package com.hnnu.thesiseval.storage;

import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.config.AppProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {
    private static final Set<String> ALLOWED = Set.of("docx", "doc", "pdf");
    private final AppProperties props;

    public FileStorageService(AppProperties props) {
        this.props = props;
    }

    public Path uploadRoot() {
        Path root = Paths.get(props.getUploadDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建上传目录：" + root, e);
        }
        return root;
    }

    public static String extension(String fileName) {
        if (fileName == null) return "";
        int idx = fileName.lastIndexOf('.');
        if (idx < 0) return "";
        return fileName.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    public String validateAndStore(MultipartFile file, String originalName) {
        if (file == null || file.isEmpty()) throw BizException.badRequest("请上传论文文件");
        if (file.getSize() > 50L * 1024 * 1024) throw BizException.badRequest("文件不能超过 50MB");
        String ext = extension(originalName);
        if (!ALLOWED.contains(ext)) {
            throw BizException.badRequest("仅支持 .doc / .docx / .pdf 文件，当前文件类型不支持：" + (ext.isEmpty() ? "未知" : ext));
        }
        String stored = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = uploadRoot().resolve(stored).normalize();
        if (!target.startsWith(uploadRoot())) throw BizException.badRequest("文件名不合法");
        try {
            file.transferTo(target.toFile());
            return stored;
        } catch (IOException e) {
            throw new IllegalStateException("文件保存失败：" + e.getMessage(), e);
        }
    }

    public Path resolve(String storedName) {
        if (storedName == null || storedName.isBlank()) throw BizException.notFound("文件不存在");
        Path root = uploadRoot();
        Path p = root.resolve(storedName).normalize();
        if (!p.startsWith(root) || !Files.exists(p)) throw BizException.notFound("文件不存在或已被移除");
        return p;
    }

    public String sha256(Path path) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(path)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (Exception e) {
            return "";
        }
    }
}