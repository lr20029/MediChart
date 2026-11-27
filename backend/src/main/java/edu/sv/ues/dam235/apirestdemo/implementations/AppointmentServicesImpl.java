package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.AgendaSlotDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentStatsDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.NextAppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.entities.Appointment;
import edu.sv.ues.dam235.apirestdemo.repositories.AppointmentRepository;
import edu.sv.ues.dam235.apirestdemo.services.AppointmentServices;
import edu.sv.ues.dam235.apirestdemo.utilities.CurrentUser;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Service
public class AppointmentServicesImpl implements AppointmentServices {

    private static final String STATUS_CONFIRMADA = "CONFIRMADA";
    private static final String STATUS_PENDIENTE = "PENDIENTE";
    private static final String STATUS_CANCELADA = "CANCELADA";
    private static final List<String> PENDING_STATUSES = List.of(STATUS_PENDIENTE);

    private final AppointmentRepository appointmentRepository;
    private final DtoMapper dtoMapper;
    private final CurrentUser currentUser;

    public AppointmentServicesImpl(AppointmentRepository appointmentRepository,
                                   DtoMapper dtoMapper,
                                   CurrentUser currentUser) {
        this.appointmentRepository = appointmentRepository;
        this.dtoMapper = dtoMapper;
        this.currentUser = currentUser;
    }

    @Override
    public List<AppointmentDTO> list(Integer patientId, Integer staffId, Long from, Long to) {
        long fromMs = from == null ? Long.MIN_VALUE : from;
        long toMs = to == null ? Long.MAX_VALUE : to;
        return appointmentRepository.findAll(Sort.by(Sort.Direction.ASC, "scheduledAt")).stream()
                .filter(appointment -> patientId == null || patientId.equals(appointment.getPatientId()))
                .filter(appointment -> staffId == null || staffId.equals(appointment.getStaffId()))
                .filter(appointment -> appointment.getScheduledAt() >= fromMs)
                .filter(appointment -> appointment.getScheduledAt() <= toMs)
                .map(dtoMapper::toAppointmentDto)
                .toList();
    }

    @Override
    public List<AgendaSlotDTO> agenda(Integer staffId, long from, long to) {
        if (staffId == null) {
            return List.of();
        }
        return appointmentRepository
                .findByStaffIdAndScheduledAtBetweenOrderByScheduledAtAsc(staffId, from, to)
                .stream().map(dtoMapper::toAgendaSlotDto).toList();
    }

    @Override
    public NextAppointmentDTO next(Integer patientId, long from) {
        if (patientId == null) {
            return null;
        }
        return appointmentRepository
                .findFirstByPatientIdAndScheduledAtGreaterThanEqualAndStatusOrderByScheduledAtAsc(
                        patientId, from, STATUS_CONFIRMADA)
                .map(dtoMapper::toNextAppointmentDto)
                .orElse(null);
    }

    @Override
    public AppointmentStatsDTO counts(Integer staffId, long from, long to, Integer patientId) {
        int total = 0;
        int pending = 0;
        int patientTotal = 0;

        if (staffId != null) {
            total = appointmentRepository.countByStaffIdAndScheduledAtBetween(staffId, from, to);
            pending = appointmentRepository.countByStaffIdAndScheduledAtBetweenAndStatusIn(
                    staffId, from, to, PENDING_STATUSES);
        }
        if (patientId != null) {
            patientTotal = appointmentRepository.countByPatientIdAndScheduledAtBetween(patientId, from, to);
        }
        return new AppointmentStatsDTO(total, pending, patientTotal);
    }

    @Override
    public AppointmentDTO create(AppointmentCreateDTO request, String clientOpId) {
        if ("LABORATORIO".equals(currentUser.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para crear citas");
        }
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos de cita inválidos");
        }
        String key = normalizeKey(clientOpId);
        if (key != null) {
            Optional<Appointment> replay = replayIfExists(key);
            if (replay.isPresent()) {
                return dtoMapper.toAppointmentDto(replay.get());
            }
        }
        if (request.getPatientId() == null || request.getStaffId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Paciente y personal son obligatorios");
        }

        long scheduledAt = request.getScheduledAt();
        if (scheduledAt <= System.currentTimeMillis()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fecha y la hora deben ser futuras");
        }
        if (appointmentRepository.existsByPatientIdAndScheduledAtAndStatusNot(
                request.getPatientId(), scheduledAt, STATUS_CANCELADA)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El paciente ya tiene una cita en ese horario");
        }
        if (appointmentRepository.existsByStaffIdAndScheduledAtAndStatusNot(
                request.getStaffId(), scheduledAt, STATUS_CANCELADA)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El personal ya tiene una cita en ese horario");
        }

        Appointment appointment = new Appointment();
        appointment.setPatientId(request.getPatientId());
        appointment.setStaffId(request.getStaffId());
        appointment.setScheduledAt(scheduledAt);
        appointment.setReason(request.getReason());
        appointment.setPlace(request.getPlace());
        appointment.setStatus(request.getStatus() == null || request.getStatus().isBlank()
                ? STATUS_PENDIENTE : request.getStatus());
        appointment.setClientOpId(key);
        try {
            return dtoMapper.toAppointmentDto(appointmentRepository.saveAndFlush(appointment));
        } catch (DataIntegrityViolationException e) {
            // Another concurrent retry won: return the original instead of a duplicate.
            Optional<Appointment> replay = replayIfExists(key);
            if (replay.isPresent()) {
                return dtoMapper.toAppointmentDto(replay.get());
            }
            throw e;
        }
    }

    private Optional<Appointment> replayIfExists(String key) {
        Optional<Appointment> existing = appointmentRepository.findByClientOpId(key);
        if (existing.isEmpty()) {
            return existing;
        }
        Integer me = currentUser.id();
        Appointment appointment = existing.get();
        if (!me.equals(appointment.getPatientId()) && !me.equals(appointment.getStaffId())) {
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
    public AppointmentDTO cancel(Integer id) {
        if (id == null) {
            return null;
        }
        return appointmentRepository.findById(id).map(appointment -> {
            appointment.setStatus(STATUS_CANCELADA);
            return dtoMapper.toAppointmentDto(appointmentRepository.save(appointment));
        }).orElse(null);
    }
}
