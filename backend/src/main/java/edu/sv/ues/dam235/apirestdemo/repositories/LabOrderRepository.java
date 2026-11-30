package edu.sv.ues.dam235.apirestdemo.repositories;

import edu.sv.ues.dam235.apirestdemo.entities.LabOrder;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LabOrderRepository extends JpaRepository<LabOrder, Integer> {

    int countByStatus(String status);

    int countByStatusAndCreatedAtGreaterThanEqual(String status, long since);

    int countByCreatedAtGreaterThanEqual(long since);

    int countByOrderedById(Integer orderedById);

    int countByOrderedByIdAndStatus(Integer orderedById, String status);

    int countByOrderedByIdAndCreatedAtGreaterThanEqual(Integer orderedById, long since);

    List<LabOrder> findByPatientIdOrderByCreatedAtDesc(Integer patientId, Pageable pageable);

    List<LabOrder> findByOrderedByIdOrderByCreatedAtDesc(Integer orderedById, Pageable pageable);

    List<LabOrder> findByPatientIdAndOrderedByIdOrderByCreatedAtDesc(
            Integer patientId, Integer orderedById, Pageable pageable);

    List<LabOrder> findByOrderByCreatedAtDesc(Pageable pageable);

    // Authorized orders only: labs never see orders the patient did not authorize.
    int countByStatusAndAuthorizedTrue(String status);

    int countByCreatedAtGreaterThanEqualAndAuthorizedTrue(long since);

    int countByOrderedByIdAndCreatedAtGreaterThanEqualAndAuthorizedTrue(Integer orderedById, long since);

    List<LabOrder> findByPatientIdAndAuthorizedTrueOrderByCreatedAtDesc(
            Integer patientId, Pageable pageable);

    List<LabOrder> findByOrderedByIdAndAuthorizedTrueOrderByCreatedAtDesc(
            Integer orderedById, Pageable pageable);

    List<LabOrder> findByPatientIdAndOrderedByIdAndAuthorizedTrueOrderByCreatedAtDesc(
            Integer patientId, Integer orderedById, Pageable pageable);

    List<LabOrder> findByAuthorizedTrueOrderByCreatedAtDesc(Pageable pageable);

    Optional<LabOrder> findByClientOpId(String clientOpId);
}
