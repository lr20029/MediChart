package edu.sv.ues.dam235.apirestdemo.configs;

import edu.sv.ues.dam235.apirestdemo.entities.Appointment;
import edu.sv.ues.dam235.apirestdemo.entities.LabOrder;
import edu.sv.ues.dam235.apirestdemo.entities.MedicalRecord;
import edu.sv.ues.dam235.apirestdemo.entities.ScheduleSlot;
import edu.sv.ues.dam235.apirestdemo.entities.User;
import edu.sv.ues.dam235.apirestdemo.repositories.AppointmentRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.LabOrderRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.MedicalRecordRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.ScheduleSlotRepository;
import edu.sv.ues.dam235.apirestdemo.repositories.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** Seeds the legacy dataset on an empty database, then adds idempotent clinical fixtures. */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final long HOUR = 60L * 60 * 1000;
    private static final long DAY = 24 * HOUR;
    private static final String PATIENT = "paciente@medichart.com";
    private static final String DOCTOR = "doctor@medichart.com";
    private static final String NURSE = "enfermera@medichart.com";
    private static final String LAB = "laboratorio@medichart.com";
    private static final String DOCTOR2 = "dr.martinez@medichart.com";
    private static final String DOCTOR3 = "dra.garcia@medichart.com";

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final LabOrderRepository labOrderRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final ScheduleSlotRepository scheduleSlotRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository userRepository,
                      AppointmentRepository appointmentRepository,
                      LabOrderRepository labOrderRepository,
                      MedicalRecordRepository medicalRecordRepository,
                      ScheduleSlotRepository scheduleSlotRepository,
                      PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.labOrderRepository = labOrderRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.scheduleSlotRepository = scheduleSlotRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() == 0) {
            String encodedPassword = passwordEncoder.encode("123456");
            Map<String, User> users = seedUsers(encodedPassword);
            seedAppointments(users);
            seedLabOrders(users);
            seedMedicalRecords(users);
            seedSchedules(users);
        }

        // Existing databases keep every row; only the legacy status label is migrated
        // so every appointment fits the supported PENDIENTE/CONFIRMADA/FINALIZADA/CANCELADA flow.
        appointmentRepository.updateStatus("COMPLETADA", "FINALIZADA");
        appointmentRepository.updateStatus("NO_ASISTIO", "CANCELADA");

        // Existing databases keep every row; this complement only inserts missing demo keys.
        seedClinicalWorkflow();
    }

    private Map<String, User> seedUsers(String encodedPassword) {
        Map<String, User> users = new LinkedHashMap<>();

        addUser(users, encodedPassword, PATIENT, "Paciente Demo", "PACIENTE", "F", "1995-05-10",
                "77770000", "PAC-001", "O+", null, null);
        addUser(users, encodedPassword, DOCTOR, "Dra. Lucia Morales", "DOCTOR", "F", "1980-03-15",
                "77770001", "DOC-001", "A+", "Medicina interna", "Hospital Central");
        addUser(users, encodedPassword, NURSE, "Enf. Carlos Ruiz", "ENFERMERO", "M", "1988-08-22",
                "77770002", "ENF-001", "B+", null, "Hospital Central");
        addUser(users, encodedPassword, LAB, "Laboratorio Central", "LABORATORIO", null, null,
                "77770003", "LAB-001", null, null, "Laboratorio Central");

        addUser(users, encodedPassword, "ana@medichart.com", "Ana Perez", "PACIENTE", "F", "1992-01-12",
                "77771001", "PAC-002", "A+", null, null);
        addUser(users, encodedPassword, "juan@medichart.com", "Juan Lopez", "PACIENTE", "M", "1989-07-04",
                "77771002", "PAC-003", "B+", null, null);
        addUser(users, encodedPassword, "maria@medichart.com", "Maria Silva", "PACIENTE", "F", "1998-11-28",
                "77771003", "PAC-004", "O-", null, null);
        addUser(users, encodedPassword, "pedro@medichart.com", "Pedro Ramirez", "PACIENTE", "M", "1979-04-19",
                "77771004", "PAC-005", "AB+", null, null);
        addUser(users, encodedPassword, "sofia@medichart.com", "Sofia Cruz", "PACIENTE", "F", "2001-09-30",
                "77771005", "PAC-006", "A-", null, null);
        addUser(users, encodedPassword, DOCTOR2, "Dr. Andres Martinez", "DOCTOR", "M", "1975-06-11",
                "77772001", "DOC-002", "O+", "Cardiologia", "Hospital Central");
        addUser(users, encodedPassword, DOCTOR3, "Dra. Elena Garcia", "DOCTOR", "F", "1983-02-25",
                "77772002", "DOC-003", "A+", "Pediatria", "Clinica San Rafael");
        addUser(users, encodedPassword, "enf.rojas@medichart.com", "Enf. Lucia Rojas", "ENFERMERO", "F", "1990-12-08",
                "77772003", "ENF-002", "B-", null, "Clinica San Rafael");
        addUser(users, encodedPassword, "lab.sur@medichart.com", "Laboratorio Sur", "LABORATORIO", null, null,
                "77772004", "LAB-002", null, null, "Laboratorio Sur");

        return users;
    }

    private void addUser(Map<String, User> users, String encodedPassword, String email, String fullName,
                         String role, String sex, String birthDate, String phone, String code,
                         String bloodType, String specialty, String institution) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPassword(encodedPassword);
        user.setRole(role);
        user.setSex(sex);
        user.setBirthDate(birthDate);
        user.setPhone(phone);
        user.setCode(code);
        user.setBloodType(bloodType);
        user.setSpecialty(specialty);
        user.setInstitution(institution);
        if ("DOCTOR".equals(role)) {
            user.setAddress("Hospital Central, San Salvador");
            user.setServices("Consulta general, Control de signos, Seguimiento");
        } else if ("ENFERMERO".equals(role)) {
            user.setAddress("Area de enfermeria, Hospital Central");
            user.setServices("Toma de signos, Vacunacion, Curaciones");
        } else if ("LABORATORIO".equals(role)) {
            user.setAddress(institution == null ? "San Salvador" : institution);
            user.setServices("Hemograma, Glucemia, Perfil lipidico, Orina completa");
        } else {
            user.setAddress("San Salvador, El Salvador");
            user.setServices(null);
        }
        user.setActive(true);
        users.put(email, userRepository.save(user));
    }

    private void seedAppointments(Map<String, User> users) {
        long now = System.currentTimeMillis();
        long todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long tomorrowStart = todayStart + DAY;

        // Keep the confirmed visit inside "today" even when seeding late at night.
        long confirmedSlot = now + 45 * 60 * 1000;
        if (confirmedSlot >= tomorrowStart) {
            confirmedSlot = todayStart + 22 * HOUR;
        }

        List<Appointment> appointments = new ArrayList<>();
        // Doctor: 3 appointments today, 2 of them PENDIENTE.
        appointments.add(appointment(users, "ana@medichart.com", DOCTOR, todayStart + 9 * HOUR,
                "Control general", "Consultorio 2", "PENDIENTE"));
        appointments.add(appointment(users, "juan@medichart.com", DOCTOR, todayStart + 11 * HOUR,
                "Revision de laboratorio", "Consultorio 2", "PENDIENTE"));
        appointments.add(appointment(users, PATIENT, DOCTOR, confirmedSlot,
                "Consulta de seguimiento", "Consultorio 2", "CONFIRMADA"));
        // Nurse: 3 tasks today, 2 of them PENDIENTE.
        appointments.add(appointment(users, "maria@medichart.com", NURSE, todayStart + 8 * HOUR,
                "Toma de presion", "Enfermeria", "PENDIENTE"));
        appointments.add(appointment(users, "pedro@medichart.com", NURSE, todayStart + 13 * HOUR,
                "Aplicacion de vacuna", "Enfermeria", "PENDIENTE"));
        appointments.add(appointment(users, "sofia@medichart.com", NURSE, todayStart + 16 * HOUR,
                "Control de signos", "Enfermeria", "CONFIRMADA"));
        // History with the remaining statuses.
        appointments.add(appointment(users, "ana@medichart.com", DOCTOR2, now - 2 * DAY,
                "Control cardiologico", "Consultorio 5", "FINALIZADA"));
        appointments.add(appointment(users, "juan@medichart.com", DOCTOR, now - DAY,
                "Consulta de control", "Consultorio 2", "FINALIZADA"));
        appointments.add(appointment(users, PATIENT, NURSE, now - 3 * DAY,
                "Curacion", "Enfermeria", "CANCELADA"));
        appointments.add(appointment(users, "maria@medichart.com", DOCTOR3, now - 5 * DAY,
                "Control pediatrico", "Consultorio 7", "CANCELADA"));

        appointmentRepository.saveAll(appointments);
    }

    private Appointment appointment(Map<String, User> users, String patientEmail, String staffEmail,
                                    long scheduledAt, String reason, String place, String status) {
        Appointment appointment = new Appointment();
        appointment.setPatientId(users.get(patientEmail).getId());
        appointment.setStaffId(users.get(staffEmail).getId());
        appointment.setScheduledAt(scheduledAt);
        appointment.setReason(reason);
        appointment.setPlace(place);
        appointment.setStatus(status);
        return appointment;
    }

    private void seedLabOrders(Map<String, User> users) {
        String[] patients = {PATIENT, "ana@medichart.com", "juan@medichart.com",
                "maria@medichart.com", "pedro@medichart.com", "sofia@medichart.com"};
        String[] exams = {"Hemograma completo", "Glucemia", "Perfil lipidico", "Orina completa",
                "Prueba de embarazo", "TSH", "Creatinina", "Cultivo bacterial", "TAC torax",
                "Electrolitos", "Bilirrubina", "Proteinas C reactiva"};
        String[] labs = {"Laboratorio Central", "Laboratorio Sur", "Lab. Clinica San Rafael"};
        String[] doctors = {DOCTOR, DOCTOR, DOCTOR, DOCTOR, DOCTOR, DOCTOR,
                DOCTOR2, DOCTOR3, DOCTOR2, DOCTOR3};
        // 14 PENDIENTE + 5 EN_PROCESO + 4 LISTO + 4 DISPONIBLE = 27 orders.
        String[] statusPlan = {
                "PENDIENTE", "PENDIENTE", "PENDIENTE", "PENDIENTE",
                "EN_PROCESO", "EN_PROCESO", "EN_PROCESO", "LISTO", "LISTO",
                "PENDIENTE", "PENDIENTE", "PENDIENTE", "PENDIENTE", "PENDIENTE",
                "PENDIENTE", "PENDIENTE", "PENDIENTE", "PENDIENTE", "PENDIENTE",
                "EN_PROCESO", "EN_PROCESO", "LISTO", "LISTO",
                "DISPONIBLE", "DISPONIBLE", "DISPONIBLE", "DISPONIBLE"
        };
        long now = System.currentTimeMillis();

        List<LabOrder> orders = new ArrayList<>();
        for (int i = 0; i < 27; i++) {
            boolean recent = i < 9; // exactly 9 created within the last 7 days
            long createdAt = recent
                    ? now - (i + 1) * 6 * HOUR
                    : now - (8 + i) * DAY;

            LabOrder order = new LabOrder();
            order.setPatientId(users.get(patients[i % patients.length]).getId());
            order.setOrderedById(users.get(doctors[i % doctors.length]).getId());
            order.setExamName(exams[i % exams.length]);
            order.setStatus(statusPlan[i]);
            order.setNote(i % 3 == 0 ? "Muestra recibida en buen estado" : null);
            order.setLabName(labs[i % labs.length]);
            order.setCreatedAt(createdAt);
            order.setAuthorized(true); // labs only see orders the patient authorized
            orders.add(order);
        }
        labOrderRepository.saveAll(orders);
    }

    /** 10 entries covering all five record types, written by doctors and nurses. */
    private void seedMedicalRecords(Map<String, User> users) {
        long now = System.currentTimeMillis();
        List<MedicalRecord> records = new ArrayList<>();

        addRecord(records, users, PATIENT, DOCTOR, "VISITA", "Control general", now - 2 * DAY, r -> {
            r.setDescription("Paciente acude a control general. Se evalúa estado general y signos vitales.");
            r.setBloodPressure("120/80");
            r.setTemperature("36.6");
            r.setHeartRate("72");
            r.setSymptoms("Sin síntomas reportados");
            r.setNotes("Continuar con dieta equilibrada y ejercicio moderado.");
        });
        addRecord(records, users, PATIENT, DOCTOR, "DIAGNOSTICO", "Hipertensión controlada", now - 5 * DAY, r -> {
            r.setDescription("Se revisan mediciones de presión arterial de las últimas dos semanas.");
            r.setBloodPressure("126/82");
            r.setDiagnosis("Hipertensión arterial esencial en control");
            r.setNotes("Seguimiento mensual con presión arterial en casa.");
        });
        addRecord(records, users, PATIENT, DOCTOR, "RECETA", "Tratamiento de mantenimiento", now - 5 * DAY, r -> {
            r.setDescription("Se indica tratamiento de mantenimiento tras el diagnóstico.");
            r.setPrescription("Losartán 50 mg, una tableta cada mañana por 30 días.");
            r.setNotes("No suspender el tratamiento sin consulta previa.");
        });
        addRecord(records, users, "ana@medichart.com", DOCTOR2, "VISITA", "Control cardiológico", now - 3 * DAY, r -> {
            r.setDescription("Consulta de control cardiológico con electrocardiograma básico.");
            r.setBloodPressure("128/82");
            r.setTemperature("36.5");
            r.setHeartRate("76");
            r.setSymptoms("Palpitaciones leves ocasionales");
            r.setNotes("Solicitar holter de 24 horas si persisten las palpitaciones.");
        });
        addRecord(records, users, "ana@medichart.com", DOCTOR2, "DIAGNOSTICO", "Arritmia benigna", now - 3 * DAY, r -> {
            r.setDescription("Resultado del electrocardiograma y valoración clínica.");
            r.setDiagnosis("Extrasístoles ventriculares aisladas, sin significado clínico.");
            r.setNotes("Sin cambios en el tratamiento actual.");
        });
        addRecord(records, users, "juan@medichart.com", NURSE, "VISITA", "Control de signos vitales", now - DAY, r -> {
            r.setDescription("Toma de signos vitales en área de enfermería.");
            r.setBloodPressure("118/76");
            r.setTemperature("36.7");
            r.setHeartRate("70");
            r.setSymptoms("Refiere encontrarse bien");
            r.setNotes("Paciente tolera el procedimiento sin incidencias.");
        });
        addRecord(records, users, "juan@medichart.com", DOCTOR, "RECETA", "Control post consulta", now - DAY, r -> {
            r.setDescription("Se entregan indicaciones tras la consulta de control.");
            r.setPrescription("Paracetamol 500 mg, una tableta cada 8 horas por 3 días.");
            r.setNotes("Tomar con alimentos.");
        });
        addRecord(records, users, "maria@medichart.com", NURSE, "VACUNA", "Vacuna de influenza", now - 4 * DAY, r -> {
            r.setDescription("Aplicación de vacuna estacional de influenza.");
            r.setBloodPressure("110/70");
            r.setTemperature("36.4");
            r.setHeartRate("68");
            r.setNotes("Aplicada en brazo izquierdo. Sin reacciones inmediatas.");
        });
        addRecord(records, users, "pedro@medichart.com", NURSE, "VACUNA", "Refuerzo de COVID-19", now - 6 * DAY, r -> {
            r.setDescription("Aplicación de dosis de refuerzo contra COVID-19.");
            r.setBloodPressure("124/78");
            r.setTemperature("36.5");
            r.setHeartRate("74");
            r.setNotes("Observación de 15 minutos sin eventos adversos.");
        });
        addRecord(records, users, "sofia@medichart.com", DOCTOR3, "ANTECEDENTE", "Antecedentes familiares", now - 7 * DAY, r -> {
            r.setDescription("Se documentan antecedentes familiares durante la primera consulta.");
            r.setSymptoms("Sin síntomas actuales");
            r.setNotes("Madre con diabetes tipo 2; padre con hipertensión arterial.");
        });

        medicalRecordRepository.saveAll(records);
    }

    private void addRecord(List<MedicalRecord> records, Map<String, User> users, String patientEmail,
                           String creatorEmail, String type, String title, long createdAt,
                           Consumer<MedicalRecord> fill) {
        MedicalRecord record = new MedicalRecord();
        record.setPatientId(users.get(patientEmail).getId());
        record.setCreatedById(users.get(creatorEmail).getId());
        record.setType(type);
        record.setTitle(title);
        record.setCreatedAt(createdAt);
        fill.accept(record);
        records.add(record);
    }

    /** Six availability windows for the main doctor: three today and three tomorrow. */
    private void seedSchedules(Map<String, User> users) {
        long todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long tomorrowStart = todayStart + DAY;
        long[][] windows = {
                {todayStart + 9 * HOUR, todayStart + 10 * HOUR},
                {todayStart + 11 * HOUR, todayStart + 12 * HOUR},
                {todayStart + 15 * HOUR, todayStart + 16 * HOUR},
                {tomorrowStart + 8 * HOUR, tomorrowStart + 9 * HOUR},
                {tomorrowStart + 10 * HOUR, tomorrowStart + 11 * HOUR},
                {tomorrowStart + 14 * HOUR, tomorrowStart + 15 * HOUR}
        };

        List<ScheduleSlot> slots = new ArrayList<>();
        for (int i = 0; i < windows.length; i++) {
            long[] window = windows[i];
            ScheduleSlot slot = new ScheduleSlot();
            slot.setDoctorId(users.get(DOCTOR).getId());
            slot.setStartAt(window[0]);
            slot.setEndAt(window[1]);
            // Las citas iniciales de las 09:00 y 11:00 ya ocupan esos bloques.
            slot.setStatus(i < 2 ? "OCUPADO" : "DISPONIBLE");
            slots.add(slot);
        }
        scheduleSlotRepository.saveAll(slots);
    }

    /**
     * Complementary fixtures for databases that already ran the legacy seed. Stable
     * clientOpId values make every insert safe to retry without changing existing rows.
     */
    private void seedClinicalWorkflow() {
        Optional<User> patient = userRepository.findByEmail(PATIENT)
                .filter(user -> "PACIENTE".equals(user.getRole()));
        Optional<User> doctor = userRepository.findByEmail(DOCTOR)
                .filter(user -> "DOCTOR".equals(user.getRole()));
        if (patient.isEmpty() || doctor.isEmpty()) {
            return;
        }

        long todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long tomorrowStart = todayStart + DAY;
        long finalizedAt = todayStart - 7 * DAY + 10 * HOUR;
        long pendingAt = tomorrowStart + 9 * HOUR;
        long confirmedAt = tomorrowStart + 11 * HOUR;

        Appointment finalized = seedClinicalAppointment(
                "seed:clinical:v1:appointment:finalized", patient.get(), doctor.get(), finalizedAt,
                "Consulta de seguimiento clinico", "Consultorio 2", "FINALIZADA");
        seedClinicalAppointment(
                "seed:clinical:v1:appointment:pending", patient.get(), doctor.get(), pendingAt,
                "Control general programado", "Consultorio 2", "PENDIENTE");
        seedClinicalAppointment(
                "seed:clinical:v1:appointment:confirmed", patient.get(), doctor.get(), confirmedAt,
                "Consulta de seguimiento confirmada", "Consultorio 2", "CONFIRMADA");

        seedClinicalSlot("seed:clinical:v1:slot:pending", doctor.get(), pendingAt,
                pendingAt + HOUR, "OCUPADO");
        seedClinicalSlot("seed:clinical:v1:slot:confirmed", doctor.get(), confirmedAt,
                confirmedAt + HOUR, "OCUPADO");
        seedClinicalSlot("seed:clinical:v1:slot:available", doctor.get(), tomorrowStart + 15 * HOUR,
                tomorrowStart + 16 * HOUR, "DISPONIBLE");

        // A complete clinical flow: all entries belong to the real finalized appointment.
        seedClinicalRecord("seed:clinical:v1:record:visit", finalized, "VISITA",
                "Visita de seguimiento", finalizedAt + 10 * 60 * 1000, record -> {
                    record.setDescription("Paciente acude a control y refiere evolucion favorable.");
                    record.setBloodPressure("120/80");
                    record.setTemperature("36.6");
                    record.setHeartRate("72");
                    record.setSymptoms("Sin sintomas actuales");
                    record.setNotes("Continuar con las indicaciones de control.");
                });
        seedClinicalRecord("seed:clinical:v1:record:diagnosis", finalized, "DIAGNOSTICO",
                "Diagnostico de seguimiento", finalizedAt + 20 * 60 * 1000, record -> {
                    record.setDescription("Evaluacion clinica posterior a la visita de seguimiento.");
                    record.setDiagnosis("Hipertension arterial esencial controlada.");
                    record.setNotes("Mantener controles periodicos de presion arterial.");
                });
        seedClinicalRecord("seed:clinical:v1:record:prescription", finalized, "RECETA",
                "Receta de mantenimiento", finalizedAt + 30 * 60 * 1000, record -> {
                    record.setDescription("Tratamiento indicado durante la consulta finalizada.");
                    record.setPrescription("Losartan 50 mg, una tableta cada manana por 30 dias.");
                    record.setNotes("No suspender el tratamiento sin consulta previa.");
                });
    }

    private Appointment seedClinicalAppointment(String key, User patient, User doctor, long scheduledAt,
                                                String reason, String place, String status) {
        Optional<Appointment> existing = appointmentRepository.findByClientOpId(key);
        if (existing.isPresent()) {
            return existing.get();
        }
        Appointment appointment = new Appointment();
        appointment.setPatientId(patient.getId());
        appointment.setStaffId(doctor.getId());
        appointment.setScheduledAt(scheduledAt);
        appointment.setReason(reason);
        appointment.setPlace(place);
        appointment.setStatus(status);
        appointment.setClientOpId(key);
        return appointmentRepository.save(appointment);
    }

    private void seedClinicalSlot(String key, User doctor, long startAt, long endAt, String status) {
        if (scheduleSlotRepository.findByClientOpId(key).isPresent()) {
            return;
        }
        ScheduleSlot slot = new ScheduleSlot();
        slot.setDoctorId(doctor.getId());
        slot.setStartAt(startAt);
        slot.setEndAt(endAt);
        slot.setStatus(status);
        slot.setClientOpId(key);
        scheduleSlotRepository.save(slot);
    }

    private void seedClinicalRecord(String key, Appointment appointment, String type, String title,
                                    long createdAt, Consumer<MedicalRecord> fill) {
        if (medicalRecordRepository.findByClientOpId(key).isPresent()) {
            return;
        }
        MedicalRecord record = new MedicalRecord();
        record.setPatientId(appointment.getPatientId());
        record.setCreatedById(appointment.getStaffId());
        record.setAppointmentId(appointment.getId());
        record.setType(type);
        record.setTitle(title);
        record.setCreatedAt(createdAt);
        record.setClientOpId(key);
        fill.accept(record);
        medicalRecordRepository.save(record);
    }

}
