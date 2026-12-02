package sv.edu.ues.medichart.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;

import sv.edu.ues.medichart.R;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.ui.appointments.AgendaActivity;
import sv.edu.ues.medichart.ui.appointments.AgendarCitaActivity;
import sv.edu.ues.medichart.ui.appointments.RescheduleActivity;
import sv.edu.ues.medichart.ui.auth.LoginActivity;
import sv.edu.ues.medichart.ui.common.PlaceholderActivity;
import sv.edu.ues.medichart.ui.doctor.DoctorDashboardActivity;
import sv.edu.ues.medichart.ui.doctor.ScheduleActivity;
import sv.edu.ues.medichart.ui.history.HistorialMedicoActivity;
import sv.edu.ues.medichart.ui.history.MedicalRecordFormActivity;
import sv.edu.ues.medichart.ui.lab.CrearOrdenLabActivity;
import sv.edu.ues.medichart.ui.lab.LabDashboardActivity;
import sv.edu.ues.medichart.ui.lab.LabOrderDetailActivity;
import sv.edu.ues.medichart.ui.lab.LabOrdersActivity;
import sv.edu.ues.medichart.ui.lab.SelectLabActivity;
import sv.edu.ues.medichart.ui.nurse.NurseDashboardActivity;
import sv.edu.ues.medichart.ui.patient.PatientDashboardActivity;
import sv.edu.ues.medichart.ui.doctor.PatientDetailActivity;
import sv.edu.ues.medichart.ui.sync.SyncStatusActivity;

/** Centraliza la navegación entre actividades. */
public final class Router {

    public static final int NAV_NONE = 0;
    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_FORCE_ONLINE = "extra_force_online";
    public static final String EXTRA_DESCRIPTION = "extra_description";
    public static final String EXTRA_NAV_ID = "extra_nav_id";
    public static final String EXTRA_PATIENT_ID = "extra_patient_id";
    public static final String EXTRA_PATIENT_NAME = "extra_patient_name";
    public static final String EXTRA_APPOINTMENT_ID = "extra_appointment_id";
    public static final String EXTRA_APPOINTMENT_PATIENT_ID = "extra_appointment_patient_id";
    public static final String EXTRA_APPOINTMENT_STAFF_ID = "extra_appointment_staff_id";
    public static final String EXTRA_APPOINTMENT_PATIENT_NAME = "extra_appointment_patient_name";
    public static final String EXTRA_APPOINTMENT_STAFF_NAME = "extra_appointment_staff_name";
    public static final String EXTRA_APPOINTMENT_AT = "extra_appointment_at";
    public static final String EXTRA_APPOINTMENT_REASON = "extra_appointment_reason";
    public static final String EXTRA_ALLOW_ALL_TYPES = "extra_allow_all_types";
    public static final String EXTRA_OPEN_FORM_DIRECTLY = "extra_open_form_directly";
    public static final String EXTRA_RECORD_TYPE = "extra_record_type";
    public static final String EXTRA_ORDER_ID = "extra_order_id";
    public static final String EXTRA_ORDER_STATUS_FILTER = "extra_order_status_filter";
    public static final String EXTRA_ORDER_PATIENT_NAME = "extra_order_patient_name";
    public static final String EXTRA_ORDER_EXAM = "extra_order_exam";
    public static final String EXTRA_ORDER_STATUS = "extra_order_status";
    public static final String EXTRA_ORDER_NOTE = "extra_order_note";
    public static final String EXTRA_ORDER_ORDERED_BY = "extra_order_ordered_by";
    public static final String EXTRA_ORDER_LAB_NAME = "extra_order_lab_name";
    public static final String EXTRA_ORDER_CREATED_AT = "extra_order_created_at";
    public static final String EXTRA_ORDER_AUTHORIZED = "extra_order_authorized";
    public static final String EXTRA_ORDER_UPDATED_AT = "extra_order_updated_at";
    public static final String EXTRA_LAB_NAME = "extra_lab_name";

    private Router() {
    }

    public static Class<? extends AppCompatActivity> dashboardFor(String role) {
        switch (Role.from(role)) {
            case DOCTOR:
                return DoctorDashboardActivity.class;
            case ENFERMERO:
                return NurseDashboardActivity.class;
            case LABORATORIO:
                return LabDashboardActivity.class;
            case PACIENTE:
            default:
                return PatientDashboardActivity.class;
        }
    }

    public static Intent dashboardIntent(Context context, String role) {
        return new Intent(context, dashboardFor(role));
    }

    public static void openLogin(Context context) {
        openLogin(context, false);
    }

    public static void openLogin(Context context, boolean forceOnline) {
        Intent intent = new Intent(context, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        intent.putExtra(EXTRA_FORCE_ONLINE, forceOnline);
        context.startActivity(intent);
    }

    public static void openAgenda(Activity activity, int navItemId) {
        Intent intent = new Intent(activity, AgendaActivity.class);
        intent.putExtra(EXTRA_NAV_ID, navItemId);
        activity.startActivity(intent);
    }

    public static void openAgendarCita(Activity activity) {
        activity.startActivity(new Intent(activity, AgendarCitaActivity.class));
    }

    public static void openReschedule(Activity activity, AppointmentDto appointment) {
        Intent intent = new Intent(activity, RescheduleActivity.class);
        intent.putExtra(EXTRA_APPOINTMENT_ID, appointment.id);
        intent.putExtra(EXTRA_APPOINTMENT_PATIENT_ID, appointment.patientId);
        intent.putExtra(EXTRA_APPOINTMENT_STAFF_ID, appointment.staffId);
        intent.putExtra(EXTRA_APPOINTMENT_PATIENT_NAME, appointment.patientName);
        intent.putExtra(EXTRA_APPOINTMENT_STAFF_NAME, appointment.staffName);
        intent.putExtra(EXTRA_APPOINTMENT_AT, appointment.scheduledAt);
        intent.putExtra(EXTRA_APPOINTMENT_REASON, appointment.reason);
        activity.startActivity(intent);
    }

    public static void openPatientDetail(Activity activity, long patientId, String patientName) {
        openPatientDetail(activity, patientId, patientName, 0L);
    }

    public static void openPatientDetail(Activity activity, long patientId, String patientName,
                                         long appointmentId) {
        Intent intent = new Intent(activity, PatientDetailActivity.class);
        intent.putExtra(EXTRA_PATIENT_ID, patientId);
        intent.putExtra(EXTRA_PATIENT_NAME, patientName);
        intent.putExtra(EXTRA_APPOINTMENT_ID, appointmentId);
        activity.startActivity(intent);
    }

    public static void openHistorial(Activity activity, int navItemId) {
        openHistorial(activity, navItemId, true, false);
    }

    public static void openHistorial(Activity activity, int navItemId,
                                     boolean allowAllTypes, boolean openFormDirectly) {
        Intent intent = new Intent(activity, HistorialMedicoActivity.class);
        intent.putExtra(EXTRA_NAV_ID, navItemId);
        intent.putExtra(EXTRA_ALLOW_ALL_TYPES, allowAllTypes);
        intent.putExtra(EXTRA_OPEN_FORM_DIRECTLY, openFormDirectly);
        activity.startActivity(intent);
    }

    public static void openPatientHistory(Activity activity, long patientId, String patientName) {
        Intent intent = new Intent(activity, HistorialMedicoActivity.class);
        intent.putExtra(EXTRA_NAV_ID, R.id.nav_patients);
        intent.putExtra(EXTRA_ALLOW_ALL_TYPES, true);
        intent.putExtra(EXTRA_PATIENT_ID, patientId);
        intent.putExtra(EXTRA_PATIENT_NAME, patientName);
        activity.startActivity(intent);
    }

    public static void openMedicalRecordForm(Activity activity, long patientId,
                                             String patientName, boolean allowAllTypes) {
        openMedicalRecordForm(activity, patientId, patientName, allowAllTypes, 0L);
    }

    public static void openMedicalRecordForm(Activity activity, long patientId,
                                             String patientName, String recordType) {
        openMedicalRecordForm(activity, patientId, patientName, recordType, 0L);
    }

    public static void openMedicalRecordForm(Activity activity, long patientId,
                                             String patientName, String recordType,
                                             long appointmentId) {
        Intent intent = new Intent(activity, MedicalRecordFormActivity.class);
        intent.putExtra(EXTRA_PATIENT_ID, patientId);
        intent.putExtra(EXTRA_PATIENT_NAME, patientName);
        intent.putExtra(EXTRA_ALLOW_ALL_TYPES, true);
        intent.putExtra(EXTRA_RECORD_TYPE, recordType);
        intent.putExtra(EXTRA_APPOINTMENT_ID, appointmentId);
        activity.startActivity(intent);
    }

    /** Abre el formulario con la cita que originó la visita o el triaje. */
    public static void openMedicalRecordForm(Activity activity, long patientId,
                                             String patientName, boolean allowAllTypes,
                                             long appointmentId) {
        Intent intent = new Intent(activity, MedicalRecordFormActivity.class);
        intent.putExtra(EXTRA_PATIENT_ID, patientId);
        intent.putExtra(EXTRA_PATIENT_NAME, patientName);
        intent.putExtra(EXTRA_ALLOW_ALL_TYPES, allowAllTypes);
        intent.putExtra(EXTRA_APPOINTMENT_ID, appointmentId);
        activity.startActivity(intent);
    }

    public static void openSchedule(Activity activity) {
        activity.startActivity(new Intent(activity, ScheduleActivity.class));
    }

    public static void openLabOrders(Activity activity, int navItemId, String statusFilter) {
        Intent intent = new Intent(activity, LabOrdersActivity.class);
        intent.putExtra(EXTRA_NAV_ID, navItemId);
        intent.putExtra(EXTRA_ORDER_STATUS_FILTER, statusFilter);
        activity.startActivity(intent);
    }

    public static void openCreateLabOrder(Activity activity) {
        activity.startActivity(new Intent(activity, CrearOrdenLabActivity.class));
    }

    public static void openLabOrderDetail(Activity activity, LabOrderDto order) {
        Intent intent = new Intent(activity, LabOrderDetailActivity.class);
        intent.putExtra(EXTRA_ORDER_ID, order.id);
        intent.putExtra(EXTRA_ORDER_PATIENT_NAME, order.patientName);
        intent.putExtra(EXTRA_ORDER_EXAM, order.examName);
        intent.putExtra(EXTRA_ORDER_STATUS, order.status);
        intent.putExtra(EXTRA_ORDER_NOTE, order.note);
        intent.putExtra(EXTRA_ORDER_ORDERED_BY, order.orderedByName);
        intent.putExtra(EXTRA_ORDER_LAB_NAME, order.labName);
        intent.putExtra(EXTRA_ORDER_CREATED_AT, order.createdAt);
        intent.putExtra(EXTRA_ORDER_AUTHORIZED, order.authorized);
        intent.putExtra(EXTRA_ORDER_UPDATED_AT, order.updatedAt);
        activity.startActivity(intent);
    }

    public static void openSelectLab(Activity activity, long orderId, String labName) {
        Intent intent = new Intent(activity, SelectLabActivity.class);
        intent.putExtra(EXTRA_ORDER_ID, orderId);
        intent.putExtra(EXTRA_LAB_NAME, labName);
        activity.startActivity(intent);
    }

    public static void openSyncStatus(Activity activity) {
        activity.startActivity(new Intent(activity, SyncStatusActivity.class));
    }

    public static void openPlaceholder(Activity activity, String title, int navItemId) {
        openPlaceholder(activity, title, defaultDescription(title), navItemId);
    }

    public static void openPlaceholder(Activity activity, String title, String description, int navItemId) {
        Intent intent = new Intent(activity, PlaceholderActivity.class);
        intent.putExtra(EXTRA_TITLE, title);
        intent.putExtra(EXTRA_DESCRIPTION, description);
        intent.putExtra(EXTRA_NAV_ID, navItemId);
        activity.startActivity(intent);
    }

    public static String defaultDescription(String title) {
        if (title == null || title.trim().isEmpty()) {
            return "Este módulo se implementará en la siguiente fase del proyecto.";
        }
        return "El módulo «" + title + "» se implementará en la siguiente fase del proyecto. "
                + "Mientras tanto puedes volver al panel principal y seguir explorando las funciones disponibles.";
    }

    public static int resolveNavId(int requested) {
        return requested != NAV_NONE ? requested : R.id.nav_home;
    }
}
