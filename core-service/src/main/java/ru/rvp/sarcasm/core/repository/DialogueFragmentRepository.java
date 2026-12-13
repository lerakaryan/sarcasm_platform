package ru.rvp.sarcasm.core.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ru.rvp.sarcasm.core.domain.DialogueFragment;

public interface DialogueFragmentRepository extends JpaRepository<DialogueFragment, Long> {

    /**
     * Пул для выдачи асессору: сначала наименее оценённые.
     * RANDOM() индекс не использует, поэтому перемешиваем на стороне приложения
     * после LIMIT — см. SessionService.
     */
    @Query(value = """
            SELECT * FROM dialogue_fragments
            WHERE status = 'READY' AND is_gold_standard = FALSE
            ORDER BY annotations_count ASC, id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<DialogueFragment> findPool(@Param("limit") int limit);

    @Query("select f from DialogueFragment f where f.goldStandard = true")
    List<DialogueFragment> findGoldStandard();

    @EntityGraph(attributePaths = {"utterances", "source"})
    Optional<DialogueFragment> findWithUtterancesById(Long id);

    List<DialogueFragment> findByStatusOrderByCreatedAtDesc(ru.rvp.sarcasm.core.domain.FragmentStatus status, Limit limit);

    /**
     * Атомарный инкрементальный пересчёт — без read-modify-write и без агрегатов по annotations.
     * В PostgreSQL все выражения в SET видят СТАРЫЕ значения строки, поэтому
     * weighted_score пересчитывается от прежнего total_weight — как в формуле из паспорта.
     *
     * @return число обновлённых строк (0 — фрагмента нет)
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE dialogue_fragments
               SET weighted_score = (weighted_score * total_weight + :contribution)
                                    / NULLIF(total_weight + :weight, 0),
                   total_weight = total_weight + :weight,
                   annotations_count = annotations_count + 1
             WHERE id = :fragmentId
            """, nativeQuery = true)
    int applyWeightedScore(@Param("fragmentId") Long fragmentId,
                           @Param("contribution") BigDecimal contribution,
                           @Param("weight") BigDecimal weight);
}
