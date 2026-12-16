package SkillSpike.service;

import SkillSpike.dto.PageResponse;
import SkillSpike.dto.UserDtos.CreateUserRequest;
import SkillSpike.dto.UserDtos.UpdateUserRequest;
import SkillSpike.dto.UserDtos.UserResponse;
import SkillSpike.entity.User;
import SkillSpike.exception.ApiException;
import SkillSpike.repository.SolvedProblemRepository;
import SkillSpike.repository.SubmissionRepository;
import SkillSpike.repository.UserRepository;
import SkillSpike.security.AuthUser;
import SkillSpike.security.UserStatusCache;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository users;
    private final SubmissionRepository submissions;
    private final SolvedProblemRepository solved;
    private final PasswordEncoder passwordEncoder;
    private final UserStatusCache userStatus;
    private final SkillSpike.repository.RoomRepository rooms;

    @Transactional
    public User create(String username, String email, String rawPassword, User.Role role) {
        String normEmail = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(username)) throw ApiException.conflict("Username is already taken");
        if (users.existsByEmail(normEmail)) throw ApiException.conflict("Email is already registered");
        User u = User.builder()
                .username(username.trim())
                .email(normEmail)
                .password(passwordEncoder.encode(rawPassword)) // always store a BCrypt hash
                .role(role == null ? User.Role.USER : role)
                .build();
        return users.save(u);
    }

    @Transactional
    public UserResponse createByAdmin(CreateUserRequest req) {
        return UserResponse.from(create(req.username(), req.email(), req.password(), req.role()));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(int page, int size) {
        var p = users.findAll(PageRequest.of(page, size, Sort.by("id")));
        return PageResponse.of(p, UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id, AuthUser caller) {
        requireSelfOrAdmin(id, caller);
        return UserResponse.from(find(id));
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest req, AuthUser caller) {
        requireSelfOrAdmin(id, caller);
        User u = find(id);
        if (req.username() != null && !req.username().equals(u.getUsername())) {
            if (users.existsByUsername(req.username())) throw ApiException.conflict("Username is already taken");
            u.setUsername(req.username());
        }
        if (req.email() != null) {
            String email = req.email().trim().toLowerCase(Locale.ROOT);
            if (!email.equals(u.getEmail())) {
                if (users.existsByEmail(email)) throw ApiException.conflict("Email is already registered");
                u.setEmail(email);
            }
        }
        if (req.password() != null) u.setPassword(passwordEncoder.encode(req.password()));
        return UserResponse.from(u);
    }

    @Transactional
    public UserResponse changeRole(Long id, User.Role role, AuthUser caller) {
        if (id.equals(caller.id()) && role != User.Role.ADMIN) {
            throw ApiException.badRequest("You cannot remove your own admin role");
        }
        User u = find(id);
        u.setRole(role);
        userStatus.evict(id);
        return UserResponse.from(u);
    }

    @Transactional
    public void delete(Long id, AuthUser caller) {
        requireSelfOrAdmin(id, caller);
        User u = find(id);
        solved.deleteByUserId(id);
        submissions.deleteByUserId(id);
        rooms.deleteByOwnerId(id);
        users.delete(u);
        userStatus.evict(id);
    }

    public User find(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }

    private static void requireSelfOrAdmin(Long id, AuthUser caller) {
        if (!caller.isAdmin() && !caller.id().equals(id)) {
            throw ApiException.forbidden("You can only access your own account");
        }
    }
}
