package com.naugroup3.interlude.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.naugroup3.interlude.entities.User;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUsername(String username);
    Optional<User> findByUsername(String username);
    List<User> findByIdNotOrderByUsernameAsc(Long id);

    @Query("SELECT u.username FROM User u")
    List<String> findAllUsernames();
}
