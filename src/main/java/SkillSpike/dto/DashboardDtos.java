package SkillSpike.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class DashboardDtos {
    private DashboardDtos() {}

    public record Progress(String name, long solved, long total) {}

    public record Dashboard(
            String username,
            long solvedCount,
            long totalProblems,
            long totalSubmissions,
            long acceptedSubmissions,
            double acceptanceRate,
            List<Progress> byDifficulty,
            List<Progress> byCategory,
            int currentStreak,
            int longestStreak,
            /** Submission counts per day for the last year (only days with activity). */
            Map<LocalDate, Long> activity,
            List<SubmissionDtos.SubmissionSummary> recentSubmissions) {}
}
