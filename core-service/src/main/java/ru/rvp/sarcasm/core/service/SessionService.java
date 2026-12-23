package ru.rvp.sarcasm.core.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.rvp.sarcasm.core.domain.DialogueFragment;
import ru.rvp.sarcasm.core.domain.User;
import ru.rvp.sarcasm.core.dto.SessionItem;
import ru.rvp.sarcasm.core.dto.UtteranceDto;
import ru.rvp.sarcasm.core.repository.DialogueFragmentRepository;

/**
 * Сборка батча для асессора (раздел 4.1 паспорта).
 *
 * - первая сессия (is_onboarded=false): size-2 целевых + 2 gold-standard из Redis;
 * - нетрастовый (is_onboarded=true, is_trusted=false): сессия целиком из gold-standard;
 * - трастовый: только целевые из пула с наименьшим annotations_count.
 */
@Service
public class SessionService {

    private static final String GOLD_CACHE_KEY = "pool:gold-standard:ids";
    private static final Duration GOLD_CACHE_TTL = Duration.ofMinutes(10);
    private static final int POOL_LIMIT = 200;

    private final DialogueFragmentRepository fragmentRepository;
    private final StorageService storageService;
    private final StringRedisTemplate redis;

    public SessionService(DialogueFragmentRepository fragmentRepository,
                          StorageService storageService,
                          StringRedisTemplate redis) {
        this.fragmentRepository = fragmentRepository;
        this.storageService = storageService;
        this.redis = redis;
    }

    @Transactional(readOnly = true)
    public List<SessionItem> buildSession(User user, int size) {
        int batch = Math.max(1, size);
        List<DialogueFragment> selected = new ArrayList<>();

        if (!user.isOnboarded()) {
            List<DialogueFragment> gold = goldStandardPool();
            selected.addAll(pickRandom(gold, Math.min(2, gold.size())));
            selected.addAll(pickRandom(fragmentRepository.findPool(POOL_LIMIT), Math.max(0, batch - 2)));
        } else if (!user.isTrusted()) {
            List<DialogueFragment> gold = goldStandardPool();
            selected.addAll(pickRandom(gold, Math.min(batch, gold.size())));
            if (selected.size() < batch) {
                selected.addAll(pickRandom(fragmentRepository.findPool(POOL_LIMIT), batch - selected.size()));
            }
        } else {
            selected.addAll(pickRandom(fragmentRepository.findPool(POOL_LIMIT), batch));
        }

        return selected.stream().map(this::toItem).toList();
    }

    /**
     * Gold-standard кэшируется в Redis: пул маленький и читается на каждой сессии.
     * Кэш хранит только id — сами сущности берём из БД по primary key.
     */
    private List<DialogueFragment> goldStandardPool() {
        String cached = redis.opsForValue().get(GOLD_CACHE_KEY);
        if (cached != null && !cached.isBlank()) {
            List<Long> ids = java.util.Arrays.stream(cached.split(","))
                    .filter(s -> !s.isBlank())
                    .map(Long::valueOf)
                    .toList();
            List<DialogueFragment> fragments = fragmentRepository.findAllById(ids);
            if (!fragments.isEmpty()) {
                return fragments;
            }
        }

        List<DialogueFragment> gold = fragmentRepository.findGoldStandard();
        redis.opsForValue().set(GOLD_CACHE_KEY,
                gold.stream().map(f -> String.valueOf(f.getId())).collect(Collectors.joining(",")),
                GOLD_CACHE_TTL);
        return gold;
    }

    /** Перемешивание на стороне приложения: RANDOM() в SQL не использует индекс. */
    private List<DialogueFragment> pickRandom(List<DialogueFragment> pool, int count) {
        if (count <= 0 || pool.isEmpty()) {
            return List.of();
        }
        List<DialogueFragment> copy = new ArrayList<>(pool);
        Collections.shuffle(copy, ThreadLocalRandom.current());
        return copy.subList(0, Math.min(count, copy.size()));
    }

    private SessionItem toItem(DialogueFragment fragment) {
        List<UtteranceDto> utterances = fragment.getUtterances().stream()
                .map(u -> new UtteranceDto(
                        u.getOrderIndex(),
                        storageService.presignedUrl(u.getAudioMinioUrl()),
                        u.getStartTime(),
                        u.getEndTime(),
                        u.isTarget()))
                .toList();

        return new SessionItem(
                fragment.getId(),
                fragment.getSource() != null ? fragment.getSource().getTitle() : null,
                fragment.getSeason(),
                fragment.getEpisode(),
                utterances);
    }
}
