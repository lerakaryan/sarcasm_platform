package ru.rvp.sarcasm.core.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ru.rvp.sarcasm.core.domain.ContentSource;
import ru.rvp.sarcasm.core.domain.DialogueFragment;
import ru.rvp.sarcasm.core.domain.FragmentStatus;
import ru.rvp.sarcasm.core.domain.Utterance;
import ru.rvp.sarcasm.core.repository.ContentSourceRepository;
import ru.rvp.sarcasm.core.repository.DialogueFragmentRepository;

/**
 * Синхронный REST-callback от Python-воркера: нарезка готова, забирай метаданные.
 * Снаружи недоступен: Gateway запрещает /internal/**, core-service слушает его
 * только внутри docker-сети.
 */
@RestController
@RequestMapping("/internal")
public class InternalFragmentController {

    private final ContentSourceRepository sourceRepository;
    private final DialogueFragmentRepository fragmentRepository;

    public InternalFragmentController(ContentSourceRepository sourceRepository,
                                      DialogueFragmentRepository fragmentRepository) {
        this.sourceRepository = sourceRepository;
        this.fragmentRepository = fragmentRepository;
    }

    public record Segment(int orderIndex, String objectKey, Double start, Double end, boolean target) {
    }

    public record FragmentReadyRequest(
            String sourceTitle,
            String sourceType,
            Integer season,
            Integer episode,
            List<Segment> segments) {
    }

    @PostMapping("/fragments/ready")
    public ResponseEntity<Long> fragmentReady(@RequestBody FragmentReadyRequest request) {
        if (request.segments() == null || request.segments().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        boolean validSegments = request.segments().stream().allMatch(segment ->
                segment.start() != null
                        && segment.end() != null
                        && Double.isFinite(segment.start())
                        && Double.isFinite(segment.end())
                        && segment.end() > segment.start());
        if (!validSegments) {
            return ResponseEntity.badRequest().build();
        }

        ContentSource source = sourceRepository.findByTitle(request.sourceTitle())
                .orElseGet(() -> sourceRepository.save(
                        new ContentSource(request.sourceTitle(), request.sourceType(), null)));

        DialogueFragment fragment = new DialogueFragment(source, request.season(), request.episode());
        request.segments().forEach(s ->
                fragment.addUtterance(new Utterance(
                        s.orderIndex(), s.objectKey(), s.start(), s.end(), s.target())));
        fragment.setStatus(FragmentStatus.READY);

        DialogueFragment saved = fragmentRepository.save(fragment);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved.getId());
    }
}
