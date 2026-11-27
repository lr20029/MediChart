package sv.edu.ues.medichart.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

import sv.edu.ues.medichart.data.remote.dto.AgendaDto;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.AuthResponse;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordDto;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;

/** Verifica que los DTOs mapean exactamente el JSON del backend (sin red). */
public class ApiContractTest {

    private final Gson gson = new Gson();

    @Test
    public void authResponse_mapsTokenAndUser() {
        String json = "{\"token\":\"jwt-de-prueba\",\"refreshToken\":\"refresh-de-prueba\","
                + "\"expireIn\":\"1800000\",\"refreshExpiresIn\":\"604800000\",\"msj\":null,"
                + "\"user\":{\"id\":7,\"fullName\":\"Baltimore López\","
                + "\"email\":\"paciente@medichart.com\",\"phone\":\"70000000\","
                + "\"sex\":\"M\",\"birthDate\":\"1995-05-10\",\"code\":\"0000123\","
                + "\"bloodType\":\"O+\",\"specialty\":null,\"institution\":null,"
                + "\"role\":\"PACIENTE\",\"active\":true}}";

        AuthResponse response = gson.fromJson(json, AuthResponse.class);

        assertEquals("jwt-de-prueba", response.token);
        assertEquals("refresh-de-prueba", response.refreshToken);
        assertEquals("1800000", response.expireIn);
        assertEquals("604800000", response.refreshExpiresIn);
        assertNull(response.msj);
        assertEquals(7L, response.user.id);
        assertEquals("Baltimore López", response.user.fullName);
        assertEquals("paciente@medichart.com", response.user.email);
        assertEquals("70000000", response.user.phone);
        assertEquals("M", response.user.sex);
        assertEquals("1995-05-10", response.user.birthDate);
        assertEquals("0000123", response.user.code);
        assertEquals("O+", response.user.bloodType);
        assertNull(response.user.specialty);
        assertNull(response.user.institution);
        assertEquals("PACIENTE", response.user.role);
        assertTrue(response.user.active);
    }

    @Test
    public void agendaDto_mapsAllFields() {
        String json = "{\"id\":11,\"scheduledAt\":1730000000000,"
                + "\"patientName\":\"Ana Pérez\",\"reason\":\"Consulta general\","
                + "\"status\":\"PENDIENTE\"}";

        AgendaDto slot = gson.fromJson(json, AgendaDto.class);

        assertEquals(11L, slot.id);
        assertEquals(1730000000000L, slot.scheduledAt);
        assertEquals("Ana Pérez", slot.patientName);
        assertEquals("Consulta general", slot.reason);
        assertEquals("PENDIENTE", slot.status);
    }

    @Test
    public void labOrderDto_mapsAllFields() {
        String json = "{\"id\":22,\"patientId\":7,\"orderedById\":3,"
                + "\"patientName\":\"Ana Pérez\",\"examName\":\"Hemograma\","
                + "\"status\":\"EN_PROCESO\",\"note\":\"Ayuno\",\"orderedByName\":\"Dra. Lucía\","
                + "\"labName\":\"Laboratorio San José\",\"createdAt\":1730000000000,"
                + "\"authorized\":true,\"updatedAt\":1730000001234}";

        LabOrderDto order = gson.fromJson(json, LabOrderDto.class);

        assertEquals(22L, order.id);
        assertEquals(7L, order.patientId);
        assertEquals(3L, order.orderedById);
        assertEquals("Ana Pérez", order.patientName);
        assertEquals("Hemograma", order.examName);
        assertEquals("EN_PROCESO", order.status);
        assertEquals("Ayuno", order.note);
        assertEquals("Dra. Lucía", order.orderedByName);
        assertEquals("Laboratorio San José", order.labName);
        assertEquals(1730000000000L, order.createdAt);
        assertTrue(order.authorized);
        assertEquals(1730000001234L, order.updatedAt);
    }

    @Test
    public void newDtos_mapBackendFields() {
        UserSummaryDto doctor = gson.fromJson("{\"id\":3,\"fullName\":\"Dra. Lucía\","
                + "\"email\":\"doctor@medichart.com\",\"phone\":\"70000001\","
                + "\"code\":\"DOC-1\",\"role\":\"DOCTOR\",\"specialty\":\"Medicina general\","
                + "\"institution\":\"Hospital Central\",\"address\":\"San Salvador\","
                + "\"services\":\"Consulta general\"}", UserSummaryDto.class);
        assertEquals(3L, doctor.id);
        assertEquals("DOC-1", doctor.code);
        assertEquals("Consulta general", doctor.services);

        AppointmentDto appointment = gson.fromJson("{\"id\":9,\"patientId\":7,\"staffId\":3,"
                + "\"scheduledAt\":1730000000000,\"patientName\":\"Ana Pérez\","
                + "\"staffName\":\"Dra. Lucía\",\"specialty\":\"Medicina general\","
                + "\"reason\":\"Control\",\"place\":\"Consulta 2\",\"status\":\"PENDIENTE\"}",
                AppointmentDto.class);
        assertEquals(9L, appointment.id);
        assertEquals("PENDIENTE", appointment.status);
        assertEquals("Consulta 2", appointment.place);

        ScheduleDto schedule = gson.fromJson("{\"id\":5,\"doctorId\":3,"
                + "\"doctorName\":\"Dra. Lucía\",\"startAt\":1730000000000,"
                + "\"endAt\":1730003600000,\"status\":\"DISPONIBLE\","
                + "\"updatedAt\":1730000000456}", ScheduleDto.class);
        assertEquals(5L, schedule.id);
        assertEquals(1730003600000L, schedule.endAt);
        assertEquals(1730000000456L, schedule.updatedAt);

        MedicalRecordDto record = gson.fromJson("{\"id\":12,\"patientId\":7,"
                + "\"patientName\":\"Ana Pérez\",\"createdById\":3,"
                + "\"createdByName\":\"Dra. Lucía\",\"type\":\"VISITA\",\"title\":\"Control\","
                + "\"description\":\"Sin hallazgos\",\"bloodPressure\":\"120/80\","
                + "\"temperature\":\"36.5\",\"heartRate\":\"72\",\"symptoms\":\"Ninguno\","
                + "\"notes\":\"Observación\",\"diagnosis\":\"Saludable\","
                + "\"prescription\":\"Ninguna\",\"createdAt\":1730000000000}",
                MedicalRecordDto.class);
        assertEquals(12L, record.id);
        assertEquals("VISITA", record.type);
        assertEquals("120/80", record.bloodPressure);
        assertEquals("Saludable", record.diagnosis);
    }

    @Test
    public void labOrderDto_mapsAuthorizedFlag() {
        LabOrderDto order = gson.fromJson("{\"id\":22,\"authorized\":true}", LabOrderDto.class);
        assertTrue(order.authorized);
    }

    @Test
    public void userDto_withoutPasswordField() {
        UserDto user = gson.fromJson(
                "{\"id\":1,\"role\":\"DOCTOR\",\"active\":false}", UserDto.class);

        assertEquals(1L, user.id);
        assertEquals("DOCTOR", user.role);
        assertFalse(user.active);
        assertNull(user.fullName);
    }
}
