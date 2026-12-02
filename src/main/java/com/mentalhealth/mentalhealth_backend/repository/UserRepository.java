package com.mentalhealth.mentalhealth_backend.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mentalhealth.mentalhealth_backend.model.User;

public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    /** Verified and not suspended. */
    @Query("select u from User u where u.role = :role and u.isVerified = true"
            + " and (u.isActive = true or u.isActive is null) order by u.lastName")
    List<User> findVerifiedByRole(@Param("role") String role);

    /** Everyone with this role (for the admin pages), newest first. */
    @Query("select u from User u where u.role = :role order by u.createdAt desc, u.userId desc")
    List<User> findByRoleNewestFirst(@Param("role") String role);

    /** Admin user search: username, first or last name contains the text (lower case, with % around it). */
    @Query("select u from User u where lower(u.username) like :pattern or lower(u.firstName) like :pattern"
            + " or lower(u.lastName) like :pattern order by u.createdAt desc, u.userId desc")
    List<User> search(@Param("pattern") String pattern, Pageable page);

    @Query("select u from User u order by u.createdAt desc, u.userId desc")
    List<User> newest(Pageable page);

    long countByRole(String role);

    @Query("select count(u) from User u where u.isActive = false")
    long countSuspended();

    @Query("select u.createdAt from User u where u.createdAt >= :since")
    List<LocalDateTime> createdSince(@Param("since") LocalDateTime since);
}
