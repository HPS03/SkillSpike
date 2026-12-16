package SkillSpike.service;

import SkillSpike.dto.AuthDtos.AuthResponse;
import SkillSpike.dto.AuthDtos.LoginRequest;
import SkillSpike.dto.AuthDtos.RegisterRequest;
import SkillSpike.dto.UserDtos.UserResponse;
import SkillSpike.entity.User;
import SkillSpike.exception.ApiException;
import SkillSpike.repository.UserRepository;
import SkillSpike.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    /** Used to keep login timing similar whether or not the user exists. */
    private volatile String dummyHash;

    private final UserRepository users;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        User u = userService.create(req.username(), req.email(), req.password(), User.Role.USER);
        return tokenFor(u);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String id = req.usernameOrEmail().trim();
        User u = (id.contains("@")
                ? users.findByEmail(id.toLowerCase(Locale.ROOT))
                : users.findByUsername(id)).orElse(null);
        if (dummyHash == null) dummyHash = passwordEncoder.encode("timing-equaliser");
        String hash = u == null ? dummyHash : u.getPassword();
        boolean ok = passwordEncoder.matches(req.password(), hash);
        if (u == null || !ok) throw ApiException.unauthorized("Invalid username/email or password");
        return tokenFor(u);
    }

    private AuthResponse tokenFor(User u) {
        var t = jwtService.issue(u);
        return new AuthResponse(t.token(), t.expiresAt(), UserResponse.from(u));
    }
}
