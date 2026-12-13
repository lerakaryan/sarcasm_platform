package ru.rvp.sarcasm.core.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.rvp.sarcasm.core.repository.DialogueFragmentRepository;

/**
 * Математическая модель из раздела 3 паспорта.
 *
 * v = +1.0 (сарказм) / -1.0 (прямая речь)
 * w = c * 0.2, где c — уверенность 1..5 (по умолчанию 3)
 * x = v * w
 *
 * Пересчёт — один атомарный UPDATE, O(1), без чтения всей таблицы annotations.
 */
@Service
public class ScoringService {

    private static final int DEFAULT_CONFIDENCE = 3;

    private final DialogueFragmentRepository fragmentRepository;

    public ScoringService(DialogueFragmentRepository fragmentRepository) {
        this.fragmentRepository = fragmentRepository;
    }

    /** @return вклад x этого голоса (для лога и тестов) */
    @Transactional
    public BigDecimal apply(Long fragmentId, boolean isSarcasm, Integer confidence) {
        int c = confidence == null ? DEFAULT_CONFIDENCE : confidence;
        if (c < 1 || c > 5) {
            throw new IllegalArgumentException("confidence должен быть в диапазоне 1..5, получено " + c);
        }

        BigDecimal v = isSarcasm ? BigDecimal.ONE : BigDecimal.ONE.negate();
        BigDecimal w = BigDecimal.valueOf(c).multiply(BigDecimal.valueOf(0.2)).setScale(4, RoundingMode.HALF_UP);
        BigDecimal x = v.multiply(w).setScale(4, RoundingMode.HALF_UP);

        int updated = fragmentRepository.applyWeightedScore(fragmentId, x, w);
        if (updated == 0) {
            throw new IllegalStateException("Фрагмент " + fragmentId + " не найден");
        }
        return x;
    }
}
