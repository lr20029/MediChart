package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.AuthorizeLabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabStatsDTO;
import edu.sv.ues.dam235.apirestdemo.entities.LabOrder;
import edu.sv.ues.dam235.apirestdemo.repositories.LabOrderRepository;
import edu.sv.ues.dam235.apirestdemo.services.LabServices;
import edu.sv.ues.dam235.apirestdemo.utilities.CurrentUser;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

@Service
public class LabServicesImpl implements LabServices {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 200;

    private final LabOrderRepository labOrderRepository;
    private final DtoMapper dtoMapper;
    private final CurrentUser currentUser;

    public LabServicesImpl(LabOrderRepository labOrderRepository,
                           DtoMapper dtoMapper,
                           CurrentUser currentUser) {
        this.labOrderRepository = labOrderRepository;
        this.dtoMapper = dtoMapper;
        this.currentUser = currentUser;
    }

    @Override
    public LabStatsDTO stats(Integer doctorId, long since) {
        int pending = labOrderRepository.countByStatusAndAuthorizedTrue("PENDIENTE");
        int inProcess = labOrderRepository.countByStatusAndAuthorizedTrue("EN_PROCESO");
        // "recent" is the only counter narrowed by doctorId: when the doctor is
        // supplied it counts that doctor's authorized orders created at/after `since`.
        int recent = doctorId == null
                ? labOrderRepository.countByCreatedAtGreaterThanEqualAndAuthorizedTrue(since)
                : labOrderRepository.countByOrderedByIdAndCreatedAtGreaterThanEqualAndAuthorizedTrue(doctorId, since);
        return new LabStatsDTO(pending, inProcess, recent);
    }

    @Override
    public List<LabOrderDTO> recent(Integer limit, Integer patientId, Integer doctorId) {
        int size = limit == null || limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        Pageable pageable = PageRequest.of(0, size);

        List<LabOrder> orders;
        if (patientId != null && doctorId != null) {
            orders = labOrderRepository.findByPatientIdAndOrderedByIdAndAuthorizedTrueOrderByCreatedAtDesc(
                    patientId, doctorId, pageable);
        } else if (patientId != null) {
            orders = labOrderRepository.findByPatientIdAndAuthorizedTrueOrderByCreatedAtDesc(patientId, pageable);
        } else if (doctorId != null) {
            orders = labOrderRepository.findByOrderedByIdAndAuthorizedTrueOrderByCreatedAtDesc(doctorId, pageable);
        } else {
            orders = labOrderRepository.findByAuthorizedTrueOrderByCreatedAtDesc(pageable);
        }
        return orders.stream().map(dtoMapper::toLabOrderDto).toList();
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
        if (request != null) {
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
