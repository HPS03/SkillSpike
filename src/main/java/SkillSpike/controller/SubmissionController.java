package SkillSpike.controller;

import SkillSpike.dto.DashboardDtos.Dashboard;
import SkillSpike.dto.PageResponse;
import SkillSpike.dto.SubmissionDtos.SubmissionDetail;
import SkillSpike.dto.SubmissionDtos.SubmissionSummary;
import SkillSpike.security.CurrentUser;
import SkillSpike.service.DashboardService;
import SkillSpike.service.SubmissionService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Validated
public class SubmissionController {

    private final SubmissionService submissionService;
    private final DashboardService dashboardService;

    @GetMapping("/submissions/me")
    public PageResponse<SubmissionSummary> mine(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return submissionService.mine(CurrentUser.require(), null, page, size);
    }

    @GetMapping("/submissions/{id}")
    public SubmissionDetail get(@PathVariable Long id) {
        return submissionService.get(id, CurrentUser.require());
    }

    @GetMapping("/dashboard/me")
    public Dashboard dashboard() {
        return dashboardService.forUser(CurrentUser.require());
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
