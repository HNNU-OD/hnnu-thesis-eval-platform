package com.hnnu.thesiseval.review;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return reviewService.list();
    }

    @GetMapping("/{paperId}")
    public Map<String, Object> get(@PathVariable Long paperId) {
        return reviewService.getByPaper(paperId);
    }

    @PutMapping("/{paperId}")
    public Map<String, Object> save(@PathVariable Long paperId, @RequestBody Map<String, Object> body) {
        return reviewService.save(paperId, body, false);
    }

    /** 确认终评：锁定评阅意见与终评分，并作为回归校准的监督样本 */
    @PostMapping("/{paperId}/finalize")
    public Map<String, Object> finalizeReview(@PathVariable Long paperId, @RequestBody(required = false) Map<String, Object> body) {
        return reviewService.save(paperId, body == null ? Map.of() : body, true);
    }

    /** 管理员重新打开已锁定的评阅 */
    @PostMapping("/{paperId}/reopen")
    public Map<String, Object> reopen(@PathVariable Long paperId) {
        return reviewService.reopen(paperId);
    }
}