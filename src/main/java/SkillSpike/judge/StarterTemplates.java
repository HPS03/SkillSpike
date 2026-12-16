package SkillSpike.judge;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Default "read stdin, print to stdout" templates, used when a problem has no starter for a language. */
public final class StarterTemplates {
    private StarterTemplates() {}

    private static final Map<Language, String> DEFAULTS = new EnumMap<>(Language.class);

    static {
        DEFAULTS.put(Language.JAVA, """
                import java.util.*;
                import java.io.*;

                public class Main {
                    public static void main(String[] args) throws IOException {
                        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
                        // Read input from stdin and print the answer to stdout
                    }
                }
                """);
        DEFAULTS.put(Language.CPP, """
                #include <bits/stdc++.h>
                using namespace std;

                int main() {
                    ios::sync_with_stdio(false);
                    cin.tie(nullptr);
                    // Read input from stdin and print the answer to stdout

                    return 0;
                }
                """);
        DEFAULTS.put(Language.C, """
                #include <stdio.h>
                #include <stdlib.h>
                #include <string.h>

                int main(void) {
                    // Read input from stdin and print the answer to stdout

                    return 0;
                }
                """);
        DEFAULTS.put(Language.PYTHON, """
                import sys

                def main():
                    data = sys.stdin.read().split()
                    # Read input from stdin and print the answer to stdout

                main()
                """);
        DEFAULTS.put(Language.JAVASCRIPT, """
                const lines = require('fs').readFileSync(0, 'utf8').split('\\n');
                // Read input from stdin and print the answer to stdout (console.log)

                """);
    }

    public static String forLanguage(Language l) {
        return DEFAULTS.get(l);
    }

    /** Starters for every language: the problem's own ones where present, otherwise the defaults. */
    public static Map<String, String> all(String javaStarter, Map<String, String> custom) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Language l : Language.values()) {
            String s = custom == null ? null : custom.get(l.id());
            if ((s == null || s.isBlank()) && l == Language.JAVA) s = javaStarter;
            out.put(l.id(), s == null || s.isBlank() ? DEFAULTS.get(l) : s);
        }
        return out;
    }
}
