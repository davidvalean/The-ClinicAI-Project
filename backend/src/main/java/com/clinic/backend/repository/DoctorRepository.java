package com.clinic.backend.repository;

import com.clinic.backend.entity.Doctor;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    // @EntityGraph loads the related rows in the same query, avoiding one extra query per doctor.
    @Override
    @EntityGraph(attributePaths = {"user", "specialty"})
    List<Doctor> findAll(Sort sort);

    @EntityGraph(attributePaths = {"user", "specialty"})
    List<Doctor> findBySpecialtyId(Long specialtyId, Sort sort);

    // Doctors created before the gender became required (filled in by the seeder).
    @EntityGraph(attributePaths = {"user"})
    List<Doctor> findByGenderIsNull();

    @EntityGraph(attributePaths = {"user", "specialty", "schedules"})
    Optional<Doctor> findWithDetailsById(Long id);

    // The doctor profile that belongs to a login account (used to find the logged-in doctor).
    Optional<Doctor> findByUserId(Long userId);

    // SELECT ... FOR UPDATE: other transactions that want the same lock wait until this one ends.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Doctor d WHERE d.id = :id")
    Optional<Doctor> findByIdForUpdate(@Param("id") Long id);
}
