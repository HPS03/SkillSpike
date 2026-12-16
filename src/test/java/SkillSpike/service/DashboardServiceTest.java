package SkillSpike.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardServiceTest {

    static TreeSet<LocalDate> days(String... d) {
        TreeSet<LocalDate> s = new TreeSet<>();
        for (String x : d) s.add(LocalDate.parse(x));
        return s;
    }

    @Test
    void streaks() {
        LocalDate today = LocalDate.parse("2026-10-19");
        assertThat(DashboardService.streaks(days(), today)).containsExactly(0, 0);
        assertThat(DashboardService.streaks(days("2026-10-17", "2026-10-18", "2026-10-19"), today)).containsExactly(3, 3);
        // yesterday still counts as an active streak
        assertThat(DashboardService.streaks(days("2026-10-17", "2026-10-18"), today)).containsExactly(2, 2);
        assertThat(DashboardService.streaks(days("2026-10-01", "2026-10-02", "2026-10-03", "2026-10-04", "2026-10-19"), today))
                .containsExactly(1, 4);
        assertThat(DashboardService.streaks(days("2026-10-10"), today)).containsExactly(0, 1);
    }
}
