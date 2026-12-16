package SkillSpike.controller;

import SkillSpike.dto.ProblemDtos.AdminProblem;
import SkillSpike.dto.ProblemDtos.ProblemRequest;
import SkillSpike.dto.ProblemDtos.TestCaseRequest;
import SkillSpike.dto.ProblemDtos.TestCaseResponse;
import SkillSpike.service.ProblemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Admin-only problem and test case management (also protected by the /api/admin/** rule). */
@RestController
@RequestMapping("/api/admin/problems")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminProblemController {

    private final ProblemService problemService;

    @GetMapping("/{id}")
    public AdminProblem get(@PathVariable Long id) {
        return problemService.adminGet(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProblem create(@Valid @RequestBody ProblemRequest req) {
        return problemService.create(req);
    }

    @PutMapping("/{id}")
    public AdminProblem update(@PathVariable Long id, @Valid @RequestBody ProblemRequest req) {
        return problemService.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        problemService.delete(id);
    }

    @PostMapping("/{id}/testcases")
    @ResponseStatus(HttpStatus.CREATED)
    public TestCaseResponse addTest(@PathVariable Long id, @Valid @RequestBody TestCaseRequest req) {
        return problemService.addTest(id, req);
    }

    @PutMapping("/{id}/testcases/{testId}")
    public TestCaseResponse updateTest(@PathVariable Long id, @PathVariable Long testId,
                                       @Valid @RequestBody TestCaseRequest req) {
        return problemService.updateTest(id, testId, req);
    }

    @DeleteMapping("/{id}/testcases/{testId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTest(@PathVariable Long id, @PathVariable Long testId) {
        problemService.deleteTest(id, testId);
    }
}
