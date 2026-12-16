package SkillSpike.config;

import SkillSpike.dto.ProblemDtos.ProblemRequest;
import SkillSpike.entity.User;
import SkillSpike.repository.ProblemRepository;
import SkillSpike.repository.UserRepository;
import SkillSpike.service.ProblemService;
import SkillSpike.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.util.List;

/** Creates the optional admin account and loads the built-in problems on first start. */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {

    private final AppProperties props;
    private final UserRepository users;
    private final UserService userService;
    private final ProblemRepository problems;
    private final ProblemService problemService;
    private final ObjectMapper mapper;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        seedAdmin();
        if (props.seedProblems() && problems.count() == 0) seedProblems();
    }

    private void seedAdmin() {
        var a = props.admin();
        if (a == null || a.username() == null || a.username().isBlank() || a.password() == null || a.password().isBlank()) {
            return;
        }
        if (users.existsByUsername(a.username())) return;
        String email = (a.email() == null || a.email().isBlank()) ? a.username() + "@skillspike.local" : a.email();
        userService.create(a.username(), email, a.password(), User.Role.ADMIN);
        log.info("Created admin account '{}'", a.username());
    }

    private void seedProblems() throws Exception {
        try (InputStream in = new ClassPathResource("seed/problems.json").getInputStream()) {
            List<ProblemRequest> list = mapper.readValue(in, new TypeReference<>() {});
            for (ProblemRequest p : list) problemService.create(p);
            log.info("Loaded {} practice problems", list.size());
        }
    }
}
