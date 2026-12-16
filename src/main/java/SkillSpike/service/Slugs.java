package SkillSpike.service;

import java.text.Normalizer;
import java.util.Locale;

final class Slugs {
    private Slugs() {}

    static String of(String title) {
        String s = Normalizer.normalize(title, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        s = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return s.isEmpty() ? "problem" : s;
    }
}
