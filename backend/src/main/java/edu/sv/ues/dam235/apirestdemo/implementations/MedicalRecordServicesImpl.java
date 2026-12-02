package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordDTO;
import edu.sv.ues.dam235.apirestdemo.entities.Appointment;
import edu.sv.ues.dam235.apirestdemo.entities.MedicalRecord;
import edu.sv.ues.dam235.apirestdemo.repositories.AppointmentRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.MedicalRecordRepository;
import edu.sv.ues.dam235.apirestdemo.services.MedicalRecordServices;
import edu.sv.ues.dam235.apirestdemo.utilities.CurrentUser;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class MedicalRecordServicesImpl implements MedicalRecordServices {

    private static final Set<String> VALID_TYPES =
            Set.of("VISITA", "DIAGNOSTICO", "RECETA", "VACUNA", "ANTECEDENTE");

    private final MedicalRecordRepository medicalRecordRepository;
    private final AppointmentRepository appointmentRepository;
    private final DtoMapper dtoMapper;
    private final CurrentUser currentUser;

    public MedicalRecordServicesImpl(MedicalRecordRepository medicalRecordRepository,
                                     AppointmentRepository appointmentRepository,
                                     DtoMapper dtoMapper,
                                     CurrentUser currentUser) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.appointmentRepository = appointmentRepository;
        this.dtoMapper = dtoMapper;
        this.currentUser = currentUser;
    }

    @Override
    public List<MedicalRecordDTO> list(Integer patientId, String type) {
        String role = currentUser.role();
        Integer effectivePatientId = "PACIENTE".equals(role) ? currentUser.id() : patientId;
        if (effectivePatientId == null) {
            return List.of(); // staff must name the patient explicitly
        }
        Integer resolvedPatientId = effectivePatientId; // effectively final for the lambda below
        String wantedType = type == null || type.isBlank() ? null : type.trim().toUpperCase(Locale.ROOT);

        return medicalRecordRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .filter(record -> resolvedPatientId.equals(record.getPatientId()))
                .filter(record -> wantedType == null || wantedType.equalsIgnoreCase(record.getType()))
                .map(dtoMapper::toMedicalRecordDto)
                .toList();
    }

    @Override
    public MedicalRecordDTO create(MedicalRecordCreateDTO request, String clientOpId) {
        String role = currentUser.role();
        if ("PACIENTE".equals(role) || "LABORATORIO".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para crear registros médicos");
        }
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos del registro inválidos");
        }
        String key = normalizeKey(clientOpId);
        if (key != null) {
            Optional<MedicalRecord> replay = replayIfExists(key);
            if (replay.isPresent()) {
                return dtoMapper.toMedicalRecordDto(replay.get());
            }
        }

        if (isBlank(request.getTitle())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El título es obligatorio");
        }
        String type = normalizeType(request.getType());
        if (type == null || !VALID_TYPES.contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Tipo de registro médico no válido");
        }
        if ("ENFERMERO".equals(role) && !"VISITA".equals(type)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Enfermero solo puede crear registros de tipo VISITA");
        }
        if (request.getPatientId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El paciente es obligatorio");
        }
        Integer creatorId = currentUser.id();
        if (creatorId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para crear registros médicos");
        }
        validateVitals(request);
        validateAppointment(request.getAppointmentId(), request.getPatientId());
        if ("VISITA".equals(type) && isBlank(request.getDescription()) && isBlank(request.getSymptoms())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Escribe una descripción o los síntomas de la visita");
        }
        if ("DIAGNOSTICO".equals(type) && isBlank(request.getDiagnosis())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El diagnóstico es obligatorio");
        }
        if ("RECETA".equals(type) && isBlank(request.getPrescription())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La prescripción es obligatoria");
        }

        MedicalRecord record = new MedicalRecord();
        record.setPatientId(request.getPatientId());
        record.setCreatedById(creatorId);
        record.setAppointmentId(request.getAppointmentId());
        record.setType(type);
        record.setTitle(request.getTitle());
        record.setDescription(request.getDescription());
        record.setBloodPressure(request.getBloodPressure());
        record.setTemperature(request.getTemperature());
        record.setHeartRate(request.getHeartRate());
        record.setSymptoms(request.getSymptoms());
        record.setNotes(request.getNotes());
        // Nurse visits are observations only: no diagnosis or prescription.
        record.setDiagnosis("ENFERMERO".equals(role) ? null : request.getDiagnosis());
        record.setPrescription("ENFERMERO".equals(role) ? null : request.getPrescription());
        record.setCreatedAt(System.currentTimeMillis());
        record.setClientOpId(key);

        try {
            return dtoMapper.toMedicalRecordDto(medicalRecordRepository.saveAndFlush(record));
        } catch (DataIntegrityViolationException e) {
            Optional<MedicalRecord> replay = replayIfExists(key);
            if (replay.isPresent()) {
                return dtoMapper.toMedicalRecordDto(replay.get());
            }
            throw e;
        }
    }

    /** El registro clínico se asocia a una cita real del mismo paciente. */
    private void validateAppointment(Integer appointmentId, Integer patientId) {
        if (appointmentId == null) {
            return;
        }
        Appointment appointment = appointmentRepository.findById(appointmentId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La cita seleccionada no existe"));
        if (!appointment.getPatientId().equals(patientId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La cita seleccionada no pertenece al paciente");
        }
    }

    private Optional<MedicalRecord> replayIfExists(String key) {
        Optional<MedicalRecord> existing = medicalRecordRepository.findByClientOpId(key);
        if (existing.isEmpty()) {
            return existing;
        }
        MedicalRecord record = existing.get();
        if (!currentUser.id().equals(record.getCreatedById())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Esa operación pertenece a otro usuario");
        }
        return existing;
    }

    private static String normalizeKey(String clientOpId) {
        if (clientOpId == null || clientOpId.isBlank()) {
            return null;
        }
        String key = clientOpId.trim();
        if (key.length() > 64) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Clave de sincronización inválida");
        }
        return key;
    }

    @Override
    public void delete(Integer id) {
        if (!"DOCTOR".equals(currentUser.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo los doctores pueden eliminar registros médicos");
        }
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro médico no encontrado");
        }
        MedicalRecord record = medicalRecordRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Registro médico no encontrado"));
        medicalRecordRepository.delete(record);
    }

    private static String normalizeType(String type) {
        return type == null || type.isBlank() ? null : type.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static void validateVitals(MedicalRecordCreateDTO request) {
        String pressure = request.getBloodPressure();
        if (!isBlank(pressure) && !validPressure(pressure)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La presión arterial debe tener el formato 120/80");
        }
        String temperature = request.getTemperature();
        if (!isBlank(temperature)) {
            double value;
            try {
                value = Double.parseDouble(temperature.trim().replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La temperatura debe ser un número entre 30 y 45");
            }
            if (!Double.isFinite(value) || value < 30 || value > 45) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La temperatura debe ser un número entre 30 y 45");
            }
        }
        String heartRate = request.getHeartRate();
        if (!isBlank(heartRate)) {
            int value;
            try {
                value = Integer.parseInt(heartRate.trim());
            } catch (NumberFormatException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La frecuencia cardíaca debe estar entre 30 y 220");
            }
            if (value < 30 || value > 220) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La frecuencia cardíaca debe estar entre 30 y 220");
            }
        }
    }

    private static boolean validPressure(String value) {
        String[] parts = value.trim().split("/", -1);
        if (parts.length != 2) {
            return false;
        }
        try {
            int systolic = Integer.parseInt(parts[0].trim());
            int diastolic = Integer.parseInt(parts[1].trim());
            return systolic >= 70 && systolic <= 250 && diastolic >= 40 && diastolic <= 150;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
