package ru.rvp.sarcasm.core.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.rvp.sarcasm.core.domain.Annotation;
import ru.rvp.sarcasm.core.domain.DialogueFragment;
import ru.rvp.sarcasm.core.domain.User;
import ru.rvp.sarcasm.core.repository.AnnotationRepository;
import ru.rvp.sarcasm.core.repository.DialogueFragmentRepository;

/**
 * Приём оценки. Три вещи, которые легко сломать:
 * 1) user_id берётся ТОЛЬКО из токена — иначе можно оценить за другого;
 * 2) повторная оценка того же фрагмента — 409 (UNIQUE(user_id, fragment_id) в БД);
 * 3) оценка нетрастового асессора сохраняется с is_valid=false и НЕ идёт в скоринг.
 */
@Service
public class AssessmentService {

    private final AnnotationRepository annotationRepository;
    private final DialogueFragmentRepository fragmentRepository;
    private final ScoringService scoringService;

    public AssessmentService(AnnotationRepository annotationRepository,
                             DialogueFragmentRepository fragmentRepository,
                             ScoringService scoringService) {
        this.annotationRepository = annotationRepository;
        this.fragmentRepository = fragmentRepository;
        this.scoringService = scoringService;
    }

    public record Result(Long annotationId, boolean countedInScore, BigDecimal contribution, boolean trusted) {
    }

    public static class DuplicateAnnotationException extends RuntimeException {
        public DuplicateAnnotationException() {
            super("Этот фрагмент уже оценён");
        }
    }

    @Transactional
    public Result submit(User user, Long fragmentId, boolean sarcasm, Integer confidence) {
        DialogueFragment fragment = fragmentRepository.findWithUtterancesById(fragmentId)
                .orElseThrow(() -> new IllegalArgumentException("Фрагмент " + fragmentId + " не найден"));

        if (annotationRepository.existsByUserIdAndFragmentId(user.getId(), fragmentId)) {
            throw new DuplicateAnnotationException();
        }

        boolean counted = user.isTrusted();
        Annotation annotation = annotationRepository.save(
                new Annotation(user, fragment, sarcasm, confidence, counted));

        BigDecimal contribution = BigDecimal.ZERO;
        if (counted) {
            contribution = scoringService.apply(fragmentId, sarcasm, confidence);
        }

        if (fragment.isGoldStandard() && fragment.getGoldLabel() != null) {
            handleGoldStandard(user, fragment, sarcasm);
        }

        return new Result(annotation.getId(), counted, contribution, user.isTrusted());
    }

    /**
     * Валидация асессора на эталонных вопросах.
     *
     * Первая сессия: ошибка хотя бы в одном gold -> shadowban (is_trusted=false, is_onboarded=true,
     * все прежние оценки is_valid=false). Все верно -> is_trusted=true.
     *
     * TODO: правило «90% верных на последующих сессиях -> is_trusted=true» требует
     * хранения сессий (таблица assessor_sessions) — вне текущего объёма работы.
     */
    private void handleGoldStandard(User user, DialogueFragment fragment, boolean answer) {
        boolean correct = fragment.getGoldLabel() == answer;

        if (!user.isOnboarded()) {
            user.setOnboarded(true);
            if (!correct) {
                user.setTrusted(false);
                annotationRepository.invalidateAllForUser(user.getId());
            } else {
                user.setTrusted(true);
            }
        } else if (!correct && user.isTrusted()) {
            user.setTrusted(false);
            annotationRepository.invalidateAllForUser(user.getId());
        }
    }
}
