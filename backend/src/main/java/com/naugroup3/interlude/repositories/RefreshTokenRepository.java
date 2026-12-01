package com.naugroup3.interlude.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.naugroup3.interlude.entities.RefreshToken;
import com.naugroup3.interlude.entities.User;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> { 
    Optional<RefreshToken> findByToken(String token);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RefreshToken r WHERE r.user = :user")
    int deleteByUser(@Param("user") User user);

    @Modifying
    int deleteByToken(String token);
}
