package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.ScheduleCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.ScheduleDTO;
import edu.sv.ues.dam235.apirestdemo.entities.ScheduleSlot;
import edu.sv.ues.dam235.apirestdemo.repositories.ScheduleSlotRepository;
import edu.sv.ues.dam235.apirestdemo.services.ScheduleServices;
import edu.sv.ues.dam235.apirestdemo.utilities.CurrentUser;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class ScheduleServicesImpl implements ScheduleServices {

    private static final String STATUS_AVAILABLE = "DISPONIBLE";

    private final ScheduleSlotRepository scheduleSlotRepository;
    private final DtoMapper dtoMapper;
    private final CurrentUser currentUser;

    public ScheduleServicesImpl(ScheduleSlotRepository scheduleSlotRepository,
                                DtoMapper dtoMapper,
                                CurrentUser currentUser) {
        this.scheduleSlotRepository = scheduleSlotRepository;
        this.dtoMapper = dtoMapper;
        this.currentUser = currentUser;
    }

    @Override
    public List<ScheduleDTO> list(Integer doctorId) {
        return scheduleSlotRepository.findAll(Sort.by(Sort.Direction.ASC, "startAt")).stream()
                .filter(slot -> doctorId == null || doctorId.equals(slot.getDoctorId()))
                .map(dtoMapper::toScheduleDto)
                .toList();
    }

    @Override
    public ScheduleDTO create(ScheduleCreateDTO request, String clientOpId) {
        if (request == null || !"DOCTOR".equals(currentUser.role())
                || !Objects.equals(request.getDoctorId(), currentUser.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para gestionar este horario");
        }
        String key = normalizeKey(clientOpId);
        if (key != null) {
            Optional<ScheduleSlot> replay = replayIfExists(key);
            if (replay.isPresent()) {
                return dtoMapper.toScheduleDto(replay.get());
            }
        }
        if (request.getEndAt() <= request.getStartAt()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El horario debe terminar después de iniciar");
        }
        if (request.getStartAt() <= System.currentTimeMillis()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fecha y la hora deben ser futuras");
        }
        boolean overlaps = scheduleSlotRepository.findByDoctorIdOrderByStartAtAsc(request.getDoctorId())
                .stream()
                .anyMatch(slot -> slot.getStartAt() < request.getEndAt()
                        && slot.getEndAt() > request.getStartAt());
        if (overlaps) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya existe un horario que se cruza con ese rango");
        }

        ScheduleSlot slot = new ScheduleSlot();
        slot.setDoctorId(request.getDoctorId());
        slot.setStartAt(request.getStartAt());
        slot.setEndAt(request.getEndAt());
        slot.setStatus(STATUS_AVAILABLE);
        slot.setClientOpId(key);
        try {
            return dtoMapper.toScheduleDto(scheduleSlotRepository.saveAndFlush(slot));
        } catch (DataIntegrityViolationException e) {
            Optional<ScheduleSlot> replay = replayIfExists(key);
            if (replay.isPresent()) {
                return dtoMapper.toScheduleDto(replay.get());
            }
            throw e;
        }
    }

    private Optional<ScheduleSlot> replayIfExists(String key) {
        Optional<ScheduleSlot> existing = scheduleSlotRepository.findByClientOpId(key);
        if (existing.isEmpty()) {
            return existing;
        }
        if (!Objects.equals(currentUser.id(), existing.get().getDoctorId())) {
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
    public void delete(Integer id, Long expectedUpdatedAt) {
        if (!"DOCTOR".equals(currentUser.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para eliminar este horario");
        }
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Horario no encontrado");
        }
        ScheduleSlot slot = scheduleSlotRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Horario no encontrado"));
        if (!Objects.equals(slot.getDoctorId(), currentUser.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para eliminar este horario");
        }
        if (expectedUpdatedAt != null && expectedUpdatedAt > 0
                && expectedUpdatedAt != slot.getUpdatedAt()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El horario cambió en el servidor");
        }
        scheduleSlotRepository.delete(slot);
    }
}
