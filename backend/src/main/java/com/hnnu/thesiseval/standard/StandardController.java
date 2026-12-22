package com.hnnu.thesiseval.standard;

import com.hnnu.thesiseval.auth.AuthContext;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/standards")
public class StandardController {
    private final StandardService standardService;

    public StandardController(StandardService standardService) {
        this.standardService = standardService;
    }

    @GetMapping
    public Map<String, Object> get() {
        AuthContext.get();
        return standardService.get();
    }

    @PutMapping
    public Map<String, Object> save(@RequestBody Map<String, Object> body) {
        AuthContext.requireAdmin();
        return standardService.save(body);
    }

    @PostMapping("/reset")
    public Map<String, Object> reset() {
        AuthContext.requireAdmin();
        return standardService.reset();
    }
}