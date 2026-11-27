package sv.edu.ues.medichart.data.sync;

import android.content.Context;

import com.google.gson.Gson;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import okhttp3.ResponseBody;
import retrofit2.Response;
import sv.edu.ues.medichart.data.local.AppDatabase;
import sv.edu.ues.medichart.data.local.dao.SyncOperationDao;
import sv.edu.ues.medichart.data.local.entity.AppointmentCache;
import sv.edu.ues.medichart.data.local.entity.MedicalRecordCache;
import sv.edu.ues.medichart.data.local.entity.SyncOperation;
import sv.edu.ues.medichart.data.remote.ApiClient;
import sv.edu.ues.medichart.data.remote.ApiService;
import sv.edu.ues.medichart.data.remote.dto.ApiError;
import sv.edu.ues.medichart.data.remote.dto.AppointmentCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordDto;
import sv.edu.ues.medichart.util.NetworkUtils;

/** Repositorio local-first: caché de lectura y cola idempotente de escrituras. */
public class SyncRepository {

    public enum SyncOutcome { OK, RETRY, NEEDS_AUTH }

    private static final String NEEDS_AUTH_MESSAGE =
            "Inicia sesión nuevamente para sincronizar tus cambios pendientes.";

    private final Context context;
    private final AppDatabase database;
    private final ApiService api;
    private final Gson gson = new Gson();

    public SyncRepository(Context context, AppDatabase database) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.api = ApiClient.getInstance(this.context);
    }

    // -------------------- Lectura con caché --------------------

    public List<AppointmentCache> readAppointments(Long patientId, Long staffId, long from, long to) {
        List<AppointmentCache> rows = database.appointmentDao().list(patientId, staffId, from, to);
        return rows != null ? rows : new ArrayList<>();
    }

    public List<MedicalRecordCache> readMedicalRecords(long patientId, String type) {
        List<MedicalRecordCache> rows = database.medicalRecordDao().list(patientId, type);
        return rows != null ? rows : new ArrayList<>();
    }

    public void replaceAppointmentCache(List<AppointmentDto> rows, Long patientId, Long staffId,
                                        long from, long to) {
        List<AppointmentCache> cached = new ArrayList<>();
        if (rows != null) {
            for (AppointmentDto dto : rows) {
                if (dto == null) {
                    continue;
                }
                cached.add(toCache(dto));
            }
        }
        // Solo se sustituyen las filas del servidor; las pendientes (id < 0) se conservan.
        database.appointmentDao().deleteSynced();
        database.appointmentDao().insertAll(cached);
    }

    public void replaceMedicalRecordCache(long patientId, List<MedicalRecordDto> rows) {
        List<MedicalRecordCache> cached = new ArrayList<>();
        if (rows != null) {
            for (MedicalRecordDto dto : rows) {
                if (dto == null) {
                    continue;
                }
                cached.add(toCache(dto));
            }
        }
        database.medicalRecordDao().deleteSynced(patientId);
        database.medicalRecordDao().insertAll(cached);
    }

    // -------------------- Cola de operaciones --------------------

    public long enqueueAppointment(long userId, AppointmentCreateRequest request, long localId) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_APPOINTMENT, localId, request);
        return database.syncOperationDao().insert(op);
    }

    public long enqueueMedicalRecord(long userId, MedicalRecordCreateRequest request, long localId) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_MEDICAL_RECORD, localId, request);
        return database.syncOperationDao().insert(op);
    }

    public long nextLocalAppointmentId() {
        Long min = database.appointmentDao().minLocalId();
        return min == null ? -1L : min - 1L;
    }

    public long nextLocalMedicalRecordId() {
        Long min = database.medicalRecordDao().minLocalId();
        return min == null ? -1L : min - 1L;
    }

    public int countAttention(long userId) {
        return database.syncOperationDao().countAttention(userId);
    }

    public int countNeedsAuth(long userId) {
        return database.syncOperationDao().countNeedsAuth(userId);
    }

    public void reenqueueAfterLogin(long userId) {
        database.syncOperationDao().reenqueueAfterLogin(userId);
    }

    // -------------------- Procesamiento --------------------

    /** Debe llamarse siempre fuera del hilo principal. */
    public SyncOutcome syncPending(long userId) {
        SyncOperationDao dao = database.syncOperationDao();
        dao.resetInFlight(userId);

        List<SyncOperation> operations = dao.pending(userId);
        if (operations == null || operations.isEmpty()) {
            return SyncOutcome.OK;
        }

        boolean retry = false;
        for (SyncOperation op : operations) {
            if (!NetworkUtils.isOnline(context)) {
                return SyncOutcome.RETRY;
            }

            op.status = SyncOperation.STATUS_IN_FLIGHT;
            dao.update(op);

            try {
                if (SyncOperation.ENTITY_APPOINTMENT.equals(op.entity)) {
                    AppointmentCreateRequest request =
                            gson.fromJson(op.payloadJson, AppointmentCreateRequest.class);
                    Response<AppointmentDto> response =
                            api.createAppointment(request, op.clientOpId).execute();
                    if (!handleResponse(op, response, dao)) {
                        retry = true;
                    }
                } else if (SyncOperation.ENTITY_MEDICAL_RECORD.equals(op.entity)) {
                    MedicalRecordCreateRequest request =
                            gson.fromJson(op.payloadJson, MedicalRecordCreateRequest.class);
                    Response<MedicalRecordDto> response =
                            api.createMedicalRecord(request, op.clientOpId).execute();
                    if (!handleResponse(op, response, dao)) {
                        retry = true;
                    }
                } else {
                    dao.markFailure(op.id, SyncOperation.STATUS_REJECTED, op.attempts + 1,
                            "Operación no reconocida");
                }
            } catch (IOException e) {
                dao.markFailure(op.id, SyncOperation.STATUS_FAILED, op.attempts + 1,
                        "No se pudo conectar con el servidor.");
                retry = true;
            } catch (RuntimeException e) {
                dao.markFailure(op.id, SyncOperation.STATUS_FAILED, op.attempts + 1,
                        e.getMessage() == null ? "No se pudo sincronizar" : e.getMessage());
                retry = true;
            }
        }
        return retry ? SyncOutcome.RETRY : SyncOutcome.OK;
    }

    private boolean handleResponse(SyncOperation op, Response<?> response, SyncOperationDao dao) {
        if (response.isSuccessful()) {
            Object body = response.body();
            if (body instanceof AppointmentDto) {
                AppointmentDto dto = (AppointmentDto) body;
                database.appointmentDao().deleteById(op.localId);
                database.appointmentDao().insert(toCache(dto));
                dao.markSynced(op.id, dto.id);
            } else if (body instanceof MedicalRecordDto) {
                MedicalRecordDto dto = (MedicalRecordDto) body;
                database.medicalRecordDao().deleteById(op.localId);
                database.medicalRecordDao().insert(toCache(dto));
                dao.markSynced(op.id, dto.id);
            } else {
                dao.markFailure(op.id, SyncOperation.STATUS_FAILED, op.attempts + 1,
                        "El servidor no devolvió datos");
                return false;
            }
            return true;
        }

        int code = response.code();
        String message = errorMessage(response);
        if (code == 401) {
            dao.markAllNeedsAuth(op.userId, NEEDS_AUTH_MESSAGE);
            dao.markNeedsAuth(op.id, NEEDS_AUTH_MESSAGE);
            return true;
        }
        String status = code == 409 ? SyncOperation.STATUS_CONFLICT : SyncOperation.STATUS_REJECTED;
        if (code >= 500) {
            status = SyncOperation.STATUS_FAILED;
        }
        dao.markFailure(op.id, status, op.attempts + 1, message);
        return !SyncOperation.STATUS_FAILED.equals(status);
    }

    private String errorMessage(Response<?> response) {
        String fallback = "No se pudo sincronizar (" + response.code() + ")";
        try (ResponseBody body = response.errorBody()) {
            if (body == null) {
                return fallback;
            }
            ApiError error = gson.fromJson(body.string(), ApiError.class);
            if (error != null) {
                if (notBlank(error.message)) {
                    return error.message;
                }
                if (notBlank(error.msj)) {
                    return error.msj;
                }
                if (notBlank(error.error)) {
                    return error.error;
                }
            }
        } catch (Exception ignored) {
            // El cuerpo de error no tiene el formato esperado.
        }
        return fallback;
    }

    private SyncOperation newOperation(long userId, String entity, long localId, Object payload) {
        SyncOperation op = new SyncOperation();
        op.userId = userId;
        op.clientOpId = UUID.randomUUID().toString();
        op.entity = entity;
        op.action = SyncOperation.ACTION_CREATE;
        op.payloadJson = gson.toJson(payload);
        op.localId = localId;
        op.status = SyncOperation.STATUS_PENDING;
        op.attempts = 0;
        op.createdAt = System.currentTimeMillis();
        return op;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static AppointmentCache toCache(AppointmentDto dto) {

        AppointmentCache row = new AppointmentCache();
        row.id = dto.id;
        row.patientId = dto.patientId;
        row.staffId = dto.staffId;
        row.scheduledAt = dto.scheduledAt;
        row.patientName = dto.patientName;
        row.staffName = dto.staffName;
        row.specialty = dto.specialty;
        row.reason = dto.reason;
        row.place = dto.place;
        row.status = dto.status;
        row.cachedAt = System.currentTimeMillis();
        return row;
    }

    private static MedicalRecordCache toCache(MedicalRecordDto dto) {
        MedicalRecordCache row = new MedicalRecordCache();
        row.id = dto.id;
        row.patientId = dto.patientId;
        row.createdById = dto.createdById;
        row.createdByName = dto.createdByName;
        row.type = dto.type;
        row.title = dto.title;
        row.description = dto.description;
        row.bloodPressure = dto.bloodPressure;
        row.temperature = dto.temperature;
        row.heartRate = dto.heartRate;
        row.symptoms = dto.symptoms;
        row.notes = dto.notes;
        row.diagnosis = dto.diagnosis;
        row.prescription = dto.prescription;
        row.createdAt = dto.createdAt;
        row.cachedAt = System.currentTimeMillis();
        return row;
    }
}
