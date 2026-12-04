package com.doctorpointera.repository;

import com.doctorpointera.model.Appointment;
import com.doctorpointera.model.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("""
            SELECT a FROM Appointment a JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH a.patient
            WHERE a.patient.id = :patientId
            ORDER BY a.appointmentDate DESC, a.startTime DESC
            """)
    List<Appointment> findForPatient(@Param("patientId") Long patientId);

    @Query("""
            SELECT a FROM Appointment a JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH a.patient
            WHERE a.doctor.id = :doctorId
            ORDER BY a.appointmentDate DESC, a.startTime ASC
            """)
    List<Appointment> findForDoctor(@Param("doctorId") Long doctorId);

    @Query("""
            SELECT a FROM Appointment a JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH a.patient
            WHERE a.doctor.id = :doctorId AND a.appointmentDate = :date
            ORDER BY a.startTime ASC
            """)
    List<Appointment> findForDoctorOnDate(@Param("doctorId") Long doctorId, @Param("date") LocalDate date);

    @Query("""
            SELECT a FROM Appointment a JOIN FETCH a.doctor d JOIN FETCH d.user JOIN FETCH a.patient
            WHERE a.id = :id
            """)
    Optional<Appointment> findDetailedById(@Param("id") Long id);

    @Query("""
            SELECT a.startTime FROM Appointment a
            WHERE a.doctor.id = :doctorId AND a.appointmentDate = :date AND a.status IN :statuses
            """)
    List<LocalTime> findBookedStartTimes(@Param("doctorId") Long doctorId,
                                         @Param("date") LocalDate date,
                                         @Param("statuses") Collection<AppointmentStatus> statuses);

    /** True when the patient already holds an active appointment that overlaps [start, end). */
    @Query("""
            SELECT COUNT(a) > 0 FROM Appointment a
            WHERE a.patient.id = :patientId AND a.appointmentDate = :date AND a.status IN :statuses
              AND a.startTime < :end AND a.endTime > :start
            """)
    boolean patientHasOverlap(@Param("patientId") Long patientId,
                              @Param("date") LocalDate date,
                              @Param("start") LocalTime start,
                              @Param("end") LocalTime end,
                              @Param("statuses") Collection<AppointmentStatus> statuses);
}
