package SkillSpike.judge.runner;

import java.io.FilePermission;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.security.Permissions;
import java.security.ProtectionDomain;
import java.security.cert.Certificate;
import java.util.PropertyPermission;

/**
 * Loads the user's compiled classes into a protection domain that holds only a few harmless
 * permissions. Its parent is the platform loader, so user code can see the JDK but not the runner.
 */
public final class UserClassLoader extends ClassLoader {

    private final Path root;
    private final ProtectionDomain domain;

    public UserClassLoader(Path root) {
        super("user", ClassLoader.getPlatformClassLoader());
        this.root = root;
        this.domain = new ProtectionDomain(codeSource(root), userPermissions(root));
    }

    private static CodeSource codeSource(Path root) {
        try {
            return new CodeSource(root.toUri().toURL(), (Certificate[]) null);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Everything not listed here (files, network, processes, reflection hacks, exit...) is denied. */
    private static Permissions userPermissions(Path root) {
        Permissions p = new Permissions();
        String javaHome = Path.of(System.getProperty("java.home")).toAbsolutePath().normalize().toString();
        p.add(new FilePermission(javaHome + "/-", "read"));
        p.add(new FilePermission(root.toAbsolutePath().normalize() + "/-", "read"));
        p.add(new FilePermission("/dev/urandom", "read"));
        p.add(new FilePermission("/dev/random", "read"));
        p.add(new PropertyPermission("*", "read"));
        p.add(new RuntimePermission("accessDeclaredMembers"));
        p.add(new RuntimePermission("getStackTrace"));
        p.add(new RuntimePermission("modifyThread"));
        p.setReadOnly();
        return p;
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        Path file = root.resolve(name.replace('.', '/') + ".class");
        try {
            byte[] bytes = Files.readAllBytes(file);
            return defineClass(name, bytes, 0, bytes.length, domain);
        } catch (IOException e) {
            throw new ClassNotFoundException(name);
        }
    }
}
