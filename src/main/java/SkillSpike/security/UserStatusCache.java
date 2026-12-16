package SkillSpike.security;

import SkillSpike.entity.User;
import SkillSpike.repository.UserRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Small in-memory cache of each user's current role. Lets the JWT filter notice deleted users
 * and role changes without hitting the database on every request.
 */
@Component
public class UserStatusCache {

    private final UserRepository users;
    private final Cache<Long, Optional<User.Role>> cache = Caffeine.newBuilder()
            .maximumSize(100_000)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();

    public UserStatusCache(UserRepository users) {
        this.users = users;
    }

    /** Current role, or empty if the user no longer exists. */
    public Optional<User.Role> currentRole(Long userId) {
        return cache.get(userId, id -> users.findById(id).map(User::getRole));
    }

    public void evict(Long userId) {
        cache.invalidate(userId);
    }
}
