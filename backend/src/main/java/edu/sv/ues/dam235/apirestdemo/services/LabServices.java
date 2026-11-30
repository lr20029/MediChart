package edu.sv.ues.dam235.apirestdemo.services;

import edu.sv.ues.dam235.apirestdemo.dtos.AuthorizeLabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultItemDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabStatsDTO;

import java.util.List;

public interface LabServices {

    LabStatsDTO stats(Integer doctorId, long since);

    List<LabOrderDTO> recent(Integer limit, Integer patientId, Integer doctorId);

    /** DOCTOR crea una orden; el paciente todavía debe autorizarla. */
    LabOrderDTO create(LabOrderCreateDTO request, String clientOpId);

    /** Patient (owner) or doctor may authorize an order for the lab. */
    LabOrderDTO authorize(Integer id, AuthorizeLabOrderDTO request, Long expectedUpdatedAt);

    /** LABORATORIO only, and only for authorized orders. */
    LabOrderDTO saveResult(Integer id, LabResultDTO request, Long expectedUpdatedAt);

    /** Guarda resultados clave-valor y deja la orden en MUESTRA_RECIBIDA. */
    LabOrderDTO saveResults(Integer id, List<LabResultItemDTO> results, Long expectedUpdatedAt);
}
