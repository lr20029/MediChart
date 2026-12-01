package edu.sv.ues.dam235.apirestdemo.repositories;

import edu.sv.ues.dam235.apirestdemo.entities.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
