package sv.edu.ues.medichart.data.sync;

import android.content.Context;

import com.google.gson.Gson;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import okhttp3.ResponseBody;
import retrofit2.Response;
import sv.edu.ues.medichart.data.local.AppDatabase;
import sv.edu.ues.medichart.data.local.dao.SyncOperationDao;
import sv.edu.ues.medichart.data.local.entity.AppointmentCache;
import sv.edu.ues.medichart.data.local.entity.LabOrderCache;
import sv.edu.ues.medichart.data.local.entity.MedicalRecordCache;
import sv.edu.ues.medichart.data.local.entity.ScheduleCache;
import sv.edu.ues.medichart.data.local.entity.SyncOperation;
import sv.edu.ues.medichart.data.local.entity.UserCache;
import sv.edu.ues.medichart.data.remote.ApiClient;
import sv.edu.ues.medichart.data.remote.ApiService;
import sv.edu.ues.medichart.data.remote.dto.ApiError;
import sv.edu.ues.medichart.data.remote.dto.AppointmentCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.AppointmentDto;
import sv.edu.ues.medichart.data.remote.dto.AppointmentRescheduleRequest;
import sv.edu.ues.medichart.data.remote.dto.AppointmentStatusRequest;
import sv.edu.ues.medichart.data.remote.dto.LabAuthorizeRequest;
import sv.edu.ues.medichart.data.remote.dto.LabOrderCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.LabOrderDto;
import sv.edu.ues.medichart.data.remote.dto.LabResultRequest;
import sv.edu.ues.medichart.data.remote.dto.LabResultsRequest;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.MedicalRecordDto;
import sv.edu.ues.medichart.data.remote.dto.ProfileUpdateRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleCreateRequest;
import sv.edu.ues.medichart.data.remote.dto.ScheduleDto;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;
import sv.edu.ues.medichart.util.LocalAuth;
import sv.edu.ues.medichart.util.NetworkUtils;
import sv.edu.ues.medichart.util.SessionManager;

/** Repositorio local-first: caché de lectura y cola idempotente de escrituras. */
public class SyncRepository {

    public enum SyncOutcome { OK, RETRY, NEEDS_AUTH }

    private enum AppointmentUpdateType { CANCEL, RESCHEDULE, STATUS }

    private static final String NEEDS_AUTH_MESSAGE =
            "Inicia sesión nuevamente para sincronizar tus cambios pendientes.";

    private final Context context;
    private final AppDatabase database;
    private final ApiService api;
    private final SessionManager session;
    private final Gson gson = new Gson();

    public SyncRepository(Context context, AppDatabase database) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.api = ApiClient.getInstance(this.context);
        this.session = new SessionManager(this.context);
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

    public List<ScheduleCache> readSchedules(Long doctorId) {
        List<ScheduleCache> rows = database.scheduleDao().list(doctorId);
        return rows != null ? rows : new ArrayList<>();
    }

    public List<LabOrderCache> readLabOrders(Long patientId, Long orderedById) {
        List<LabOrderCache> rows = database.labOrderDao().list(patientId, orderedById);
        return rows != null ? rows : new ArrayList<>();
    }

    public List<UserCache> readUsers(String category) {
        List<UserCache> rows = database.userDao().list(category);
        return rows != null ? rows : new ArrayList<>();
    }

    public List<UserCache> searchUsers(String query, String category) {
        List<UserCache> rows = database.userDao().search(query, category);
        return rows != null ? rows : new ArrayList<>();
    }

    public UserCache readUser(long id) {
        return database.userDao().findById(id);
    }

    /** Guarda la huella de la contraseña para permitir el inicio de sesión sin red. */
    public void savePasswordHash(String email, String password) {
        if (email == null || email.trim().isEmpty() || password == null) {
            return;
        }
        String normalizedEmail = email.trim();
        UserCache row = database.userDao().findByEmail(normalizedEmail);
        if (row == null) {
            // Nunca se asigna una contraseña a otra cuenta por no encontrar el correo.
            return;
        }
        if (row.email == null || row.email.trim().isEmpty()) {
            row.email = normalizedEmail;
        }
        row.passwordHash = LocalAuth.hash(row.email, password);
        database.userDao().insert(row);
    }

    /** Busca un usuario guardado cuya huella coincida con la contraseña escrita. */
    public UserCache findUserForLogin(String email, String password) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        UserCache row = database.userDao().findByEmail(email.trim());
        if (row == null || !row.active) {
            return null;
        }
        boolean knownPassword = LocalAuth.matches(row.passwordHash, row.email, password)
                || LocalAuth.isDemoCredentials(row.email, password);
        return knownPassword ? row : null;
    }

    /** Convierte la copia local al DTO usado por las pantallas. */
    public static UserDto toDto(UserCache row) {
        if (row == null) {
            return null;
        }
        UserDto dto = new UserDto();
        dto.id = row.id;
        dto.fullName = row.fullName;
        dto.email = row.email;
        dto.phone = row.phone;
        dto.sex = row.sex;
        dto.birthDate = row.birthDate;
        dto.code = row.code;
        dto.bloodType = row.bloodType;
        dto.specialty = row.specialty;
        dto.institution = row.institution;
        dto.role = row.role;
        dto.active = row.active;
        dto.address = row.address;
        dto.services = row.services;
        return dto;
    }

    /** Guarda la sesión sin borrar datos ni credenciales conocidas. */
    public void saveCurrentUser(UserDto user) {
        if (user == null || user.id <= 0L) {
            return;
        }
        UserCache previous = database.userDao().findById(user.id);
        UserCache row = toCache(user);
        mergeMissingUserData(row, previous);
        row.category = "ALL";

        UserCache hashSource = previous;
        if ((hashSource == null || hashSource.passwordHash == null) && user.email != null) {
            hashSource = database.userDao().findByEmail(user.email);
        }
        row.passwordHash = hashSource == null ? null : hashSource.passwordHash;
        database.userDao().deleteCategory("SELF");
        database.userDao().insert(row);
    }

    /**
     * Guarda el catálogo completo de usuarios. Las búsquedas por doctor,
     * paciente o laboratorio filtran este mismo catálogo, así que no se pierde
     * la huella de contraseña al refrescar los datos.
     */
    public void replaceUserCatalog(String category, List<UserSummaryDto> users) {
        if (category == null) {
            return;
        }
        Map<String, String> hashes = new HashMap<>();
        Map<Long, UserCache> existingById = new HashMap<>();
        for (UserCache existing : readUsers(null)) {
            if (existing == null) {
                continue;
            }
            existingById.put(existing.id, existing);
            if (existing.email != null && existing.passwordHash != null) {
                hashes.put(existing.email.trim().toLowerCase(java.util.Locale.ROOT),
                        existing.passwordHash);
            }
        }
        if ("ALL".equals(category)) {
            database.userDao().deleteCategory("ALL");
            database.userDao().deleteCategory("SELF");
        }
        List<UserCache> rows = new ArrayList<>();
        if (users != null) {
            for (UserSummaryDto user : users) {
                if (user == null || user.id <= 0L) {
                    continue;
                }
                UserCache previous = existingById.get(user.id);
                UserCache row = toCache(user, "ALL");
                mergeMissingUserData(row, previous);
                if (previous != null) {
                    // UserSummaryDto no trae todos los campos de activación ni credenciales.
                    row.active = previous.active;
                    row.passwordHash = previous.passwordHash;
                }
                String key = row.email == null ? null
                        : row.email.trim().toLowerCase(java.util.Locale.ROOT);
                if (row.passwordHash == null && key != null) {
                    row.passwordHash = hashes.get(key);
                }
                rows.add(row);
            }
        }
        if (!rows.isEmpty()) {
            database.userDao().insertAll(rows);
        }
    }

    private static void mergeMissingUserData(UserCache target, UserCache previous) {
        if (previous == null) {
            return;
        }
        if (target.fullName == null) target.fullName = previous.fullName;
        if (target.email == null) target.email = previous.email;
        if (target.phone == null) target.phone = previous.phone;
        if (target.sex == null) target.sex = previous.sex;
        if (target.birthDate == null) target.birthDate = previous.birthDate;
        if (target.code == null) target.code = previous.code;
        if (target.bloodType == null) target.bloodType = previous.bloodType;
        if (target.specialty == null) target.specialty = previous.specialty;
        if (target.institution == null) target.institution = previous.institution;
        if (target.role == null) target.role = previous.role;
        if (target.address == null) target.address = previous.address;
        if (target.services == null) target.services = previous.services;
    }

    public void replaceAppointmentCache(List<AppointmentDto> rows, Long patientId, Long staffId,
                                         long from, long to) {
        List<AppointmentCache> cached = new ArrayList<>();
        if (rows != null) {
            for (AppointmentDto dto : rows) {
                if (dto != null) {
                    cached.add(toCache(dto));
                }
            }
        }
        // Solo se sustituyen las filas del servidor; las pendientes (id < 0) se conservan.
        database.appointmentDao().replaceSynced(cached, patientId, staffId, from, to);
        touchSync();
    }

    public void replaceMedicalRecordCache(long patientId, List<MedicalRecordDto> rows) {
        List<MedicalRecordCache> cached = new ArrayList<>();
        if (rows != null) {
            for (MedicalRecordDto dto : rows) {
                if (dto != null) {
                    cached.add(toCache(dto));
                }
            }
        }
        database.medicalRecordDao().deleteSynced(patientId);
        database.medicalRecordDao().insertAll(cached);
        touchSync();
    }

    public void replaceScheduleCache(Long doctorId, List<ScheduleDto> rows) {
        List<ScheduleCache> cached = new ArrayList<>();
        if (rows != null) {
            for (ScheduleDto dto : rows) {
                if (dto != null) {
                    cached.add(toCache(dto));
                }
            }
        }
        database.scheduleDao().replaceSynced(doctorId, cached);
        touchSync();
    }

    public void replaceLabOrderCache(Long patientId, Long orderedById, List<LabOrderDto> rows) {
        List<LabOrderCache> cached = new ArrayList<>();
        if (rows != null) {
            for (LabOrderDto dto : rows) {
                if (dto != null) {
                    cached.add(toCache(dto));
                }
            }
        }
        database.labOrderDao().deleteSynced(patientId, orderedById);
        database.labOrderDao().insertAll(cached);
        touchSync();
    }

    public long getLastSyncAt() {
        return session.getLastSyncAt();
    }

    public void touchSync() {
        session.saveLastSyncAt(System.currentTimeMillis());
    }

    // -------------------- Cola de operaciones --------------------

    public long enqueueAppointment(long userId, AppointmentCreateRequest request, long localId) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_APPOINTMENT,
                SyncOperation.ACTION_CREATE, localId, 0L, request);
        return database.syncOperationDao().insert(op);
    }

    public long enqueueMedicalRecord(long userId, MedicalRecordCreateRequest request, long localId) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_MEDICAL_RECORD,
                SyncOperation.ACTION_CREATE, localId, 0L, request);
        return database.syncOperationDao().insert(op);
    }

    public long enqueueSchedule(long userId, ScheduleCreateRequest request, long localId) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_SCHEDULE,
                SyncOperation.ACTION_CREATE, localId, 0L, request);
        return database.syncOperationDao().insert(op);
    }

    public long enqueueScheduleDelete(long userId, long serverId, long expectedVersion) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_SCHEDULE,
                SyncOperation.ACTION_DELETE, serverId, expectedVersion, null);
        op.serverId = serverId;
        return database.syncOperationDao().insert(op);
    }

    public long enqueueAppointmentCancel(long userId, long appointmentId) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_APPOINTMENT,
                SyncOperation.ACTION_CANCEL, appointmentId, 0L, null);
        op.serverId = appointmentId;
        return database.syncOperationDao().insert(op);
    }

    public long enqueueAppointmentReschedule(long userId, long appointmentId,
                                             AppointmentRescheduleRequest request) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_APPOINTMENT,
                SyncOperation.ACTION_RESCHEDULE, appointmentId, 0L, request);
        op.serverId = appointmentId;
        return database.syncOperationDao().insert(op);
    }

    public long enqueueAppointmentStatus(long userId, long appointmentId,
                                         AppointmentStatusRequest request) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_APPOINTMENT,
                SyncOperation.ACTION_UPDATE_STATUS, appointmentId, 0L, request);
        op.serverId = appointmentId;
        return database.syncOperationDao().insert(op);
    }

    /** Los bloques se marcan ocupados también en la caché para reflejarlos sin red. */
    public void markSlotOccupied(long doctorId, long at) {
        database.scheduleDao().setStatusAt(doctorId, at, "OCUPADO");
    }

    /** Libera el bloque sólo cuando ya no queda ninguna cita vigente en esa hora. */
    public void releaseSlotIfFree(long doctorId, long at) {
        if (database.appointmentDao().countActiveAt(doctorId, at) == 0) {
            database.scheduleDao().setStatusAt(doctorId, at, "DISPONIBLE");
        }
    }

    public long enqueueMedicalRecordDelete(long userId, long recordId) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_MEDICAL_RECORD,
                SyncOperation.ACTION_DELETE, recordId, 0L, null);
        op.serverId = recordId;
        return database.syncOperationDao().insert(op);
    }

    public long enqueueLabAuthorize(long userId, long orderId,
                                    LabAuthorizeRequest request, long expectedVersion) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_LAB_ORDER,
                SyncOperation.ACTION_AUTHORIZE, orderId, expectedVersion, request);
        op.serverId = orderId;
        return database.syncOperationDao().insert(op);
    }

    public long enqueueLabResult(long userId, long orderId,
                                 LabResultRequest request, long expectedVersion) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_LAB_ORDER,
                SyncOperation.ACTION_RESULT, orderId, expectedVersion, request);
        op.serverId = orderId;
        return database.syncOperationDao().insert(op);
    }

    public long enqueueLabOrderCreate(long userId, LabOrderCreateRequest request, long localId) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_LAB_ORDER,
                SyncOperation.ACTION_CREATE, localId, 0L, request);
        return database.syncOperationDao().insert(op);
    }

    /** Resultados clave-valor: dejan la orden en MUESTRA_RECIBIDA en el servidor. */
    public long enqueueLabResults(long userId, long orderId,
                                  LabResultsRequest request, long expectedVersion) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_LAB_ORDER,
                SyncOperation.ACTION_RESULTS, orderId, expectedVersion, request);
        op.serverId = orderId;
        return database.syncOperationDao().insert(op);
    }

    public long enqueueProfileUpdate(long userId, ProfileUpdateRequest request) {
        SyncOperation op = newOperation(userId, SyncOperation.ENTITY_PROFILE,
                SyncOperation.ACTION_UPDATE, userId, 0L, request);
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

    public long nextLocalScheduleId() {
        Long min = database.scheduleDao().minLocalId();
        return min == null ? -1L : min - 1L;
    }

    public long nextLocalLabOrderId() {
        Long min = database.labOrderDao().minLocalId();
        return min == null ? -1L : min - 1L;
    }

    public int countAttention(long userId) {
        return database.syncOperationDao().countAttention(userId);
    }

    public int countNeedsAuth(long userId) {
        return database.syncOperationDao().countNeedsAuth(userId);
    }

    public List<SyncOperation> attentionOperations(long userId) {
        List<SyncOperation> rows = database.syncOperationDao().attention(userId);
        return rows != null ? rows : new ArrayList<>();
    }

    public void retryOperation(long operationId, long userId) {
        database.syncOperationDao().retry(operationId, userId);
    }

    public void discardOperation(long operationId, long userId) {
        database.syncOperationDao().discard(operationId, userId);
    }

    /**
     * Resuelve un conflicto conservando el cambio local: lee la versión vigente
     * en el servidor, la copia en la operación y la deja lista para reenviar.
     * Debe llamarse fuera del hilo principal.
     */
    public boolean refreshVersionAndRetry(long operationId, long userId) {
        SyncOperationDao dao = database.syncOperationDao();
        SyncOperation op = dao.findById(operationId);
        if (op == null || op.userId != userId) {
            return false;
        }
        try {
            long currentVersion = 0L;
            long targetId = targetId(op);
            if (SyncOperation.ENTITY_LAB_ORDER.equals(op.entity)) {
                Response<List<LabOrderDto>> response = api.recentOrders(100, null, null).execute();
                if (response.isSuccessful() && response.body() != null) {
                    for (LabOrderDto dto : response.body()) {
                        if (dto != null && dto.id == targetId) {
                            currentVersion = dto.updatedAt;
                            break;
                        }
                    }
                }
            } else if (SyncOperation.ENTITY_SCHEDULE.equals(op.entity)) {
                Response<List<ScheduleDto>> response = api.schedules(userId).execute();
                if (response.isSuccessful() && response.body() != null) {
                    for (ScheduleDto dto : response.body()) {
                        if (dto != null && dto.id == targetId) {
                            currentVersion = dto.updatedAt;
                            break;
                        }
                    }
                }
            }
            if (currentVersion <= 0L) {
                return false;
            }
            op.expectedVersion = currentVersion;
            op.status = SyncOperation.STATUS_PENDING;
            op.attempts = 0;
            op.lastError = null;
            dao.update(op);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void reenqueueAfterLogin(long userId) {
        database.syncOperationDao().reenqueueAfterLogin(userId);
    }

    /** Etiqueta legible para la pantalla de atención de sincronización. */
    public static String operationLabel(SyncOperation op) {
        if (op == null) {
            return "Operación pendiente";
        }
        String entity;
        switch (op.entity == null ? "" : op.entity) {
            case SyncOperation.ENTITY_APPOINTMENT:
                entity = "Cita";
                break;
            case SyncOperation.ENTITY_MEDICAL_RECORD:
                entity = "Registro médico";
                break;
            case SyncOperation.ENTITY_SCHEDULE:
                entity = "Horario";
                break;
            case SyncOperation.ENTITY_LAB_ORDER:
                entity = "Orden de laboratorio";
                break;
            case SyncOperation.ENTITY_PROFILE:
                entity = "Perfil";
                break;
            default:
                entity = "Cambio";
        }
        String action;
        if (SyncOperation.ACTION_DELETE.equals(op.action)) {
            action = "eliminación";
        } else if (SyncOperation.ACTION_CANCEL.equals(op.action)) {
            action = "cancelación";
        } else if (SyncOperation.ACTION_RESCHEDULE.equals(op.action)) {
            action = "reagendamiento";
        } else if (SyncOperation.ACTION_UPDATE_STATUS.equals(op.action)) {
            action = "cambio de estado";
        } else if (SyncOperation.ACTION_AUTHORIZE.equals(op.action)) {
            action = "autorización";
        } else if (SyncOperation.ACTION_RESULT.equals(op.action)
                || SyncOperation.ACTION_RESULTS.equals(op.action)) {
            action = "resultado";
        } else if (SyncOperation.ACTION_UPDATE.equals(op.action)) {
            action = "actualización";
        } else {
            action = "creación";
        }
        String state;
        if (SyncOperation.STATUS_CONFLICT.equals(op.status)) {
            state = "Conflicto";
        } else if (SyncOperation.STATUS_NEEDS_AUTH.equals(op.status)) {
            state = "Requiere inicio de sesión";
        } else if (SyncOperation.STATUS_REJECTED.equals(op.status)) {
            state = "Rechazado";
        } else {
            state = "Error de conexión";
        }
        return entity + " · " + action + " · " + state;
    }

    // -------------------- Procesamiento --------------------

    /** Debe llamarse siempre fuera del hilo principal. */
    public SyncOutcome syncPending(long userId) {
        if (!session.hasToken()) {
            return SyncOutcome.RETRY; // no enviar cola sin JWT/refresh válido
        }
        SyncOperationDao dao = database.syncOperationDao();
        dao.resetInFlight(userId);
        if (session.hasToken()) {
            dao.reenqueueAfterLogin(userId); // p.ej. 401 previo + JWT/refresh restaurado
        }

        List<SyncOperation> operations = dao.pending(userId);
        if (operations == null || operations.isEmpty()) {
            return SyncOutcome.OK;
        }

        boolean retry = false;
        boolean needsAuth = false;
        for (SyncOperation op : operations) {
            if (!NetworkUtils.isOnline(context)) {
                return SyncOutcome.RETRY;
            }

            op.status = SyncOperation.STATUS_IN_FLIGHT;
            dao.update(op);

            try {
                boolean ok = dispatch(op, dao);
                if (!ok) {
                    retry = true;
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
            if (database.syncOperationDao().countNeedsAuth(userId) > 0) {
                needsAuth = true;
            }
        }
        if (!retry) {
            touchSync();
        }
        if (needsAuth) {
            return SyncOutcome.NEEDS_AUTH;
        }
        return retry ? SyncOutcome.RETRY : SyncOutcome.OK;
    }

    private boolean dispatch(SyncOperation op, SyncOperationDao dao) throws IOException {
        String key = SyncOperation.ENTITY_APPOINTMENT.equals(op.entity)
                || SyncOperation.ENTITY_MEDICAL_RECORD.equals(op.entity)
                || SyncOperation.ENTITY_SCHEDULE.equals(op.entity)
                || (SyncOperation.ENTITY_LAB_ORDER.equals(op.entity)
                    && SyncOperation.ACTION_CREATE.equals(op.action))
                ? op.clientOpId : null;

        if (SyncOperation.ENTITY_APPOINTMENT.equals(op.entity)) {
            if (SyncOperation.ACTION_CANCEL.equals(op.action)) {
                Response<AppointmentDto> response = api.cancelAppointment(targetId(op)).execute();
                return handleAppointmentUpdate(op, response, dao, AppointmentUpdateType.CANCEL);
            }
            if (SyncOperation.ACTION_RESCHEDULE.equals(op.action)) {
                AppointmentRescheduleRequest request =
                        gson.fromJson(op.payloadJson, AppointmentRescheduleRequest.class);
                Response<AppointmentDto> response =
                        api.rescheduleAppointment(targetId(op), request).execute();
                return handleAppointmentUpdate(op, response, dao,
                        AppointmentUpdateType.RESCHEDULE);
            }
            if (SyncOperation.ACTION_UPDATE_STATUS.equals(op.action)) {
                AppointmentStatusRequest request =
                        gson.fromJson(op.payloadJson, AppointmentStatusRequest.class);
                Response<AppointmentDto> response =
                        api.updateAppointmentStatus(targetId(op), request).execute();
                return handleAppointmentUpdate(op, response, dao, AppointmentUpdateType.STATUS);
            }
            if (SyncOperation.ACTION_CREATE.equals(op.action)) {
                AppointmentCreateRequest request =
                        gson.fromJson(op.payloadJson, AppointmentCreateRequest.class);
                Response<AppointmentDto> response = api.createAppointment(request, key).execute();
                return handleResponse(op, response, dao, false);
            }
            dao.markFailure(op.id, SyncOperation.STATUS_REJECTED, op.attempts + 1,
                    "Operación de cita no reconocida");
            return true;
        }

        if (SyncOperation.ENTITY_MEDICAL_RECORD.equals(op.entity)) {
            if (SyncOperation.ACTION_DELETE.equals(op.action)) {
                Response<Void> response = api.deleteMedicalRecord(targetId(op)).execute();
                if (handleVoidResponse(op, response, dao)) {
                    database.medicalRecordDao().deleteById(op.localId);
                    return true;
                }
                return false;
            }
            MedicalRecordCreateRequest request = gson.fromJson(op.payloadJson, MedicalRecordCreateRequest.class);
            Response<MedicalRecordDto> response = api.createMedicalRecord(request, key).execute();
            return handleResponse(op, response, dao, false);
        }

        if (SyncOperation.ENTITY_SCHEDULE.equals(op.entity)) {
            if (SyncOperation.ACTION_DELETE.equals(op.action)) {
                Long version = op.expectedVersion > 0L ? op.expectedVersion : null;
                Response<Void> response = api.deleteSchedule(targetId(op), version).execute();
                if (handleVoidResponse(op, response, dao)) {
                    database.scheduleDao().deleteById(op.localId);
                    return true;
                }
                return false;
            }
            ScheduleCreateRequest request = gson.fromJson(op.payloadJson, ScheduleCreateRequest.class);
            Response<ScheduleDto> response = api.createSchedule(request, key).execute();
            return handleResponse(op, response, dao, false);
        }

        if (SyncOperation.ENTITY_LAB_ORDER.equals(op.entity)) {
            Long version = op.expectedVersion > 0L ? op.expectedVersion : null;
            Response<LabOrderDto> response;
            if (SyncOperation.ACTION_CREATE.equals(op.action)) {
                LabOrderCreateRequest request =
                        gson.fromJson(op.payloadJson, LabOrderCreateRequest.class);
                response = api.createLabOrder(request, key).execute();
            } else if (SyncOperation.ACTION_AUTHORIZE.equals(op.action)) {
                LabAuthorizeRequest request = gson.fromJson(op.payloadJson, LabAuthorizeRequest.class);
                response = api.authorizeLab(targetId(op), request, version).execute();
            } else if (SyncOperation.ACTION_RESULT.equals(op.action)) {
                LabResultRequest request = gson.fromJson(op.payloadJson, LabResultRequest.class);
                response = api.saveResult(targetId(op), request, version).execute();
            } else if (SyncOperation.ACTION_RESULTS.equals(op.action)) {
                LabResultsRequest request = gson.fromJson(op.payloadJson, LabResultsRequest.class);
                response = api.saveLabResults(targetId(op), request, version).execute();
            } else {
                dao.markFailure(op.id, SyncOperation.STATUS_REJECTED, op.attempts + 1,
                        "Operación de laboratorio no reconocida");
                return true;
            }
            return handleResponse(op, response, dao, false);
        }

        if (SyncOperation.ENTITY_PROFILE.equals(op.entity)) {
            ProfileUpdateRequest request = gson.fromJson(op.payloadJson, ProfileUpdateRequest.class);
            Response<UserDto> response = api.updateProfile(request).execute();
            if (response.isSuccessful()) {
                dao.markSynced(op.id, 0L);
                return true;
            }
            return handleError(op, response, dao);
        }

        dao.markFailure(op.id, SyncOperation.STATUS_REJECTED, op.attempts + 1,
                "Operación no reconocida");
        return true;
    }

    private static long targetId(SyncOperation op) {
        return op.serverId > 0L ? op.serverId : op.localId;
    }

    private boolean handleResponse(SyncOperation op, Response<?> response,
                                   SyncOperationDao dao, boolean cancellation) throws IOException {
        if (response.isSuccessful()) {
            Object body = response.body();
            if (body instanceof AppointmentDto) {
                AppointmentDto dto = (AppointmentDto) body;
                if (cancellation) {
                    // La cancelación no cambia el id; se actualiza el estado local si existe.
                    AppointmentCache row = findAppointment(dto.id);
                    if (row != null) {
                        row.status = "CANCELADA";
                        row.cachedAt = System.currentTimeMillis();
                        database.appointmentDao().insert(row);
                    }
                } else {
                    database.appointmentDao().deleteById(op.localId);
                    database.appointmentDao().insert(toCache(dto));
                }
                dao.markSynced(op.id, dto.id);
                return true;
            }
            if (body instanceof MedicalRecordDto) {
                MedicalRecordDto dto = (MedicalRecordDto) body;
                database.medicalRecordDao().deleteById(op.localId);
                database.medicalRecordDao().insert(toCache(dto));
                dao.markSynced(op.id, dto.id);
                return true;
            }
            if (body instanceof ScheduleDto) {
                ScheduleDto dto = (ScheduleDto) body;
                database.scheduleDao().deleteById(op.localId);
                database.scheduleDao().insert(toCache(dto));
                dao.markSynced(op.id, dto.id);
                return true;
            }
            if (body instanceof LabOrderDto) {
                LabOrderDto dto = (LabOrderDto) body;
                if (op.localId < 0L) {
                    database.labOrderDao().deleteById(op.localId);
                }
                database.labOrderDao().insert(toCache(dto));
                dao.markSynced(op.id, dto.id);
                return true;
            }
            dao.markFailure(op.id, SyncOperation.STATUS_FAILED, op.attempts + 1,
                    "El servidor no devolvió datos");
            return false;
        }
        return handleError(op, response, dao);
    }

    /** Aplica cambios al id real; confirmar/finalizar nunca libera el horario. */
    private boolean handleAppointmentUpdate(SyncOperation op, Response<AppointmentDto> response,
                                            SyncOperationDao dao, AppointmentUpdateType updateType)
            throws IOException {
        if (response.isSuccessful()) {
            AppointmentDto dto = response.body();
            if (dto == null) {
                dao.markFailure(op.id, SyncOperation.STATUS_FAILED, op.attempts + 1,
                        "El servidor no devolvió datos");
                return false;
            }
            AppointmentCache row = findAppointment(dto.id);
            if (row == null && op.localId > 0L) {
                row = findAppointment(op.localId);
            }
            if (row != null) {
                row.status = dto.status;
                if (updateType == AppointmentUpdateType.RESCHEDULE) {
                    long oldAt = row.scheduledAt;
                    row.scheduledAt = dto.scheduledAt;
                    row.reason = dto.reason;
                    if (oldAt != dto.scheduledAt) {
                        markSlotOccupied(row.staffId, dto.scheduledAt);
                        releaseSlotIfFree(row.staffId, oldAt);
                    }
                } else if (updateType == AppointmentUpdateType.CANCEL) {
                    releaseSlotIfFree(row.staffId, row.scheduledAt);
                }
                row.cachedAt = System.currentTimeMillis();
                database.appointmentDao().insert(row);
            } else if (updateType != AppointmentUpdateType.CANCEL) {
                database.appointmentDao().insert(toCache(dto));
            }
            dao.markSynced(op.id, dto.id);
            return true;
        }
        return handleError(op, response, dao);
    }

    private AppointmentCache findAppointment(long id) {
        for (AppointmentCache row : database.appointmentDao().list(null, null, 0L,
                Long.MAX_VALUE)) {
            if (row.id == id) {
                return row;
            }
        }
        return null;
    }

    private boolean handleVoidResponse(SyncOperation op, Response<Void> response,
                                       SyncOperationDao dao) {
        if (response.isSuccessful() || response.code() == 404) {
            dao.markSynced(op.id, op.serverId);
            return true;
        }
        try {
            return handleError(op, response, dao);
        } catch (IOException e) {
            dao.markFailure(op.id, SyncOperation.STATUS_FAILED, op.attempts + 1,
                    "No se pudo conectar con el servidor.");
            return false;
        }
    }

    private boolean handleError(SyncOperation op, Response<?> response,
                                SyncOperationDao dao) throws IOException {
        int code = response.code();
        if (code == 401) {
            dao.markAllNeedsAuth(op.userId, NEEDS_AUTH_MESSAGE);
            dao.markNeedsAuth(op.id, NEEDS_AUTH_MESSAGE);
            return true;
        }
        String message = errorMessage(response);
        String status;
        boolean retry;
        if (code == 409) {
            status = SyncOperation.STATUS_CONFLICT;
            retry = false;
        } else if (code == 400 || code == 403) {
            status = SyncOperation.STATUS_REJECTED;
            retry = false;
        } else if (code >= 500) {
            status = SyncOperation.STATUS_FAILED;
            retry = true;
        } else {
            status = SyncOperation.STATUS_REJECTED;
            retry = false;
        }
        dao.markFailure(op.id, status, op.attempts + 1, message);
        return !retry;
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

    private SyncOperation newOperation(long userId, String entity, String action,
                                        long localId, long expectedVersion, Object payload) {
        SyncOperation op = new SyncOperation();
        op.userId = userId;
        op.clientOpId = UUID.randomUUID().toString();
        op.entity = entity;
        op.action = action;
        op.payloadJson = payload == null ? null : gson.toJson(payload);
        op.localId = localId;
        op.expectedVersion = expectedVersion;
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
        row.appointmentId = dto.appointmentId;
        row.createdAt = dto.createdAt;
        row.cachedAt = System.currentTimeMillis();
        return row;
    }

    private static ScheduleCache toCache(ScheduleDto dto) {
        ScheduleCache row = new ScheduleCache();
        row.id = dto.id;
        row.doctorId = dto.doctorId;
        row.doctorName = dto.doctorName;
        row.startAt = dto.startAt;
        row.endAt = dto.endAt;
        row.status = dto.status;
        row.updatedAt = dto.updatedAt;
        row.cachedAt = System.currentTimeMillis();
        return row;
    }

    private static UserCache toCache(UserDto dto) {
        UserCache row = new UserCache();
        row.id = dto.id;
        row.fullName = dto.fullName;
        row.email = dto.email;
        row.phone = dto.phone;
        row.sex = dto.sex;
        row.birthDate = dto.birthDate;
        row.code = dto.code;
        row.bloodType = dto.bloodType;
        row.specialty = dto.specialty;
        row.institution = dto.institution;
        row.role = dto.role;
        row.active = dto.active;
        row.address = dto.address;
        row.services = dto.services;
        row.cachedAt = System.currentTimeMillis();
        return row;
    }

    private static UserCache toCache(UserSummaryDto dto, String category) {
        UserCache row = new UserCache();
        row.id = dto.id;
        row.fullName = dto.fullName;
        row.email = dto.email;
        row.phone = dto.phone;
        row.code = dto.code;
        row.role = dto.role;
        row.specialty = dto.specialty;
        row.institution = dto.institution;
        row.address = dto.address;
        row.services = dto.services;
        row.category = category;
        // Los catálogos sólo incluyen usuarios habilitados; el estado se conserva al mezclar.
        row.active = true;
        row.cachedAt = System.currentTimeMillis();
        return row;
    }

    private static LabOrderCache toCache(LabOrderDto dto) {
        LabOrderCache row = new LabOrderCache();
        row.id = dto.id;
        row.patientId = dto.patientId;
        row.orderedById = dto.orderedById;
        row.patientName = dto.patientName;
        row.examName = dto.examName;
        row.status = dto.status;
        row.note = dto.note;
        row.orderedByName = dto.orderedByName;
        row.labName = dto.labName;
        row.createdAt = dto.createdAt;
        row.authorized = dto.authorized;
        row.updatedAt = dto.updatedAt;
        row.resultsJson = dto.results == null || dto.results.isEmpty()
                ? null : new Gson().toJson(dto.results);
        row.cachedAt = System.currentTimeMillis();
        return row;
    }
}
