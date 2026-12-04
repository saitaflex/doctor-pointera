package com.doctorpointera.repository;

import com.doctorpointera.model.DoctorProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, Long> {

    @Query("SELECT d FROM DoctorProfile d JOIN FETCH d.user WHERE d.user.id = :userId")
    Optional<DoctorProfile> findByUserId(@Param("userId") Long userId);

    @Query("SELECT d FROM DoctorProfile d JOIN FETCH d.user WHERE d.id = :id")
    Optional<DoctorProfile> findWithUserById(@Param("id") Long id);

    /** Row lock used while booking so two patients can never take the same slot. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DoctorProfile d WHERE d.id = :id")
    Optional<DoctorProfile> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT DISTINCT d.specialization FROM DoctorProfile d ORDER BY d.specialization")
    List<String> findAllSpecializations();

    @Query("SELECT DISTINCT d.city FROM DoctorProfile d ORDER BY d.city")
    List<String> findAllCities();

    /** Parameterised search (no string concatenation => no SQL/JPQL injection). */
    @Query("""
            SELECT d FROM DoctorProfile d JOIN FETCH d.user u
            WHERE (:specialty IS NULL OR LOWER(d.specialization) LIKE LOWER(CONCAT('%', :specialty, '%')))
              AND (:city IS NULL OR LOWER(d.city) LIKE LOWER(CONCAT('%', :city, '%')))
            ORDER BY u.fullName
            """)
    List<DoctorProfile> search(@Param("specialty") String specialty, @Param("city") String city);
}
