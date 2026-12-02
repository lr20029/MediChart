package edu.sv.ues.dam235.apirestdemo.repositories;

import edu.sv.ues.dam235.apirestdemo.entities.Appointment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Integer> {

    List<Appointment> findByStaffIdAndScheduledAtBetweenOrderByScheduledAtAsc(
            Integer staffId, long from, long to);

    Optional<Appointment> findFirstByPatientIdAndScheduledAtGreaterThanEqualAndStatusOrderByScheduledAtAsc(
            Integer patientId, long from, String status);

    int countByStaffIdAndScheduledAtBetween(Integer staffId, long from, long to);

    int countByStaffIdAndScheduledAtBetweenAndStatusIn(
            Integer staffId, long from, long to, Collection<String> statuses);

    int countByPatientIdAndScheduledAtBetween(Integer patientId, long from, long to);

    boolean existsByPatientIdAndScheduledAtAndStatusNot(
            Integer patientId, long scheduledAt, String status);

    boolean existsByStaffIdAndScheduledAtAndStatusNot(
            Integer staffId, long scheduledAt, String status);

    boolean existsByPatientIdAndScheduledAtAndStatusNotAndIdNot(
            Integer patientId, long scheduledAt, String status, Integer id);

    boolean existsByStaffIdAndScheduledAtAndStatusNotAndIdNot(
            Integer staffId, long scheduledAt, String status, Integer id);

    Optional<Appointment> findByClientOpId(String clientOpId);

    /** Bloquea la fila de la cita para serializar transiciones/cancelaciones. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Integer id);

    /**
     * Normaliza estados historicos sin borrar filas ni romper el vinculo con
     * registros clinicos. Es idempotente: repetirlo no cambia nada.
     */
    @Modifying
    @Transactional
    @Query("UPDATE Appointment a SET a.status = :toStatus WHERE a.status = :fromStatus")
    int updateStatus(@Param("fromStatus") String fromStatus,
                     @Param("toStatus") String toStatus);
}
