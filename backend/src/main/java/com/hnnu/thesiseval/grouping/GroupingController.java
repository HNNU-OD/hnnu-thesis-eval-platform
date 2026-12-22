package com.hnnu.thesiseval.grouping;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class GroupingController {
    private final GroupingService groupingService;

    public GroupingController(GroupingService groupingService) {
        this.groupingService = groupingService;
    }

    @GetMapping({"/api/papers/grouping", "/api/grouping"})
    public Map<String, Object> grouping(@RequestParam(required = false) String major,
                                       @RequestParam(required = false) String thesisType,
                                       @RequestParam(required = false) String template) {
        return groupingService.grouping(major, thesisType, template);
    }
}