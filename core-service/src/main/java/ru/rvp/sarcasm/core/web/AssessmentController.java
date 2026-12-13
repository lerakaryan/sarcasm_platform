package ru.rvp.sarcasm.core.web;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ru.rvp.sarcasm.core.domain.User;
import ru.rvp.sarcasm.core.dto.SessionItem;
import ru.rvp.sarcasm.core.repository.UserRepository;
import ru.rvp.sarcasm.core.service.AssessmentService;
import ru.rvp.sarcasm.core.service.SessionService;

@RestController
@RequestMapping("/api/assessment")
public class AssessmentController {

    private final SessionService sessionService;
    private final AssessmentService assessmentService;
    private final UserRepository userRepository;

    public AssessmentController(SessionService sessionService,
                                AssessmentService assessmentService,
                                UserRepository userRepository) {
        this.sessionService = sessionService;
        this.assessmentService = assessmentService;
        this.userRepository = userRepository;
    }

    public record AnnotationRequest(
            @NotNull Long fragmentId,
            @NotNull Boolean sarcasm,
            @Min(1) @Max(5) Integer confidence) {
    }

    @GetMapping("/session")
    public List<SessionItem> session(@AuthenticationPrincipal Jwt jwt,
                                     @RequestParam(defaultValue = "10") @Min(10) @Max(20) int size) {
        return sessionService.buildSession(currentUser(jwt), size);
    }

    @PostMapping("/annotations")
    public ResponseEntity<AssessmentService.Result> submit(@AuthenticationPrincipal Jwt jwt,
                                                           @RequestBody AnnotationRequest request) {
        try {
            AssessmentService.Result result = assessmentService.submit(
                    currentUser(jwt), request.fragmentId(), request.sarcasm(), request.confidence());
            return ResponseEntity.ok(result);
        } catch (AssessmentService.DuplicateAnnotationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage());
        }
    }

    /** user_id берётся из sub токена и никогда из тела запроса. */
    private User currentUser(Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Пользователь не найден"));
    }
}
