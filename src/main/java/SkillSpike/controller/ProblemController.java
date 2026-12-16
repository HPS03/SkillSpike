package SkillSpike.controller;

import SkillSpike.dto.PageResponse;
import SkillSpike.dto.ProblemDtos.ProblemDetail;
import SkillSpike.dto.ProblemDtos.ProblemListItem;
import SkillSpike.dto.SubmissionDtos.CodeRequest;
import SkillSpike.dto.SubmissionDtos.RunResponse;
import SkillSpike.dto.SubmissionDtos.SubmissionDetail;
import SkillSpike.dto.SubmissionDtos.SubmissionSummary;
import SkillSpike.entity.Problem;
import SkillSpike.security.CurrentUser;
import SkillSpike.service.ProblemService;
import SkillSpike.service.SubmissionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
@Validated
public class ProblemController {

    private final ProblemService problemService;
    private final SubmissionService submissionService;

    @GetMapping
    public PageResponse<ProblemListItem> list(@RequestParam(required = false) Problem.Difficulty difficulty,
                                              @RequestParam(required = false) String category,
                                              @RequestParam(required = false) String search,
                                              @RequestParam(defaultValue = "0") @Min(0) int page,
                                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return problemService.list(difficulty, category, search, page, size, CurrentUser.get().orElse(null));
    }

    @GetMapping("/categories")
    public ResponseEntity<List<String>> categories() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(problemService.categories());
    }

    @GetMapping("/{slugOrId}")
    public ProblemDetail get(@PathVariable String slugOrId) {
        return problemService.detail(slugOrId, CurrentUser.get().orElse(null));
    }

    @PostMapping("/{id}/run")
    public RunResponse run(@PathVariable Long id, @Valid @RequestBody CodeRequest req) {
        return submissionService.run(id, req, CurrentUser.require());
    }

    @PostMapping("/{id}/submit")
    public SubmissionDetail submit(@PathVariable Long id, @Valid @RequestBody CodeRequest req) {
        return submissionService.submit(id, req, CurrentUser.require());
    }

    @GetMapping("/{id}/submissions")
    public PageResponse<SubmissionSummary> mySubmissions(@PathVariable Long id,
                                                         @RequestParam(defaultValue = "0") @Min(0) int page,
                                                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return submissionService.mine(CurrentUser.require(), id, page, size);
    }
}
