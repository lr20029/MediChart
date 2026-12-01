package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.AgendaSlotDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentRescheduleDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentStatsDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.NextAppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.entities.Appointment;
import edu.sv.ues.dam235.apirestdemo.repositories.AppointmentRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.ScheduleSlotRepository;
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
    private static final String STATUS_OCUPADO = "OCUPADO";
    private static final String STATUS_DISPONIBLE = "DISPONIBLE";
    private static final List<String> PENDING_STATUSES = List.of(STATUS_PENDIENTE);

    private final AppointmentRepository appointmentRepository;
    private final ScheduleSlotRepository scheduleSlotRepository;
    private final DtoMapper dtoMapper;
    private final CurrentUser currentUser;

    public AppointmentServicesImpl(AppointmentRepository appointmentRepository,
                                   ScheduleSlotRepository scheduleSlotRepository,
                                   DtoMapper dtoMapper,
                                   CurrentUser currentUser) {
        this.appointmentRepository = appointmentRepository;
        this.scheduleSlotRepository = scheduleSlotRepository;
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
        // Se permite agendar en horarios ya ocupados o no ofertados: la sobreposición
        // sólo se valida al reagendar, para liberar correctamente el horario anterior.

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
            Appointment saved = appointmentRepository.saveAndFlush(appointment);
            setSlotStatus(saved.getStaffId(), saved.getScheduledAt(), STATUS_OCUPADO);
            return dtoMapper.toAppointmentDto(saved);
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
            long at = appointment.getScheduledAt();
            Integer staffId = appointment.getStaffId();
            appointment.setStatus(STATUS_CANCELADA);
            Appointment saved = appointmentRepository.save(appointment);
            // El bloque vuelve a estar disponible sólo si nadie más lo ocupa.
            if (!appointmentRepository.existsByStaffIdAndScheduledAtAndStatusNot(
                    staffId, at, STATUS_CANCELADA)) {
                setSlotStatus(staffId, at, STATUS_DISPONIBLE);
            }
            return dtoMapper.toAppointmentDto(saved);
        }).orElse(null);
    }

    @Override
    public AppointmentDTO reschedule(Integer id, AppointmentRescheduleDTO request) {
        if ("LABORATORIO".equals(currentUser.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para reagendar citas");
        }
        if (id == null) {
            return null;
        }
        Appointment appointment = appointmentRepository.findById(id).orElse(null);
        if (appointment == null) {
            return null;
        }
        if (STATUS_CANCELADA.equals(appointment.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede reagendar una cita cancelada");
        }
        if (request == null || request.getScheduledAt() <= System.currentTimeMillis()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La nueva fecha y hora deben ser futuras");
        }
        long newAt = request.getScheduledAt();
        long oldAt = appointment.getScheduledAt();
        Integer staffId = appointment.getStaffId();
        if (appointmentRepository.existsByStaffIdAndScheduledAtAndStatusNotAndIdNot(
                staffId, newAt, STATUS_CANCELADA, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ese horario ya está ocupado");
        }
        if (appointmentRepository.existsByPatientIdAndScheduledAtAndStatusNotAndIdNot(
                appointment.getPatientId(), newAt, STATUS_CANCELADA, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El paciente ya tiene una cita en ese horario");
        }
        appointment.setScheduledAt(newAt);
        if (request.getReason() != null && !request.getReason().isBlank()) {
            appointment.setReason(request.getReason());
        }
        Appointment saved = appointmentRepository.save(appointment);
        setSlotStatus(staffId, newAt, STATUS_OCUPADO);
        if (oldAt != newAt && !appointmentRepository.existsByStaffIdAndScheduledAtAndStatusNot(
                staffId, oldAt, STATUS_CANCELADA)) {
            setSlotStatus(staffId, oldAt, STATUS_DISPONIBLE);
        }
        return dtoMapper.toAppointmentDto(saved);
    }

    /** Sincroniza el estado del bloque horario con las citas vigentes. */
    private void setSlotStatus(Integer doctorId, long at, String status) {
        if (doctorId == null) {
            return;
        }
        scheduleSlotRepository
                .findFirstByDoctorIdAndStartAtLessThanEqualAndEndAtGreaterThan(doctorId, at, at)
                .ifPresent(slot -> {
                    slot.setStatus(status);
                    scheduleSlotRepository.save(slot);
                });
    }
}
