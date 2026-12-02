package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordDTO;
import edu.sv.ues.dam235.apirestdemo.entities.MedicalRecord;
import edu.sv.ues.dam235.apirestdemo.repositories.AppointmentRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.MedicalRecordRepository;
import edu.sv.ues.dam235.apirestdemo.utilities.CurrentUser;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MedicalRecordServicesImplTest {

    private static final int PATIENT_ID = 7;

    private MedicalRecordRepository medicalRecordRepository;
    private AppointmentRepository appointmentRepository;
    private DtoMapper dtoMapper;
    private CurrentUser currentUser;
    private MedicalRecordServicesImpl service;

    @BeforeEach
    void setUp() {
        medicalRecordRepository = mock(MedicalRecordRepository.class);
        appointmentRepository = mock(AppointmentRepository.class);
        dtoMapper = mock(DtoMapper.class);
        currentUser = mock(CurrentUser.class);
        service = new MedicalRecordServicesImpl(
                medicalRecordRepository, appointmentRepository, dtoMapper, currentUser);
    }

    @Test
    void patientListIgnoresAnotherPatientId() {
        MedicalRecord own = record(1, PATIENT_ID);
        MedicalRecord anotherPatient = record(2, 99);
        MedicalRecordDTO ownDto = new MedicalRecordDTO();
        ownDto.setPatientId(PATIENT_ID);
        when(currentUser.role()).thenReturn("PACIENTE");
        when(currentUser.id()).thenReturn(PATIENT_ID);
        when(medicalRecordRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(anotherPatient, own));
        when(dtoMapper.toMedicalRecordDto(own)).thenReturn(ownDto);

        List<MedicalRecordDTO> result = service.list(99, null);

        assertEquals(List.of(ownDto), result);
    }

    @Test
    void titleIsRequired() {
        MedicalRecordCreateDTO request = validRequest("VISITA");
        request.setTitle("  ");

        assertBadRequest(request);
    }

    @Test
    void visitRequiresDescriptionOrSymptoms() {
        MedicalRecordCreateDTO request = validRequest("VISITA");
        request.setDescription(null);
        request.setSymptoms("  ");

        assertBadRequest(request);
    }

    @Test
    void diagnosisIsRequired() {
        MedicalRecordCreateDTO request = validRequest("DIAGNOSTICO");
        request.setDiagnosis(null);

        assertBadRequest(request);
    }

    @Test
    void prescriptionIsRequired() {
        MedicalRecordCreateDTO request = validRequest("RECETA");
        request.setPrescription(" ");

        assertBadRequest(request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "-Infinity"})
    void temperatureMustBeFinite(String temperature) {
        MedicalRecordCreateDTO request = validRequest("VISITA");
        request.setTemperature(temperature);

        assertBadRequest(request);
    }

    private MedicalRecordCreateDTO validRequest(String type) {
        MedicalRecordCreateDTO request = new MedicalRecordCreateDTO();
        request.setPatientId(PATIENT_ID);
        request.setType(type);
        request.setTitle("Control general");
        request.setDescription("Descripcion de la atencion");
        request.setDiagnosis("Diagnostico clinico");
        request.setPrescription("Prescripcion clinica");
        return request;
    }

    private void assertBadRequest(MedicalRecordCreateDTO request) {
        when(currentUser.role()).thenReturn("DOCTOR");
        when(currentUser.id()).thenReturn(3);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.create(request, null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(medicalRecordRepository, appointmentRepository);
    }

    private static MedicalRecord record(Integer id, Integer patientId) {
        MedicalRecord record = new MedicalRecord();
        record.setId(id);
        record.setPatientId(patientId);
        record.setCreatedAt(id);
        return record;
    }
}
