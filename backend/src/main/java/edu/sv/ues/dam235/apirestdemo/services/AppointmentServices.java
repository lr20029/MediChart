package edu.sv.ues.dam235.apirestdemo.services;

import edu.sv.ues.dam235.apirestdemo.dtos.AgendaSlotDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentCreateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentRescheduleDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentStatsDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.AppointmentStatusDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.NextAppointmentDTO;

import java.util.List;

public interface AppointmentServices {

    /** All appointments matching the optional filters, oldest first. */
    List<AppointmentDTO> list(Integer patientId, Integer staffId, Long from, Long to);

    List<AgendaSlotDTO> agenda(Integer staffId, long from, long to);

    /** Returns null when there is no CONFIRMADA appointment at/after {@code from}. */
    NextAppointmentDTO next(Integer patientId, long from);

    AppointmentStatsDTO counts(Integer staffId, long from, long to, Integer patientId);

    AppointmentDTO create(AppointmentCreateDTO request, String clientOpId);

    AppointmentDTO updateStatus(Integer id, AppointmentStatusDTO request);

    /** Returns null when the appointment does not exist. */
    AppointmentDTO cancel(Integer id);

    /** Mueve la cita a otra fecha/hora libre. Returns null when it does not exist. */
    AppointmentDTO reschedule(Integer id, AppointmentRescheduleDTO request);
}
