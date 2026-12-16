package SkillSpike.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "skillspike")
public record AppProperties(Jwt jwt, Cors cors, Judge judge, Admin admin, boolean seedProblems, Collab collab) {

    /** @param internalKey shared secret the collab server uses to save room code */
    public record Collab(String internalKey) {}

    public record Jwt(String secret, long expirationMinutes) {}

    public record Cors(List<String> allowedOrigins) {}

    /**
     * @param maxConcurrent  how many submissions may execute at the same time
     * @param workDir        where temporary compile/run folders are created (blank = system temp)
     * @param javaCommand    java binary used to run user code (blank = same JVM as the server)
     * @param mode           "process" (child JVM on this machine) or "docker" (fresh container per run)
     * @param dockerImage    image used for sandbox containers (needs a Java 21 runtime)
     * @param dockerRuntime  optional container runtime, e.g. "runsc" (gVisor) for kernel-level isolation
     * @param allowUnsandboxedLanguages  process mode only: allow C/C++/Python/JavaScript without Docker.
     *                       Those languages have no in-process sandbox, so only enable this for local development.
     */
    public record Judge(int maxConcurrent, String workDir, String javaCommand, int maxOutputKb,
                        long submitCooldownMs, String mode, String dockerImage, String dockerRuntime,
                        boolean allowUnsandboxedLanguages) {

        public boolean docker() {
            return "docker".equalsIgnoreCase(mode);
        }
    }

    /** When username and password are set, an admin account is created on startup if missing. */
    public record Admin(String username, String email, String password) {}
}
