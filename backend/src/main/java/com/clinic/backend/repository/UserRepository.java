package com.clinic.backend.repository;

import com.clinic.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    // Accounts created before the birth date became required (filled in by the seeder).
    List<User> findByBirthDateIsNull();
}