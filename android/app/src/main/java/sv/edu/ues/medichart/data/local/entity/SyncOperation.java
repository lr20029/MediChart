package sv.edu.ues.medichart.data.local.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Operación pendiente de enviar al backend. */
@Entity(tableName = "sync_operations", indices = {
        @Index(value = {"status", "createdAt"}),
        @Index(value = {"clientOpId"}, unique = true)
})
public class SyncOperation {

    public static final String ENTITY_APPOINTMENT = "APPOINTMENT";
    public static final String ENTITY_MEDICAL_RECORD = "MEDICAL_RECORD";
    public static final String ENTITY_SCHEDULE = "SCHEDULE";
    public static final String ENTITY_LAB_ORDER = "LAB_ORDER";
    public static final String ENTITY_PROFILE = "PROFILE";

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_RESCHEDULE = "RESCHEDULE";
    public static final String ACTION_UPDATE_STATUS = "UPDATE_STATUS";
    public static final String ACTION_AUTHORIZE = "AUTHORIZE";
    public static final String ACTION_RESULT = "RESULT";
    public static final String ACTION_RESULTS = "RESULTS";
    public static final String ACTION_UPDATE = "UPDATE";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_IN_FLIGHT = "IN_FLIGHT";
    public static final String STATUS_SYNCED = "SYNCED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_NEEDS_AUTH = "NEEDS_AUTH";
    public static final String STATUS_CONFLICT = "CONFLICT";
    public static final String STATUS_REJECTED = "REJECTED";

    @PrimaryKey(autoGenerate = true)
    public long id;
    public long userId;
    public String clientOpId;
    public String entity;
    public String action;
    public String payloadJson;
    public long localId;
    public long serverId;
    /** Versión del registro leída en el servidor; 0 cuando no aplica. */
    public long expectedVersion;
    public String status;
    public int attempts;
    public String lastError;
    public long createdAt;

    public SyncOperation() {
    }
}
