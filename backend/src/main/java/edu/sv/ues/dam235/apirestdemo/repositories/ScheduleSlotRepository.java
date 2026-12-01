package edu.sv.ues.dam235.apirestdemo.repositories;

import edu.sv.ues.dam235.apirestdemo.entities.ScheduleSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ScheduleSlotRepository extends JpaRepository<ScheduleSlot, Integer> {

    List<ScheduleSlot> findByDoctorIdOrderByStartAtAsc(Integer doctorId);

    Optional<ScheduleSlot> findByClientOpId(String clientOpId);

    /** Bloque que contiene una hora concreta; se usa para marcarlo ocupado o libre. */
    java.util.Optional<ScheduleSlot> findFirstByDoctorIdAndStartAtLessThanEqualAndEndAtGreaterThan(
            Integer doctorId, long at, long endAfter);
}
