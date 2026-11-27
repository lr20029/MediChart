package edu.sv.ues.dam235.apirestdemo.services;

import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordDTO;

import java.util.List;

public interface MedicalRecordServices {

    /** Newest first; patients implicitly see only their own records. */
    List<MedicalRecordDTO> list(Integer patientId, String type);

    MedicalRecordDTO create(MedicalRecordCreateDTO request, String clientOpId);

    void delete(Integer id);
}
