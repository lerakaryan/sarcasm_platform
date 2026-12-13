package ru.rvp.sarcasm.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import ru.rvp.sarcasm.core.domain.Utterance;

public interface UtteranceRepository extends JpaRepository<Utterance, Long> {
}
