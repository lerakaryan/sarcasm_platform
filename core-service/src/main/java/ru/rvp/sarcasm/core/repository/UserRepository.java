package ru.rvp.sarcasm.core.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import ru.rvp.sarcasm.core.domain.User;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);
}
