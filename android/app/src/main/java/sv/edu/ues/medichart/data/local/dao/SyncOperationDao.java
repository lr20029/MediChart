package sv.edu.ues.medichart.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

import sv.edu.ues.medichart.data.local.entity.SyncOperation;

@Dao
public interface SyncOperationDao {

    @Insert
    long insert(SyncOperation operation);

    @Update
    void update(SyncOperation operation);

    @Query("SELECT * FROM sync_operations WHERE userId = :userId "
            + "AND status IN ('PENDING', 'FAILED') ORDER BY createdAt ASC")
    List<SyncOperation> pending(long userId);

    @Query("SELECT * FROM sync_operations WHERE id = :id")
    SyncOperation findById(long id);

    @Query("SELECT * FROM sync_operations WHERE userId = :userId "
            + "AND entity = 'APPOINTMENT' AND action = 'CREATE' AND localId = :localId "
            + "AND status IN ('PENDING', 'FAILED', 'NEEDS_AUTH', 'IN_FLIGHT') LIMIT 1")
    SyncOperation findAppointmentCreate(long userId, long localId);

    @Query("DELETE FROM sync_operations WHERE userId = :userId "
            + "AND entity = 'APPOINTMENT' AND action = 'CREATE' AND localId = :localId")
    void deleteAppointmentCreate(long userId, long localId);

    @Query("UPDATE sync_operations SET status = 'PENDING' "
            + "WHERE userId = :userId AND status = 'IN_FLIGHT'")
    void resetInFlight(long userId);

    @Query("SELECT COUNT(*) FROM sync_operations WHERE userId = :userId "
            + "AND status IN ('PENDING', 'FAILED', 'CONFLICT', 'REJECTED')")
    int countAttention(long userId);

    @Query("SELECT COUNT(*) FROM sync_operations WHERE userId = :userId AND status = 'NEEDS_AUTH'")
    int countNeedsAuth(long userId);

    @Query("SELECT * FROM sync_operations WHERE userId = :userId "
            + "AND status IN ('PENDING', 'FAILED', 'CONFLICT', 'REJECTED', 'NEEDS_AUTH') "
            + "ORDER BY createdAt DESC")
    List<SyncOperation> attention(long userId);

    @Query("UPDATE sync_operations SET status = 'PENDING', attempts = 0, lastError = NULL "
            + "WHERE id = :id AND userId = :userId")
    void retry(long id, long userId);

    @Query("UPDATE sync_operations SET status = 'SYNCED', lastError = NULL "
            + "WHERE id = :id AND userId = :userId")
    void discard(long id, long userId);

    @Query("UPDATE sync_operations SET status = 'NEEDS_AUTH', attempts = attempts + 1, "
            + "lastError = :error WHERE id = :id")
    void markNeedsAuth(long id, String error);

    @Query("UPDATE sync_operations SET status = 'NEEDS_AUTH', lastError = :error "
            + "WHERE userId = :userId AND status IN ('PENDING', 'FAILED')")
    void markAllNeedsAuth(long userId, String error);

    @Query("UPDATE sync_operations SET status = 'PENDING', lastError = NULL "
            + "WHERE userId = :userId AND status = 'NEEDS_AUTH'")
    void reenqueueAfterLogin(long userId);

    @Query("UPDATE sync_operations SET status = 'SYNCED', serverId = :serverId, "
            + "lastError = NULL WHERE id = :id")
    void markSynced(long id, long serverId);

    @Query("UPDATE sync_operations SET status = :status, attempts = :attempts, "
            + "lastError = :error WHERE id = :id")
    void markFailure(long id, String status, int attempts, String error);
}
