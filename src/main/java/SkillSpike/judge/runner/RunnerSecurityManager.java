package SkillSpike.judge.runner;

import java.security.AllPermission;
import java.security.CodeSource;
import java.security.Permission;
import java.security.PermissionCollection;
import java.security.Permissions;
import java.security.Policy;
import java.security.ProtectionDomain;

/**
 * Standard Java sandbox: the JDK and the runner get every permission (via {@link #install()}'s
 * policy), while user classes only get what {@link UserClassLoader} grants them. Because this uses
 * the normal AccessController rules, JDK code that runs privileged actions on behalf of user code
 * (locale data, charsets, lambdas...) keeps working.
 */
@SuppressWarnings("removal")
public final class RunnerSecurityManager extends SecurityManager {

    /** @throws UnsupportedOperationException on JDKs without SecurityManager support (24+) */
    public static void install() {
        Policy.setPolicy(new TrustedPolicy());
        System.setSecurityManager(new RunnerSecurityManager());
    }

    @Override
    public void checkExit(int status) {
        try {
            super.checkExit(status);
        } catch (SecurityException e) {
            throw new ExitTrappedException();
        }
    }

    @Override
    public void checkPermission(Permission p) {
        if (p instanceof RuntimePermission && ("setSecurityManager".equals(p.getName())
                || "setPolicy".equals(p.getName()))) {
            throw new SecurityException("Not allowed: " + p.getName());
        }
        super.checkPermission(p);
    }

    /** Grants everything to every domain that is not the user's (whose permissions are fixed). */
    static final class TrustedPolicy extends Policy {
        @Override
        public boolean implies(ProtectionDomain domain, Permission permission) {
            return !(domain.getClassLoader() instanceof UserClassLoader);
        }

        @Override
        public PermissionCollection getPermissions(CodeSource codesource) {
            Permissions all = new Permissions();
            all.add(new AllPermission());
            return all;
        }
    }
}
