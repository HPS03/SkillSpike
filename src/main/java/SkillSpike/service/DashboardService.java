package SkillSpike.service;

import SkillSpike.dto.DashboardDtos.Dashboard;
import SkillSpike.dto.DashboardDtos.Progress;
import SkillSpike.entity.Problem;
import SkillSpike.entity.Submission;
import SkillSpike.repository.ProblemRepository;
import SkillSpike.repository.SolvedProblemRepository;
import SkillSpike.repository.SubmissionRepository;
import SkillSpike.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ProblemRepository problems;
    private final SubmissionRepository submissions;
    private final SolvedProblemRepository solved;

    @Transactional(readOnly = true)
    public Dashboard forUser(AuthUser user) {
        long totalSubs = submissions.countByUserId(user.id());
        long accepted = submissions.countByUserIdAndStatus(user.id(), Submission.Status.ACCEPTED);

        Map<String, Long> totalByDiff = toMap(problems.countByDifficulty());
        Map<String, Long> solvedByDiff = toMap(solved.countByDifficulty(user.id()));
        List<Progress> byDifficulty = new ArrayList<>();
        for (Problem.Difficulty d : Problem.Difficulty.values()) {
            byDifficulty.add(new Progress(d.name(), solvedByDiff.getOrDefault(d.name(), 0L),
                    totalByDiff.getOrDefault(d.name(), 0L)));
        }

        Map<String, Long> totalByCat = new TreeMap<>(toMap(problems.countByCategory()));
        Map<String, Long> solvedByCat = toMap(solved.countByCategory(user.id()));
        List<Progress> byCategory = totalByCat.entrySet().stream()
                .map(e -> new Progress(e.getKey(), solvedByCat.getOrDefault(e.getKey(), 0L), e.getValue()))
                .toList();

        Instant since = Instant.now().minus(366, ChronoUnit.DAYS);
        Map<LocalDate, Long> activity = new TreeMap<>();
        for (Instant t : submissions.findSubmissionTimesSince(user.id(), since)) {
            activity.merge(LocalDate.ofInstant(t, ZoneOffset.UTC), 1L, Long::sum);
        }
        int[] streaks = streaks(new TreeSet<>(activity.keySet()), LocalDate.now(ZoneOffset.UTC));

        long totalProblems = totalByDiff.values().stream().mapToLong(Long::longValue).sum();
        return new Dashboard(user.username(), solved.countByUserId(user.id()), totalProblems, totalSubs, accepted,
                totalSubs == 0 ? 0 : Math.round(accepted * 1000.0 / totalSubs) / 10.0,
                byDifficulty, byCategory, streaks[0], streaks[1], activity,
                submissions.findSummariesByUser(user.id(), PageRequest.of(0, 10)).getContent());
    }

    /** @return {current streak, longest streak} in days. A streak still counts if the last active day was yesterday. */
    static int[] streaks(TreeSet<LocalDate> days, LocalDate today) {
        int longest = 0, run = 0;
        LocalDate prev = null;
        for (LocalDate d : days) {
            run = (prev != null && prev.plusDays(1).equals(d)) ? run + 1 : 1;
            longest = Math.max(longest, run);
            prev = d;
        }
        int current = 0;
        LocalDate cursor = days.contains(today) ? today : today.minusDays(1);
        while (days.contains(cursor)) {
            current++;
            cursor = cursor.minusDays(1);
        }
        return new int[]{current, longest};
    }

    private static Map<String, Long> toMap(List<Object[]> rows) {
        Map<String, Long> m = new HashMap<>();
        for (Object[] r : rows) m.put(String.valueOf(r[0]), ((Number) r[1]).longValue());
        return m;
    }
}
