package edu.sv.ues.dam235.apirestdemo.repositories;

import edu.sv.ues.dam235.apirestdemo.entities.LabResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LabResultRepository extends JpaRepository<LabResult, Integer> {

    List<LabResult> findByOrderIdOrderByIdAsc(Integer orderId);

    void deleteByOrderId(Integer orderId);
}
