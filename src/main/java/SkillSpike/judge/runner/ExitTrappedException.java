package SkillSpike.judge.runner;

/** Thrown instead of exiting the JVM when user code calls System.exit(). */
public final class ExitTrappedException extends SecurityException {
    public ExitTrappedException() {
        super("System.exit() is not allowed");
    }
}
