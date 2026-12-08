package com.clinic.backend.repository;

import com.clinic.backend.dto.DoctorRatingStats;
import com.clinic.backend.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    // The patient is loaded in the same query, because the DTO shows the patient's first name and initial.
    @EntityGraph(attributePaths = "patient")
    Page<Review> findByDoctorId(Long doctorId, Pageable pageable);

    boolean existsByAppointmentId(Long appointmentId);

    // Used by DataSeeder to give demo reviews only to doctors that have none yet.
    boolean existsByDoctorId(Long doctorId);

    // Ids of the patient's appointments that already have a review (for the "reviewed" flag).
    @Query("SELECT r.appointment.id FROM Review r WHERE r.patient.id = :patientId")
    Set<Long> findReviewedAppointmentIds(@Param("patientId") Long patientId);

    // Average rating and number of reviews per doctor, computed by the database (GROUP BY).
    // Doctors without reviews have no row.
    @Query("""
            SELECT new com.clinic.backend.dto.DoctorRatingStats(r.doctor.id, AVG(r.rating), COUNT(r))
            FROM Review r
            WHERE r.doctor.id IN :doctorIds
            GROUP BY r.doctor.id
            """)
    List<DoctorRatingStats> findRatingStats(@Param("doctorIds") Collection<Long> doctorIds);
}
