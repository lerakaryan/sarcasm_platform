package ru.rvp.sarcasm.core.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ru.rvp.sarcasm.core.domain.Role;
import ru.rvp.sarcasm.core.domain.User;
import ru.rvp.sarcasm.core.repository.UserRepository;
import ru.rvp.sarcasm.core.service.RateLimiterService;
import ru.rvp.sarcasm.core.service.TokenService;

/** Публичная точка: регистрация и пароль только у ADMIN, асессор вводит только email. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final int RATE_LIMIT = 10;
    private static final long RATE_WINDOW_SECONDS = 60;

    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final RateLimiterService rateLimiter;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserRepository userRepository,
                          TokenService tokenService,
                          RateLimiterService rateLimiter,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
        this.passwordEncoder = passwordEncoder;
    }

    public record AssessorTokenRequest(@Email @NotBlank String email) {
    }

    public record AdminLoginRequest(@Email @NotBlank String email, @NotBlank String password) {
    }

    public record TokenResponse(String token, String role, boolean onboarded, boolean trusted) {
    }

    @PostMapping("/assessor-token")
    public TokenResponse assessorToken(@Valid @RequestBody AssessorTokenRequest request,
                                       HttpServletRequest http) {
        String ip = clientIp(http);
        if (!rateLimiter.tryAcquire("assessor-token", ip, RATE_LIMIT, RATE_WINDOW_SECONDS)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Слишком много запросов, попробуйте через минуту");
        }

        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseGet(() -> userRepository.save(new User(email, Role.ASSESSOR)));

        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Для этой почты требуется вход администратора");
        }

        return new TokenResponse(tokenService.issue(user), user.getRole().name(),
                user.isOnboarded(), user.isTrusted());
    }

    @PostMapping("/admin/login")
    public TokenResponse adminLogin(@Valid @RequestBody AdminLoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim().toLowerCase())
                .filter(u -> u.getRole() == Role.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверная почта или пароль"));

        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверная почта или пароль");
        }

        return new TokenResponse(tokenService.issue(user), user.getRole().name(), true, true);
    }

    /** Создание первого администратора. TODO: закрыть после первичной настройки стенда. */
    @PostMapping("/admin/register")
    public ResponseEntity<TokenResponse> adminRegister(@Valid @RequestBody AdminLoginRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Пользователь уже существует");
        }
        User admin = new User(email, Role.ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(request.password()));
        admin.setTrusted(true);
        admin.setOnboarded(true);
        userRepository.save(admin);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new TokenResponse(tokenService.issue(admin), Role.ADMIN.name(), true, true));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
