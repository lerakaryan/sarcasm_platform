package ru.rvp.sarcasm.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ru.rvp.sarcasm.core.domain.Annotation;

public interface AnnotationRepository extends JpaRepository<Annotation, Long> {

    boolean existsByUserIdAndFragmentId(Long userId, Long fragmentId);

    /** Shadowban: все прежние оценки нетрастового асессора перестают учитываться. */
    @Modifying(clearAutomatically = true)
    @Query("update Annotation a set a.valid = false where a.user.id = :userId")
    int invalidateAllForUser(@Param("userId") Long userId);

    long countByUserId(Long userId);
}
