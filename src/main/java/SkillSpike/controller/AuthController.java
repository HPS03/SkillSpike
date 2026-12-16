package SkillSpike.controller;

import SkillSpike.dto.AuthDtos.AuthResponse;
import SkillSpike.dto.AuthDtos.LoginRequest;
import SkillSpike.dto.AuthDtos.RegisterRequest;
import SkillSpike.dto.UserDtos.UserResponse;
import SkillSpike.security.CurrentUser;
import SkillSpike.service.AuthService;
import SkillSpike.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return authService.register(req);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @GetMapping("/me")
    public UserResponse me() {
        return UserResponse.from(userService.find(CurrentUser.require().id()));
    }
}
