package SkillSpike.judge;

import SkillSpike.config.AppProperties;
import SkillSpike.entity.Submission.Status;
import SkillSpike.judge.JudgeModels.JudgeResult;
import SkillSpike.judge.JudgeModels.JudgeTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Same scenarios for every non-Java language (Java has its own, more detailed CodeJudgeTest). */
class MultiLanguageJudgeTest {

    static CodeJudge judge;

    @BeforeAll
    static void setUp() throws Exception {
        judge = new CodeJudge(new AppProperties(null, null, new AppProperties.Judge(4, "", "", 1024, 0,
                CodeJudgeTest.mode(), CodeJudgeTest.dockerImage(), "", true), null, false, null));
        judge.init();
    }

    static final List<JudgeTest> SUM_TESTS = List.of(new JudgeTest("1 2\n", "3", true),
            new JudgeTest("10 -4\n", "6\n", false), new JudgeTest("1000000000 1000000000", "2000000000", false));

    static final Map<Language, String> SUM = Map.of(
            Language.PYTHON, "a, b = map(int, input().split())\nprint(a + b)\n",
            Language.CPP, "#include <bits/stdc++.h>\nint main(){ long long a,b; std::cin>>a>>b; std::cout<<a+b<<\"\\n\"; }\n",
            Language.C, "#include <stdio.h>\nint main(void){ long long a,b; scanf(\"%lld %lld\",&a,&b); printf(\"%lld\\n\",a+b); return 0; }\n",
            Language.JAVASCRIPT, "const [a, b] = require('fs').readFileSync(0, 'utf8').trim().split(/\\s+/).map(Number);\nconsole.log(a + b);\n");

    static final Map<Language, String> WRONG = Map.of(
            Language.PYTHON, "a, b = map(int, input().split())\nprint(a - b)\n",
            Language.CPP, "#include <iostream>\nint main(){ long long a,b; std::cin>>a>>b; std::cout<<a-b; }\n",
            Language.C, "#include <stdio.h>\nint main(void){ long long a,b; scanf(\"%lld %lld\",&a,&b); printf(\"%lld\",a-b); return 0; }\n",
            Language.JAVASCRIPT, "const [a, b] = require('fs').readFileSync(0, 'utf8').trim().split(/\\s+/).map(Number);\nconsole.log(a - b);\n");

    static final Map<Language, String> SYNTAX = Map.of(
            Language.PYTHON, "def f(:\n  pass\n",
            Language.CPP, "int main() { return 0 }\n",
            Language.C, "int main(void) { int x = ; }\n",
            Language.JAVASCRIPT, "function ( {\n");

    static final Map<Language, String> CRASH = Map.of(
            Language.PYTHON, "x = [1]\nprint(x[5])\n",
            Language.CPP, "#include <stdexcept>\nint main(){ throw std::runtime_error(\"boom\"); }\n",
            Language.C, "#include <stdlib.h>\nint main(void){ abort(); }\n",
            Language.JAVASCRIPT, "null.x;\n");

    static final Map<Language, String> LOOP = Map.of(
            Language.PYTHON, "while True:\n    pass\n",
            Language.CPP, "int main(){ volatile long x=0; while(true) x++; }\n",
            Language.C, "int main(void){ volatile long x=0; for(;;) x++; }\n",
            Language.JAVASCRIPT, "while (true) {}\n");

    static final Map<Language, String> MEMORY = Map.of(
            Language.PYTHON, "x = []\nwhile True:\n    x.append(bytearray(10_000_000))\n",
            Language.CPP, "#include <vector>\n#include <cstring>\nint main(){ std::vector<char*> v; while(true){ char* p = new char[10000000]; memset(p, 1, 10000000); v.push_back(p);} }\n",
            Language.C, "#include <stdlib.h>\n#include <string.h>\nint main(void){ for(;;){ char* p = malloc(10000000); if(!p) return 3; memset(p, 1, 10000000);} }\n",
            Language.JAVASCRIPT, "const a = []; while (true) a.push(new Array(1e6).fill(1.5));\n");

    static final Map<Language, String> SPAM = Map.of(
            Language.PYTHON, "import sys\nwhile True:\n    sys.stdout.write('x' * 100000)\n",
            Language.CPP, "#include <cstdio>\nint main(){ for(;;) fputs(\"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx\", stdout); }\n",
            Language.C, "#include <stdio.h>\nint main(void){ for(;;) fputs(\"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx\", stdout); }\n",
            Language.JAVASCRIPT, "const s = 'x'.repeat(100000); for (;;) process.stdout.write(s);\n");

    JudgeResult run(Language l, String code) {
        return judge.judge(l, code, SUM_TESTS, 1000, 128, true);
    }

    @ParameterizedTest
    @EnumSource(value = Language.class, names = "JAVA", mode = EnumSource.Mode.EXCLUDE)
    void acceptedAndWrongAnswer(Language l) {
        JudgeResult ok = run(l, SUM.get(l));
        assertThat(ok.status()).as(l + " " + ok.compileError() + " " + ok.cases()).isEqualTo(Status.ACCEPTED);
        assertThat(ok.passed()).isEqualTo(3);

        JudgeResult wa = run(l, WRONG.get(l));
        assertThat(wa.status()).isEqualTo(Status.WRONG_ANSWER);
        assertThat(wa.cases()).hasSize(1); // stops at the first failing test
        assertThat(wa.cases().get(0).output().trim()).isEqualTo("-1");
    }

    @ParameterizedTest
    @EnumSource(value = Language.class, names = "JAVA", mode = EnumSource.Mode.EXCLUDE)
    void compileErrorsAndCrashes(Language l) {
        JudgeResult ce = run(l, SYNTAX.get(l));
        assertThat(ce.status()).as(l.toString()).isEqualTo(Status.COMPILATION_ERROR);
        assertThat(ce.compileError()).isNotBlank().doesNotContain("/tmp/").doesNotContain("/sandbox/");

        JudgeResult re = run(l, CRASH.get(l));
        assertThat(re.status()).as(l + " " + re.cases()).isEqualTo(Status.RUNTIME_ERROR);
        assertThat(re.cases().get(0).error()).isNotBlank();
    }

    @ParameterizedTest
    @EnumSource(value = Language.class, names = "JAVA", mode = EnumSource.Mode.EXCLUDE)
    void limitsAreEnforced(Language l) {
        JudgeResult tle = run(l, LOOP.get(l));
        assertThat(tle.status()).as(l + " " + tle.cases()).isEqualTo(Status.TIME_LIMIT_EXCEEDED);

        JudgeResult mle = run(l, MEMORY.get(l));
        assertThat(mle.status()).as(l + " " + mle.cases()).isEqualTo(Status.MEMORY_LIMIT_EXCEEDED);

        JudgeResult ole = run(l, SPAM.get(l));
        assertThat(ole.status()).as(l + " " + ole.cases()).isIn(Status.RUNTIME_ERROR, Status.TIME_LIMIT_EXCEEDED);
        if (ole.status() == Status.RUNTIME_ERROR) assertThat(ole.cases().get(0).error()).contains("Output limit");
    }

    @ParameterizedTest
    @EnumSource(value = Language.class, names = "JAVA", mode = EnumSource.Mode.EXCLUDE)
    void customInputRunWithoutExpectedOutput(Language l) {
        JudgeResult r = judge.judge(l, SUM.get(l), List.of(new JudgeTest("20 22", null, false)), 1000, 128, false);
        assertThat(r.status()).isEqualTo(Status.ACCEPTED);
        assertThat(r.cases().get(0).output().trim()).isEqualTo("42");
    }

    @org.junit.jupiter.api.Test
    void slowerLanguagesGetMoreTime() {
        assertThat(Language.PYTHON.scaleTime(1000)).isEqualTo(3000);
        assertThat(Language.CPP.scaleTime(1000)).isEqualTo(1000);
        assertThat(Language.parse("c++")).isEqualTo(Language.CPP);
        assertThat(Language.parse("py")).isEqualTo(Language.PYTHON);
        assertThat(Language.parse(null)).isEqualTo(Language.JAVA);
    }
}
