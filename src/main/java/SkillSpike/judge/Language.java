package SkillSpike.judge;

import SkillSpike.exception.ApiException;

import java.util.Arrays;
import java.util.Locale;

/** Supported submission languages. */
public enum Language {
    JAVA("java", "Java 21", "java", 1.0),
    CPP("cpp", "C++17", "cpp", 1.0),
    C("c", "C17", "c", 1.0),
    PYTHON("python", "Python 3", "py", 3.0),
    JAVASCRIPT("javascript", "JavaScript (Node.js)", "js", 1.5);

    private final String id;
    private final String label;
    private final String extension;
    /** Slower languages get proportionally more time, like LeetCode/HackerRank. */
    private final double timeFactor;

    Language(String id, String label, String extension, double timeFactor) {
        this.id = id;
        this.label = label;
        this.extension = extension;
        this.timeFactor = timeFactor;
    }

    public String id() { return id; }
    public String label() { return label; }
    public String extension() { return extension; }

    public int scaleTime(int baseMs) {
        return (int) Math.round(baseMs * timeFactor);
    }

    /** Accepts ids and common aliases ("c++", "py", "js", "node"); blank means Java. */
    public static Language parse(String value) {
        if (value == null || value.isBlank()) return JAVA;
        String v = value.trim().toLowerCase(Locale.ROOT);
        return switch (v) {
            case "c++", "cpp17", "cc" -> CPP;
            case "py", "python3" -> PYTHON;
            case "js", "node", "nodejs" -> JAVASCRIPT;
            default -> Arrays.stream(values()).filter(l -> l.id.equals(v)).findFirst()
                    .orElseThrow(() -> ApiException.badRequest("Unsupported language: " + value
                            + ". Use one of: java, cpp, c, python, javascript"));
        };
    }
}
