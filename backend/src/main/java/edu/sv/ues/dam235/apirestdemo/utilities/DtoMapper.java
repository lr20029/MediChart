package edu.sv.ues.dam235.apirestdemo.utilities;

import edu.sv.ues.dam235.apirestdemo.dtos.AgendaSlotDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabOrderDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.LabResultItemDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.MedicalRecordDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.NextAppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.ScheduleDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.UserDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.UserSummaryDTO;
import edu.sv.ues.dam235.apirestdemo.entities.Appointment;
import edu.sv.ues.dam235.apirestdemo.entities.LabOrder;
import edu.sv.ues.dam235.apirestdemo.entities.LabResult;
import edu.sv.ues.dam235.apirestdemo.entities.MedicalRecord;
import edu.sv.ues.dam235.apirestdemo.entities.ScheduleSlot;
import edu.sv.ues.dam235.apirestdemo.entities.User;
import edu.sv.ues.dam235.apirestdemo.repositories.LabResultRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.UserRepository;
import org.springframework.stereotype.Component;

import java.util.List;

/** Central place for entity -&gt; DTO conversion. Never copies the password. */
@Component
public class DtoMapper {

    private final UserRepository userRepository;
    private final LabResultRepository labResultRepository;

    public DtoMapper(UserRepository userRepository, LabResultRepository labResultRepository) {
        this.userRepository = userRepository;
        this.labResultRepository = labResultRepository;
    }

    public UserDTO toUserDto(User user) {
        if (user == null) {
            return null;
        }
        return new UserDTO(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getSex(),
                user.getBirthDate(),
                user.getCode(),
                user.getBloodType(),
                user.getSpecialty(),
                user.getInstitution(),
                user.getRole(),
                user.getActive(),
                user.getAddress(),
                user.getServices()
        );
    }

    /** USER_SUMMARY: deliberate subset of UserDTO, without password or extra profile fields. */
    public UserSummaryDTO toUserSummaryDto(User user) {
        if (user == null) {
            return null;
        }
        return new UserSummaryDTO(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getCode(),
                user.getRole(),
                user.getSpecialty(),
                user.getInstitution(),
                user.getAddress(),
                user.getServices()
        );
    }

    public AgendaSlotDTO toAgendaSlotDto(Appointment appointment) {
        return new AgendaSlotDTO(
                appointment.getId(),
                appointment.getPatientId(),
                appointment.getScheduledAt(),
                displayName(appointment.getPatientId(), "Paciente"),
                appointment.getReason(),
                appointment.getStatus()
        );
    }

    public NextAppointmentDTO toNextAppointmentDto(Appointment appointment) {
        User staff = findUser(appointment.getStaffId());
        return new NextAppointmentDTO(
                appointment.getId(),
                appointment.getScheduledAt(),
                staff == null ? "Personal MediChart" : staff.getFullName(),
                staff == null ? null : staff.getSpecialty(),
                appointment.getPlace(),
                appointment.getStatus()
        );
    }

    public AppointmentDTO toAppointmentDto(Appointment appointment) {
        User patient = findUser(appointment.getPatientId());
        User staff = findUser(appointment.getStaffId());
        return new AppointmentDTO(
                appointment.getId(),
                appointment.getPatientId(),
                appointment.getStaffId(),
                appointment.getScheduledAt(),
                patient == null ? "Paciente" : patient.getFullName(),
                staff == null ? "Personal MediChart" : staff.getFullName(),
                staff == null ? null : staff.getSpecialty(),
                appointment.getReason(),
                appointment.getPlace(),
                appointment.getStatus()
        );
    }

    public LabOrderDTO toLabOrderDto(LabOrder order) {
        User patient = findUser(order.getPatientId());
        User orderedBy = findUser(order.getOrderedById());
        return new LabOrderDTO(
                order.getId(),
                patient == null ? "Paciente" : patient.getFullName(),
                order.getExamName(),
                order.getStatus(),
                order.getNote(),
                orderedBy == null ? "Personal MediChart" : orderedBy.getFullName(),
                order.getLabName(),
                order.getCreatedAt(),
                order.isAuthorized(),
                order.getPatientId(),
                order.getOrderedById(),
                order.getUpdatedAt(),
                toResultItems(order.getId())
        );
    }

    private List<LabResultItemDTO> toResultItems(Integer orderId) {
        if (orderId == null) {
            return List.of();
        }
        return labResultRepository.findByOrderIdOrderByIdAsc(orderId).stream()
                .map(this::toResultItemDto)
                .toList();
    }

    private LabResultItemDTO toResultItemDto(LabResult result) {
        return new LabResultItemDTO(result.getKey(), result.getValue());
    }

    public MedicalRecordDTO toMedicalRecordDto(MedicalRecord record) {
        return new MedicalRecordDTO(
                record.getId(),
                record.getPatientId(),
                displayName(record.getPatientId(), "Paciente"),
                record.getCreatedById(),
                displayName(record.getCreatedById(), "Personal MediChart"),
                record.getAppointmentId(),
                record.getType(),
                record.getTitle(),
                record.getDescription(),
                record.getBloodPressure(),
                record.getTemperature(),
                record.getHeartRate(),
                record.getSymptoms(),
                record.getNotes(),
                record.getDiagnosis(),
                record.getPrescription(),
                record.getCreatedAt()
        );
    }

    public ScheduleDTO toScheduleDto(ScheduleSlot slot) {
        return new ScheduleDTO(
                slot.getId(),
                slot.getDoctorId(),
                displayName(slot.getDoctorId(), "Doctor"),
                slot.getStartAt(),
                slot.getEndAt(),
                slot.getStatus(),
                slot.getUpdatedAt()
        );
    }

    private User findUser(Integer id) {
        return id == null ? null : userRepository.findById(id).orElse(null);
    }

    private String displayName(Integer id, String fallback) {
        User user = findUser(id);
        if (user != null && user.getFullName() != null && !user.getFullName().isBlank()) {
            return user.getFullName();
        }
        return fallback + (id == null ? "" : " #" + id);
    }
}
