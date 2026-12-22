package com.hnnu.thesiseval.annotation;

import com.hnnu.thesiseval.auth.AuthContext;
import com.hnnu.thesiseval.auth.CurrentUser;
import com.hnnu.thesiseval.common.BizException;
import com.hnnu.thesiseval.common.JsonUtils;
import com.hnnu.thesiseval.paper.PaperService;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/papers/{paperId}/annotations")
public class AnnotationController {
    private final AnnotationRepository repo;
    private final PaperService paperService;

    public AnnotationController(AnnotationRepository repo, PaperService paperService) {
        this.repo = repo;
        this.paperService = paperService;
    }

    @GetMapping
    public List<Map<String, Object>> get(@PathVariable Long paperId) {
        CurrentUser cu = AuthContext.get();
        paperService.requireVisible(paperId);
        if (cu.isStudent()) {
            // 学生端只做形式审查：教师批注由教师在评阅环节查看，学生端返回空列表
            return new ArrayList<>();
        }
        return repo.findByPaperId(paperId)
                .map(a -> {
                    List<Map<String, Object>> list = JsonUtils.fromJson(a.getAnnotationsJson(), List.class);
                    return list == null ? new ArrayList<Map<String, Object>>() : list;
                })
                .orElseGet(ArrayList::new);
    }

    @PutMapping
    public List<Map<String, Object>> save(@PathVariable Long paperId, @RequestBody JsonNode body) {
        AuthContext.requireTeacher();
        if (!body.isArray()) throw BizException.badRequest("批注数据必须为数组");
        if (body.size() > 2000) throw BizException.badRequest("批注数量过多（上限 2000 条）");
        paperService.requireVisible(paperId);
        AnnotationEntity entity = repo.findByPaperId(paperId).orElseGet(() -> {
            AnnotationEntity a = new AnnotationEntity();
            a.setPaperId(paperId);
            return a;
        });
        entity.setAnnotationsJson(JsonUtils.toJson(body));
        entity.setUpdatedBy(AuthContext.get().id());
        entity.setUpdatedAt(LocalDateTime.now());
        repo.save(entity);
        List<Map<String, Object>> list = JsonUtils.fromJson(entity.getAnnotationsJson(), List.class);
        return list == null ? new ArrayList<>() : list;
    }
}