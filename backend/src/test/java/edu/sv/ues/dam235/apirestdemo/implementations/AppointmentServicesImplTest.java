package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentRescheduleDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentStatusDTO;
import edu.sv.ues.dam235.apirestdemo.entities.Appointment;
import edu.sv.ues.dam235.apirestdemo.entities.ScheduleSlot;
import edu.sv.ues.dam235.apirestdemo.repositories.AppointmentRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.ScheduleSlotRepository;
import edu.sv.ues.dam235.apirestdemo.utilities.CurrentUser;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentServicesImplTest {

    private static final int APPOINTMENT_ID = 1;
    private static final int PATIENT_ID = 10;
    private static final int STAFF_ID = 20;
    private static final long AT = 4_000_000_000_000L;
    private static final long NEW_AT = AT + 3_600_000L;

    @Mock
    private AppointmentRepository appointmentRepository;
    @Mock
    private ScheduleSlotRepository scheduleSlotRepository;
    @Mock
    private DtoMapper dtoMapper;
    @Mock
    private CurrentUser currentUser;

    private AppointmentServicesImpl services;

    @BeforeEach
    void setUp() {
        services = new AppointmentServicesImpl(
                appointmentRepository, scheduleSlotRepository, dtoMapper, currentUser);
    }

    @Test
    void createAlwaysStartsPendingAndUsesAvailableExactSlotForPatient() {
        when(currentUser.role()).thenReturn("PACIENTE");
        when(currentUser.id()).thenReturn(PATIENT_ID);
        when(scheduleSlotRepository.findFirstByDoctorIdAndStartAt(STAFF_ID, AT))
                .thenReturn(Optional.of(slot(AT, "DISPONIBLE")));
        when(appointmentRepository.saveAndFlush(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        services.create(createRequest(AT, "FINALIZADA"), null);

        ArgumentCaptor<Appointment> captor = ArgumentCaptor.forClass(Appointment.class);
        verify(appointmentRepository).saveAndFlush(captor.capture());
        assertEquals("PENDIENTE", captor.getValue().getStatus());
        assertEquals(AT, captor.getValue().getScheduledAt());
        verify(scheduleSlotRepository).lockContainingSlots(STAFF_ID, AT);
    }

    @Test
    void createRejectsActiveAppointmentForSameStaffAtSameTime() {
        when(currentUser.role()).thenReturn("DOCTOR");
        when(appointmentRepository.existsByStaffIdAndScheduledAtAndStatusNot(
                STAFF_ID, AT, "CANCELADA")).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.create(createRequest(AT, "PENDIENTE"), null));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(appointmentRepository, never()).saveAndFlush(any(Appointment.class));
    }

    @Test
    void createRejectsActiveAppointmentForSamePatientAtSameTime() {
        when(currentUser.role()).thenReturn("ENFERMERO");
        when(appointmentRepository.existsByPatientIdAndScheduledAtAndStatusNot(
                PATIENT_ID, AT, "CANCELADA")).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.create(createRequest(AT, "PENDIENTE"), null));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(appointmentRepository, never()).saveAndFlush(any(Appointment.class));
    }

    @Test
    void patientCreateRejectsUnofferedOrUnavailableSlot() {
        when(currentUser.role()).thenReturn("PACIENTE");
        when(currentUser.id()).thenReturn(PATIENT_ID);
        when(scheduleSlotRepository.findFirstByDoctorIdAndStartAt(STAFF_ID, AT))
                .thenReturn(Optional.empty());

        ResponseStatusException unoffered = assertThrows(ResponseStatusException.class,
                () -> services.create(createRequest(AT, "PENDIENTE"), null));
        assertEquals(HttpStatus.BAD_REQUEST, unoffered.getStatusCode());

        when(scheduleSlotRepository.findFirstByDoctorIdAndStartAt(STAFF_ID, AT))
                .thenReturn(Optional.of(slot(AT, "OCUPADO")));
        ResponseStatusException unavailable = assertThrows(ResponseStatusException.class,
                () -> services.create(createRequest(AT, "PENDIENTE"), null));
        assertEquals(HttpStatus.CONFLICT, unavailable.getStatusCode());
        verify(appointmentRepository, never()).saveAndFlush(any(Appointment.class));
    }

    @Test
    void patientCannotCreateAppointmentForAnotherPatient() {
        when(currentUser.role()).thenReturn("PACIENTE");
        when(currentUser.id()).thenReturn(PATIENT_ID + 1);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.create(createRequest(AT, "PENDIENTE"), null));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(appointmentRepository, never()).saveAndFlush(any(Appointment.class));
    }

    @Test
    void staffCanCreateAtCustomFreeTime() {
        when(currentUser.role()).thenReturn("DOCTOR");
        when(appointmentRepository.saveAndFlush(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        services.create(createRequest(AT, "CONFIRMADA"), null);

        verify(scheduleSlotRepository, never())
                .findFirstByDoctorIdAndStartAt(any(), anyLong());
        ArgumentCaptor<Appointment> captor = ArgumentCaptor.forClass(Appointment.class);
        verify(appointmentRepository).saveAndFlush(captor.capture());
        assertEquals("PENDIENTE", captor.getValue().getStatus());
    }

    @Test
    void statusConfirmsThenFinalizesInOrder() {
        Appointment appointment = appointment("PENDIENTE");
        when(currentUser.role()).thenReturn("DOCTOR");
        when(currentUser.id()).thenReturn(STAFF_ID);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("CONFIRMADA"));
        assertEquals("CONFIRMADA", appointment.getStatus());
        services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("FINALIZADA"));
        assertEquals("FINALIZADA", appointment.getStatus());

        verify(appointmentRepository, times(2)).save(appointment);
        verify(scheduleSlotRepository, never()).save(any(ScheduleSlot.class));
    }

    @Test
    void statusWithSameTargetIsIdempotent() {
        Appointment appointment = appointment("CONFIRMADA");
        when(currentUser.role()).thenReturn("DOCTOR");
        when(currentUser.id()).thenReturn(STAFF_ID);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));

        services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("CONFIRMADA"));

        assertEquals("CONFIRMADA", appointment.getStatus());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    void statusRejectsJumpBackwardAndUnknownTarget() {
        Appointment appointment = appointment("PENDIENTE");
        when(currentUser.role()).thenReturn("DOCTOR");
        when(currentUser.id()).thenReturn(STAFF_ID);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));

        ResponseStatusException jump = assertThrows(ResponseStatusException.class,
                () -> services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("FINALIZADA")));
        assertEquals(HttpStatus.CONFLICT, jump.getStatusCode());

        appointment.setStatus("CONFIRMADA");
        ResponseStatusException backward = assertThrows(ResponseStatusException.class,
                () -> services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("PENDIENTE")));
        assertEquals(HttpStatus.CONFLICT, backward.getStatusCode());

        ResponseStatusException unknown = assertThrows(ResponseStatusException.class,
                () -> services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("OTRO")));
        assertEquals(HttpStatus.CONFLICT, unknown.getStatusCode());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    void assignedNurseCanConfirmAndFinalizeAppointment() {
        Appointment appointment = appointment("PENDIENTE");
        when(currentUser.role()).thenReturn("ENFERMERO");
        when(currentUser.id()).thenReturn(STAFF_ID);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("CONFIRMADA"));
        assertEquals("CONFIRMADA", appointment.getStatus());
        services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("FINALIZADA"));
        assertEquals("FINALIZADA", appointment.getStatus());
    }

    @Test
    void statusRejectsUnassignedNurse() {
        Appointment appointment = appointment("PENDIENTE");
        when(currentUser.role()).thenReturn("ENFERMERO");
        when(currentUser.id()).thenReturn(STAFF_ID + 1);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("CONFIRMADA")));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    void patientCannotChangeAppointmentStatus() {
        when(currentUser.role()).thenReturn("PACIENTE");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("CONFIRMADA")));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    void statusIsRestrictedToAssignedDoctor() {
        Appointment appointment = appointment("PENDIENTE");
        when(currentUser.role()).thenReturn("DOCTOR");
        when(currentUser.id()).thenReturn(STAFF_ID + 1);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("CONFIRMADA")));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    void statusReturnsNotFoundForMissingAppointment() {
        when(currentUser.role()).thenReturn("DOCTOR");
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.updateStatus(APPOINTMENT_ID, new AppointmentStatusDTO("CONFIRMADA")));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void patientRescheduleRequiresAvailableExactSlotAndExcludesCurrentFromDuplicates() {
        Appointment appointment = appointment("PENDIENTE");
        when(currentUser.role()).thenReturn("PACIENTE");
        when(currentUser.id()).thenReturn(PATIENT_ID);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
        when(scheduleSlotRepository.findFirstByDoctorIdAndStartAt(STAFF_ID, NEW_AT))
                .thenReturn(Optional.of(slot(NEW_AT, "DISPONIBLE")));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        services.reschedule(APPOINTMENT_ID, new AppointmentRescheduleDTO(NEW_AT, "Nuevo motivo"));

        assertEquals(NEW_AT, appointment.getScheduledAt());
        assertEquals("Nuevo motivo", appointment.getReason());
        verify(appointmentRepository).existsByStaffIdAndScheduledAtAndStatusNotAndIdNot(
                STAFF_ID, NEW_AT, "CANCELADA", APPOINTMENT_ID);
        verify(appointmentRepository).existsByPatientIdAndScheduledAtAndStatusNotAndIdNot(
                PATIENT_ID, NEW_AT, "CANCELADA", APPOINTMENT_ID);
        verify(scheduleSlotRepository).lockContainingSlots(STAFF_ID, NEW_AT);
    }

    @Test
    void rescheduleRejectsActiveAppointmentForSameStaffAtNewTime() {
        Appointment appointment = appointment("PENDIENTE");
        when(currentUser.role()).thenReturn("DOCTOR");
        when(currentUser.id()).thenReturn(STAFF_ID);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
        when(appointmentRepository.existsByStaffIdAndScheduledAtAndStatusNotAndIdNot(
                STAFF_ID, NEW_AT, "CANCELADA", APPOINTMENT_ID)).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.reschedule(APPOINTMENT_ID,
                        new AppointmentRescheduleDTO(NEW_AT, null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    void patientCannotRescheduleAnotherPatientsAppointment() {
        Appointment appointment = appointment("PENDIENTE");
        when(currentUser.role()).thenReturn("PACIENTE");
        when(currentUser.id()).thenReturn(PATIENT_ID + 1);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.reschedule(APPOINTMENT_ID,
                        new AppointmentRescheduleDTO(NEW_AT, null)));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    void cannotRescheduleFinalizedAppointment() {
        Appointment appointment = appointment("FINALIZADA");
        when(currentUser.role()).thenReturn("DOCTOR");
        when(currentUser.id()).thenReturn(STAFF_ID);
        when(appointmentRepository.findByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> services.reschedule(APPOINTMENT_ID,
                        new AppointmentRescheduleDTO(NEW_AT, null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    private AppointmentCreateDTO createRequest(long scheduledAt, String status) {
        return new AppointmentCreateDTO(
                PATIENT_ID, STAFF_ID, scheduledAt, "Consulta", "Consultorio", status);
    }

    private Appointment appointment(String status) {
        Appointment appointment = new Appointment();
        appointment.setId(APPOINTMENT_ID);
        appointment.setPatientId(PATIENT_ID);
        appointment.setStaffId(STAFF_ID);
        appointment.setScheduledAt(AT);
        appointment.setStatus(status);
        return appointment;
    }

    private ScheduleSlot slot(long startAt, String status) {
        ScheduleSlot slot = new ScheduleSlot();
        slot.setDoctorId(STAFF_ID);
        slot.setStartAt(startAt);
        slot.setEndAt(startAt + 3_600_000L);
        slot.setStatus(status);
        return slot;
    }
}

