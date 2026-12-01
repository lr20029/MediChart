package sv.edu.ues.medichart.data.remote;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;

import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import sv.edu.ues.medichart.data.remote.dto.AgendaDto;
import sv.edu.ues.medichart.data.remote.dto.ApiError;
import sv.edu.ues.medichart.data.remote.dto.AppointmentCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.AppointmentRescheduleRequest;
import sv.edu.ues.medichart.data.remote.dto.AppointmentStatsDto;
import sv.edu.ues.medichart.data.remote.dto.AuthResponse;
import sv.edu.ues.medichart.data.remote.dto.LabAuthorizeRequest;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.LabResultRequest;
import sv.edu.ues.medichart.data.remote.dto.LabStatsDto;
import sv.edu.ues.medichart.data.remote.dto.LoginRequest;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordDto;
import sv.edu.ues.medichart.data.remote.dto.NextAppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.ProfileUpdateRequest;
import sv.edu.ues.medichart.data.remote.dto.RefreshRequest;
import sv.edu.ues.medichart.data.remote.dto.RegisterRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.util.SessionManager;

/** Fachada asíncrona usada por las actividades; todas las respuestas van al hilo principal. */
public class AppRepository {

    public interface RepoCallback<T> {
        void onSuccess(T data);

        void onError(String message, int code);
    }

    private static final String GENERIC_ERROR = "No se pudo completar la solicitud. Inténtalo de nuevo.";
    private static final String NETWORK_ERROR = "No se pudo conectar con el servidor.";

    private final ApiService api;
    private final SessionManager session;
    private final Gson gson = new Gson();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public AppRepository(Context context) {
        this.api = ApiClient.getInstance(context.getApplicationContext());
        this.session = new SessionManager(context.getApplicationContext());
    }

    public void login(String email, String password, RepoCallback<AuthResponse> callback) {
        enqueue(api.login(new LoginRequest(email, password)), callback);
    }

    public void register(RegisterRequest request, RepoCallback<AuthResponse> callback) {
        enqueue(api.register(request), callback);
    }

    public void me(RepoCallback<UserDto> callback) {
        enqueue(api.me(), callback);
    }

    public void updateProfile(ProfileUpdateRequest request, RepoCallback<UserDto> callback) {
        enqueue(api.updateProfile(request), callback);
    }

    public void logout(RepoCallback<Void> callback) {
        String token = session.getToken();
        String authorization = (token == null || token.isEmpty()) ? "" : "Bearer " + token;
        String refreshToken = session.getRefreshToken();
        RefreshRequest body = (refreshToken == null || refreshToken.isEmpty())
                ? new RefreshRequest("") : new RefreshRequest(refreshToken);
        enqueue(api.logout(authorization, body), callback);
    }

    public void agenda(long staffId, long from, long to, RepoCallback<List<AgendaDto>> callback) {
        enqueue(api.agenda(staffId, from, to), callback);
    }

    public void nextAppointment(long patientId, long from,
                                RepoCallback<NextAppointmentDto> callback) {
        enqueue(api.nextAppointment(patientId, from), callback);
    }

    public void appointmentCounts(Long staffId, long from, long to, Long patientId,
                                  RepoCallback<AppointmentStatsDto> callback) {
        enqueue(api.appointmentCounts(staffId, from, to, patientId), callback);
    }

    public void labStats(Long doctorId, long since, RepoCallback<LabStatsDto> callback) {
        enqueue(api.labStats(doctorId, since), callback);
    }

    public void recentOrders(int limit, Long patientId, Long doctorId,
                             RepoCallback<List<LabOrderDto>> callback) {
        enqueue(api.recentOrders(limit, patientId, doctorId), callback);
    }

    public void doctors(String query, RepoCallback<List<UserSummaryDto>> callback) {
        enqueue(api.doctors(query), callback);
    }

    public void patients(String query, RepoCallback<List<UserSummaryDto>> callback) {
        enqueue(api.patients(query), callback);
    }

    public void labs(RepoCallback<List<UserSummaryDto>> callback) {
        enqueue(api.labs(), callback);
    }

    public void appointments(Long patientId, Long staffId, long from, long to,
                             RepoCallback<List<AppointmentDto>> callback) {
        enqueue(api.appointments(patientId, staffId, from, to), callback);
    }

    public void createAppointment(AppointmentCreateRequest request,
                                  RepoCallback<AppointmentDto> callback) {
        enqueue(api.createAppointment(request), callback);
    }

    public void rescheduleAppointment(long id, AppointmentRescheduleRequest request,
                                      RepoCallback<AppointmentDto> callback) {
        enqueue(api.rescheduleAppointment(id, request), callback);
    }

    public void cancelAppointment(long id, RepoCallback<AppointmentDto> callback) {
        enqueue(api.cancelAppointment(id), callback);
    }

    public void schedules(long doctorId, RepoCallback<List<ScheduleDto>> callback) {
        enqueue(api.schedules(doctorId), callback);
    }

    public void createSchedule(ScheduleCreateRequest request,
                               RepoCallback<ScheduleDto> callback) {
        enqueue(api.createSchedule(request), callback);
    }

    public void deleteSchedule(long id, RepoCallback<Void> callback) {
        enqueue(api.deleteSchedule(id), callback);
    }

    public void medicalRecords(long patientId, String type,
                               RepoCallback<List<MedicalRecordDto>> callback) {
        enqueue(api.medicalRecords(patientId, type), callback);
    }

    public void createMedicalRecord(MedicalRecordCreateRequest request,
                                    RepoCallback<MedicalRecordDto> callback) {
        enqueue(api.createMedicalRecord(request), callback);
    }

    public void deleteMedicalRecord(long id, RepoCallback<Void> callback) {
        enqueue(api.deleteMedicalRecord(id), callback);
    }

    public void authorizeLab(long id, LabAuthorizeRequest request,
                             RepoCallback<LabOrderDto> callback) {
        enqueue(api.authorizeLab(id, request), callback);
    }

    public void saveResult(long id, String status, String note,
                           RepoCallback<LabOrderDto> callback) {
        enqueue(api.saveResult(id, new LabResultRequest(status, note)), callback);
    }

    private <T> void enqueue(Call<T> call, RepoCallback<T> callback) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> call, Response<T> response) {
                if (response.isSuccessful()) {
                    mainHandler.post(() -> callback.onSuccess(response.body()));
                } else {
                    String message = errorMessage(response);
                    int code = response.code();
                    mainHandler.post(() -> callback.onError(message, code));
                }
            }

            @Override
            public void onFailure(Call<T> call, Throwable throwable) {
                mainHandler.post(() -> callback.onError(NETWORK_ERROR, 0));
            }
        });
    }

    private String errorMessage(Response<?> response) {
        if (response.code() == 401) {
            return "Tu sesión ha caducado. Inicia sesión nuevamente.";
        }
        try (ResponseBody body = response.errorBody()) {
            if (body == null) {
                return GENERIC_ERROR;
            }
            ApiError apiError = gson.fromJson(body.string(), ApiError.class);
            if (apiError != null) {
                String message = firstNonEmpty(apiError.message, apiError.msj, apiError.error);
                if (message != null) {
                    return message;
                }
            }
        } catch (Exception ignored) {
            // Cuerpo de error no reconocido: se usa el mensaje genérico.
        }
        return GENERIC_ERROR;
    }

    private String firstNonEmpty(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value;
            }
        }
        return null;
    }
}
