package ru.rvp.sarcasm.core.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import ru.rvp.sarcasm.core.domain.ContentSource;

public interface ContentSourceRepository extends JpaRepository<ContentSource, Long> {

    Optional<ContentSource> findByTitle(String title);
}
