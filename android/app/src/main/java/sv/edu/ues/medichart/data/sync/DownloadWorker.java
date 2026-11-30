package sv.edu.ues.medichart.data.sync;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import retrofit2.Call;
import retrofit2.Response;
import sv.edu.ues.medichart.MediChartApp;
import sv.edu.ues.medichart.data.remote.ApiService;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordDto;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.Role;
import sv.edu.ues.medichart.util.SessionManager;

/** Descarga datos remotos a Room para poder consultarlos sin conexión. */
public class DownloadWorker extends Worker {

    public static final String KEY_USER_ID = "user_id";

    private static final long APPOINTMENT_WINDOW_PAST = 365L * 24 * 60 * 60 * 1000;
    private static final long APPOINTMENT_WINDOW_FUTURE = 365L * 24 * 60 * 60 * 1000;

    public DownloadWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        long userId = getInputData().getLong(KEY_USER_ID, -1L);
        if (userId <= 0L) {
            userId = new SessionManager(getApplicationContext()).getUserId();
        }
        if (userId <= 0L || !NetworkUtils.isOnline(getApplicationContext())) {
            return Result.success();
        }

        MediChartApp app = MediChartApp.get(getApplicationContext());
        SyncRepository repository = app.getSyncRepository();
        ApiService api = app.getApiService();
        String storedRole = app.getSession().getUserRole();
        Role currentRole = (storedRole == null || storedRole.trim().isEmpty())
                ? Role.PACIENTE : Role.from(storedRole);
        boolean partialFailure = false;

        // El usuario de la sesión se guarda siempre, aunque venga de otro dispositivo.
        try {
            Response<UserDto> me = api.me().execute();
            if (me.isSuccessful() && me.body() != null && me.body().id > 0L) {
                UserDto current = me.body();
                repository.saveCurrentUser(current);
                userId = current.id;
                currentRole = Role.from(current.role);
                app.getSession().saveUserRole(current.role);
            } else if (me.code() == 401) {
                return Result.success();
            } else {
                partialFailure = true;
            }
        } catch (IOException | RuntimeException e) {
            partialFailure = true;
        }

        long now = System.currentTimeMillis();
        long from = now - APPOINTMENT_WINDOW_PAST;
        long to = now + APPOINTMENT_WINDOW_FUTURE;
        Long patientFilter = currentRole == Role.PACIENTE ? userId : null;
        Long staffFilter = currentRole == Role.DOCTOR || currentRole == Role.ENFERMERO ? userId : null;

        try {
            Response<List<AppointmentDto>> response =
                    api.appointments(patientFilter, staffFilter, from, to).execute();
            if (response.isSuccessful()) {
                repository.replaceAppointmentCache(
                        safe(response.body()), patientFilter, staffFilter, from, to);
            } else {
                partialFailure = true;
            }
        } catch (IOException | RuntimeException e) {
            partialFailure = true;
        }

        if (currentRole == Role.PACIENTE || currentRole == Role.ENFERMERO
                || currentRole == Role.DOCTOR) {
            try {
                Response<List<MedicalRecordDto>> response = api.medicalRecords(userId, null).execute();
                if (response.isSuccessful()) {
                    repository.replaceMedicalRecordCache(userId, safe(response.body()));
                } else {
                    partialFailure = true;
                }
            } catch (IOException | RuntimeException e) {
                partialFailure = true;
            }
        }

        Long doctorFilter = currentRole == Role.DOCTOR ? userId : null;
        try {
            Response<List<ScheduleDto>> response = api.schedules(doctorFilter).execute();
            if (response.isSuccessful()) {
                repository.replaceScheduleCache(doctorFilter, safe(response.body()));
            } else {
                partialFailure = true;
            }
        } catch (IOException | RuntimeException e) {
            partialFailure = true;
        }

        Long labPatient = currentRole == Role.PACIENTE ? userId : null;
        Long labDoctor = currentRole == Role.DOCTOR || currentRole == Role.ENFERMERO ? userId : null;
        try {
            Response<List<LabOrderDto>> response = api.recentOrders(500, labPatient, labDoctor).execute();
            if (response.isSuccessful()) {
                repository.replaceLabOrderCache(labPatient, labDoctor, safe(response.body()));
            } else {
                partialFailure = true;
            }
        } catch (IOException | RuntimeException e) {
            partialFailure = true;
        }

        // Catálogos compartidos: se guardan aunque la descarga de otras entidades falle.
        partialFailure |= downloadCatalog("DOCTOR", repository, safeExecute(api.doctors("")));
        partialFailure |= downloadCatalog("PATIENT", repository, safeExecute(api.patients("")));
        partialFailure |= downloadCatalog("LAB", repository, safeExecute(api.labs()));

        repository.touchSync();
        Data output = new Data.Builder().putBoolean("partial_failure", partialFailure).build();
        return Result.success(output);
    }

    private boolean downloadCatalog(String category, SyncRepository repository,
                                    Response<List<UserSummaryDto>> response) {
        if (response == null || !response.isSuccessful()) {
            return true;
        }
        repository.replaceUserCatalog(category, safe(response.body()));
        return false;
    }

    private <T> Response<T> safeExecute(Call<T> call) {
        try {
            return call.execute();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static <T> List<T> safe(List<T> rows) {
        return rows != null ? rows : Collections.emptyList();
    }
}
