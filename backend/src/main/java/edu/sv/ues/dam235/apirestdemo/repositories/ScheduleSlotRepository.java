package edu.sv.ues.dam235.apirestdemo.repositories;

import edu.sv.ues.dam235.apirestdemo.entities.ScheduleSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ScheduleSlotRepository extends JpaRepository<ScheduleSlot, Integer> {

    List<ScheduleSlot> findByDoctorIdOrderByStartAtAsc(Integer doctorId);

    Optional<ScheduleSlot> findByClientOpId(String clientOpId);

    /** Bloque cuyo inicio coincide exactamente con la hora solicitada. */
    Optional<ScheduleSlot> findFirstByDoctorIdAndStartAt(Integer doctorId, long startAt);

    /** Bloque que contiene una hora concreta; se usa para marcarlo ocupado o libre. */
    java.util.Optional<ScheduleSlot> findFirstByDoctorIdAndStartAtLessThanEqualAndEndAtGreaterThan(
            Integer doctorId, long at, long endAfter);

    /**
     * Bloquea los bloques que contienen la hora solicitada para serializar reservas
     * simultáneas del mismo profesional. Debe invocarse dentro de una transacción.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ScheduleSlot s WHERE s.doctorId = :doctorId "
            + "AND s.startAt <= :at AND s.endAt > :at ORDER BY s.startAt ASC")
    List<ScheduleSlot> lockContainingSlots(@Param("doctorId") Integer doctorId,
                                           @Param("at") long at);
}
