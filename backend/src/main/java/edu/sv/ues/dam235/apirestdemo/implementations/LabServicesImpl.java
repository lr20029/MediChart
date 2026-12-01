package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.AuthorizeLabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultItemDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabStatsDTO;
import edu.sv.ues.dam235.apirestdemo.entities.LabOrder;
import edu.sv.ues.dam235.apirestdemo.entities.LabResult;
import edu.sv.ues.dam235.apirestdemo.entities.User;
import edu.sv.ues.dam235.apirestdemo.repositories.LabOrderRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.LabResultRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.UserRepository;
import edu.sv.ues.dam235.apirestdemo.services.LabServices;
import edu.sv.ues.dam235.apirestdemo.utilities.CurrentUser;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class LabServicesImpl implements LabServices {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 200;
    private static final String STATUS_PENDIENTE = "PENDIENTE";
    private static final String STATUS_MUESTRA_RECIBIDA = "MUESTRA_RECIBIDA";

    private final LabOrderRepository labOrderRepository;
    private final LabResultRepository labResultRepository;
    private final UserRepository userRepository;
    private final DtoMapper dtoMapper;
    private final CurrentUser currentUser;

    public LabServicesImpl(LabOrderRepository labOrderRepository,
                           LabResultRepository labResultRepository,
                           UserRepository userRepository,
                           DtoMapper dtoMapper,
                           CurrentUser currentUser) {
        this.labOrderRepository = labOrderRepository;
        this.labResultRepository = labResultRepository;
        this.userRepository = userRepository;
        this.dtoMapper = dtoMapper;
        this.currentUser = currentUser;
    }

    @Override
    public LabStatsDTO stats(Integer doctorId, long since) {
        // Pacientes y doctores también deben ver las órdenes nuevas sin autorizar;
        // el laboratorio sólo puede trabajar con las ya autorizadas.
        boolean includeNew = !"LABORATORIO".equals(currentUser.role());
        int pending = includeNew
                ? labOrderRepository.countByStatus("PENDIENTE")
                : labOrderRepository.countByStatusAndAuthorizedTrue("PENDIENTE");
        int inProcess = includeNew
                ? labOrderRepository.countByStatus("EN_PROCESO")
                : labOrderRepository.countByStatusAndAuthorizedTrue("EN_PROCESO");
        int recent = doctorId == null
                ? (includeNew ? labOrderRepository.countByCreatedAtGreaterThanEqual(since)
                        : labOrderRepository.countByCreatedAtGreaterThanEqualAndAuthorizedTrue(since))
                : (includeNew ? labOrderRepository.countByOrderedByIdAndCreatedAtGreaterThanEqual(doctorId, since)
                        : labOrderRepository.countByOrderedByIdAndCreatedAtGreaterThanEqualAndAuthorizedTrue(doctorId, since));
        return new LabStatsDTO(pending, inProcess, recent);
    }

    @Override
    public List<LabOrderDTO> recent(Integer limit, Integer patientId, Integer doctorId) {
        int size = limit == null || limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        Pageable pageable = PageRequest.of(0, size);

        boolean includeNew = !"LABORATORIO".equals(currentUser.role());
        List<LabOrder> orders;
        if (patientId != null && doctorId != null) {
            orders = includeNew
                    ? labOrderRepository.findByPatientIdAndOrderedByIdOrderByCreatedAtDesc(
                            patientId, doctorId, pageable)
                    : labOrderRepository.findByPatientIdAndOrderedByIdAndAuthorizedTrueOrderByCreatedAtDesc(
                            patientId, doctorId, pageable);
        } else if (patientId != null) {
            orders = includeNew
                    ? labOrderRepository.findByPatientIdOrderByCreatedAtDesc(patientId, pageable)
                    : labOrderRepository.findByPatientIdAndAuthorizedTrueOrderByCreatedAtDesc(patientId, pageable);
        } else if (doctorId != null) {
            orders = includeNew
                    ? labOrderRepository.findByOrderedByIdOrderByCreatedAtDesc(doctorId, pageable)
                    : labOrderRepository.findByOrderedByIdAndAuthorizedTrueOrderByCreatedAtDesc(doctorId, pageable);
        } else {
            orders = includeNew
                    ? labOrderRepository.findByOrderByCreatedAtDesc(pageable)
                    : labOrderRepository.findByAuthorizedTrueOrderByCreatedAtDesc(pageable);
        }
        return orders.stream().map(dtoMapper::toLabOrderDto).toList();
    }

    @Override
    public LabOrderDTO create(LabOrderCreateDTO request, String clientOpId) {
        String role = currentUser.role();
        if (!"DOCTOR".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo los doctores pueden solicitar exámenes de laboratorio");
        }
        if (request == null || request.getPatientId() == null || isBlank(request.getExamName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El paciente y el examen son obligatorios");
        }
        String key = normalizeKey(clientOpId);
        if (key != null) {
            Optional<LabOrder> replay = replayIfExists(key);
            if (replay.isPresent()) {
                return dtoMapper.toLabOrderDto(replay.get());
            }
        }
        User patient = userRepository.findById(request.getPatientId()).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "El paciente seleccionado no existe"));
        if (!"PACIENTE".equals(patient.getRole())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El usuario seleccionado no es un paciente");
        }
        Integer orderedBy = currentUser.id();
        if (orderedBy == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para crear órdenes de laboratorio");
        }

        long now = System.currentTimeMillis();
        LabOrder order = new LabOrder();
        order.setPatientId(request.getPatientId());
        order.setOrderedById(orderedBy);
        order.setExamName(request.getExamName().trim());
        order.setNote(request.getNote());
        order.setStatus(STATUS_PENDIENTE);
        order.setAuthorized(false);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        order.setClientOpId(key);
        try {
            return dtoMapper.toLabOrderDto(labOrderRepository.saveAndFlush(order));
        } catch (DataIntegrityViolationException e) {
            Optional<LabOrder> replay = replayIfExists(key);
            if (replay.isPresent()) {
                return dtoMapper.toLabOrderDto(replay.get());
            }
            throw e;
        }
    }

    @Override
    public LabOrderDTO authorize(Integer id, AuthorizeLabOrderDTO request, Long expectedUpdatedAt) {
        String role = currentUser.role();
        if ("LABORATORIO".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "El laboratorio no puede autorizar órdenes");
        }
        if (!"PACIENTE".equals(role) && !"DOCTOR".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para autorizar esta orden");
        }
        LabOrder order = findOrder(id);
        if ("PACIENTE".equals(role) && !Objects.equals(order.getPatientId(), currentUser.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para autorizar esta orden");
        }
        validateVersion(order, expectedUpdatedAt);
        if (order.isAuthorized() && !isBlank(order.getLabName())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Esta orden ya tiene un laboratorio asignado. No se puede revocar la autorización ni cambiar de laboratorio.");
        }
        if (request != null) {
            if (Boolean.FALSE.equals(request.getAuthorized()) && order.isAuthorized()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "No se puede revocar una orden ya autorizada");
            }
            if (request.getLabName() != null && !request.getLabName().isBlank()) {
                order.setLabName(request.getLabName());
            }
            order.setAuthorized(request.getAuthorized() == null || request.getAuthorized());
        }
        return dtoMapper.toLabOrderDto(labOrderRepository.save(order));
    }

    @Override
    public LabOrderDTO saveResult(Integer id, LabResultDTO request, Long expectedUpdatedAt) {
        if (!"LABORATORIO".equals(currentUser.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Orden no autorizada para este laboratorio");
        }
        LabOrder order = findOrder(id);
        if (!order.isAuthorized()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Orden no autorizada para este laboratorio");
        }
        validateVersion(order, expectedUpdatedAt);
        String newStatus = request == null ? null : request.getStatus();
        String newNote = request == null ? null : request.getNote();
        if ("DISPONIBLE".equals(newStatus) && (newNote == null || newNote.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Escribe el resultado del examen");
        }
        if (newNote != null && newNote.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El resultado no puede superar los 500 caracteres");
        }
        if (request != null) {
            if (request.getStatus() != null && !request.getStatus().isBlank()) {
                order.setStatus(request.getStatus());
            }
            if (request.getNote() != null) {
                order.setNote(request.getNote());
            }
        }
        return dtoMapper.toLabOrderDto(labOrderRepository.save(order));
    }

    @Override
    public LabOrderDTO saveResults(Integer id, List<LabResultItemDTO> results, Long expectedUpdatedAt) {
        if (!"LABORATORIO".equals(currentUser.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el laboratorio puede registrar resultados");
        }
        LabOrder order = findOrder(id);
        if (!order.isAuthorized()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Orden no autorizada para este laboratorio");
        }
        validateVersion(order, expectedUpdatedAt);
        if (results == null || results.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Registra al menos un resultado");
        }

        List<LabResult> rows = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        for (LabResultItemDTO item : results) {
            if (item == null || isBlank(item.getKey()) || isBlank(item.getValue())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La clave y el valor del resultado son obligatorios");
            }
            String key = item.getKey().trim();
            String value = item.getValue().trim();
            if (key.length() > 100 || value.length() > 300) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "El resultado clave-valor es demasiado largo");
            }
            LabResult row = new LabResult();
            row.setOrderId(order.getId());
            row.setKey(key);
            row.setValue(value);
            rows.add(row);
            if (summary.length() > 0) {
                summary.append(" | ");
            }
            summary.append(key).append(": ").append(value);
        }
        if (summary.length() > 500) {
            summary.setLength(497);
            summary.append("...");
        }

        labResultRepository.deleteByOrderId(order.getId());
        labResultRepository.saveAll(rows);
        order.setNote(summary.toString());
        order.setStatus(STATUS_MUESTRA_RECIBIDA);
        return dtoMapper.toLabOrderDto(labOrderRepository.save(order));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalizeKey(String clientOpId) {
        if (isBlank(clientOpId)) {
            return null;
        }
        String key = clientOpId.trim();
        if (key.length() > 64) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Clave de sincronización inválida");
        }
        return key;
    }

    private Optional<LabOrder> replayIfExists(String key) {
        Optional<LabOrder> existing = labOrderRepository.findByClientOpId(key);
        if (existing.isEmpty()) {
            return existing;
        }
        Integer me = currentUser.id();
        LabOrder order = existing.get();
        if (!Objects.equals(me, order.getOrderedById()) && !Objects.equals(me, order.getPatientId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Esa operación pertenece a otro usuario");
        }
        return existing;
    }

    /** expectedUpdatedAt 0 o null desactiva la comprobación (compatibilidad con clientes actuales). */
    private static void validateVersion(LabOrder order, Long expectedUpdatedAt) {
        if (expectedUpdatedAt != null && expectedUpdatedAt > 0
                && expectedUpdatedAt != order.getUpdatedAt()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La orden cambió en el servidor. Revisa los datos antes de reintentar.");
        }
    }

    private LabOrder findOrder(Integer id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Orden de laboratorio no encontrada");
        }
        return labOrderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Orden de laboratorio no encontrada"));
    }
}
