package com.hnnu.thesiseval.regression;

import com.hnnu.thesiseval.auth.AuthContext;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/model")
public class RegressionController {
    private final RegressionService regressionService;

    public RegressionController(RegressionService regressionService) {
        this.regressionService = regressionService;
    }

    @GetMapping("/calibration")
    public Map<String, Object> active() {
        AuthContext.requireTeacher();
        return regressionService.activeModelView();
    }

    @GetMapping("/calibration/history")
    public Object history() {
        AuthContext.requireTeacher();
        return regressionService.history();
    }

    @PostMapping("/calibrate")
    public Map<String, Object> train(@RequestBody(required = false) Map<String, Object> body) {
        AuthContext.requireTeacher();
        Integer min = null;
        if (body != null && body.get("minSamples") instanceof Number n) min = n.intValue();
        return regressionService.train(min);
    }
}