package edu.sv.ues.dam235.apirestdemo.services;

import edu.sv.ues.dam235.apirestdemo.dtos.AuthorizeLabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabStatsDTO;

import java.util.List;

public interface LabServices {

    LabStatsDTO stats(Integer doctorId, long since);

    List<LabOrderDTO> recent(Integer limit, Integer patientId, Integer doctorId);

    /** Patient (owner) or doctor may authorize an order for the lab. */
    LabOrderDTO authorize(Integer id, AuthorizeLabOrderDTO request, Long expectedUpdatedAt);

    /** LABORATORIO only, and only for authorized orders. */
    LabOrderDTO saveResult(Integer id, LabResultDTO request, Long expectedUpdatedAt);
}
