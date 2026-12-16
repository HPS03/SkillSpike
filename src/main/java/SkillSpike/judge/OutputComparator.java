package SkillSpike.judge;

/** Compares outputs ignoring '\r', trailing spaces on each line and trailing blank lines. */
public final class OutputComparator {
    private OutputComparator() {}

    public static String normalize(String s) {
        if (s == null) return "";
        String[] lines = s.replace("\r", "").split("\n", -1);
        StringBuilder sb = new StringBuilder();
        int end = lines.length;
        while (end > 0 && lines[end - 1].strip().isEmpty()) end--;
        for (int i = 0; i < end; i++) {
            if (i > 0) sb.append('\n');
            sb.append(lines[i].stripTrailing());
        }
        return sb.toString();
    }

    public static boolean matches(String expected, String actual) {
        return normalize(expected).equals(normalize(actual));
    }
}
