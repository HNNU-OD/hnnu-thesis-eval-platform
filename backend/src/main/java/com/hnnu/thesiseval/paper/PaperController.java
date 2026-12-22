package com.hnnu.thesiseval.paper;

import com.hnnu.thesiseval.auth.AuthContext;
import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.storage.FileStorageService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/papers")
public class PaperController {
    private final PaperService paperService;
    private final PaperMetaExtractor metaExtractor;

    public PaperController(PaperService paperService, PaperMetaExtractor metaExtractor) {
        this.paperService = paperService;
        this.metaExtractor = metaExtractor;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return paperService.list();
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Long id) {
        return paperService.detail(id);
    }

    /**
     * 上传前解析论文封面信息（题目、作者、学号、学院、专业、指导教师），用于表单自动填充。
     * 仅读取临时副本，不创建论文记录、不落库。
     */
    @PostMapping(value = "/parse-meta", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> parseMeta(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) throw BizException.badRequest("请先选择论文文档");
        String ext = FileStorageService.extension(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        if (!List.of("doc", "docx", "pdf").contains(ext)) {
            throw BizException.badRequest("仅支持 .doc / .docx / .pdf 文件");
        }
        Path tmp = null;
        try {
            tmp = Files.createTempFile("thesis-meta-", "." + ext);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            }
            return metaExtractor.extract(tmp);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw BizException.badRequest("解析文档信息失败：" + e.getMessage());
        } finally {
            if (tmp != null) {
                try { Files.deleteIfExists(tmp); } catch (Exception ignored) { }
            }
        }
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "author", required = false) String author,
            @RequestParam(value = "studentNo", required = false) String studentNo,
            @RequestParam(value = "college", required = false) String college,
            @RequestParam(value = "major", required = false) String major,
            @RequestParam(value = "advisor", required = false) String advisor,
            @RequestParam(value = "template", required = false) String template,
            @RequestParam(value = "thesisType", required = false) String thesisType,
            @RequestParam(value = "modules", required = false) String modules) {
        return paperService.create(file, title, author, studentNo, college, major, advisor, template, thesisType, modules);
    }

    @PostMapping("/{id}/evaluate")
    public Map<String, Object> evaluate(@PathVariable Long id) {
        return paperService.startEvaluate(id);
    }

    @PostMapping("/{id}/format-check")
    public Map<String, Object> formatCheck(@PathVariable Long id) {
        return paperService.runFormatCheck(id);
    }

    @GetMapping("/{id}/format-report")
    public Map<String, Object> formatReport(@PathVariable Long id) {
        return paperService.formatReport(id);
    }

    @GetMapping("/{id}/format-reports")
    public List<Map<String, Object>> formatReportHistory(@PathVariable Long id) {
        return paperService.reportHistory(id);
    }

    @GetMapping("/{id}/quality")
    public Map<String, Object> quality(@PathVariable Long id) {
        return paperService.quality(id);
    }

    @GetMapping("/{id}/content-report")
    public Map<String, Object> contentReport(@PathVariable Long id) {
        return paperService.contentReport(id);
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<Resource> file(@PathVariable Long id) {
        PaperEntity paper = paperService.requireVisible(id);
        Path path = paperService.filePath(id);
        String name = paper.getFileName() == null ? "thesis" : paper.getFileName();
        String ext = FileStorageService.extension(name);
        MediaType mediaType = switch (ext) {
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "doc" -> MediaType.parseMediaType("application/msword");
            case "docx" -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
        ContentDisposition disposition = ContentDisposition.inline().filename(name, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(path));
    }
}