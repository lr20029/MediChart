package sv.edu.ues.medichart.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

import sv.edu.ues.medichart.data.local.entity.AppointmentCache;

@Dao
public abstract class AppointmentDao {

    @Query("SELECT * FROM appointment_cache WHERE (:patientId IS NULL OR patientId = :patientId) "
            + "AND (:staffId IS NULL OR staffId = :staffId) "
            + "AND scheduledAt >= :from AND scheduledAt <= :to ORDER BY scheduledAt ASC")
    public abstract List<AppointmentCache> list(Long patientId, Long staffId, long from, long to);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void insertAll(List<AppointmentCache> rows);

    @Query("SELECT * FROM appointment_cache WHERE id = :id")
    public abstract AppointmentCache findById(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void insert(AppointmentCache row);

    @Query("DELETE FROM appointment_cache WHERE id > 0 "
            + "AND (:patientId IS NULL OR patientId = :patientId) "
            + "AND (:staffId IS NULL OR staffId = :staffId) "
            + "AND scheduledAt >= :from AND scheduledAt <= :to")
    public abstract void deleteSynced(Long patientId, Long staffId, long from, long to);

    @Query("SELECT COUNT(*) FROM appointment_cache "
            + "WHERE staffId = :staffId AND scheduledAt = :at AND status != 'CANCELADA'")
    public abstract int countActiveAt(long staffId, long at);

    @Query("SELECT COUNT(*) FROM appointment_cache "
            + "WHERE patientId = :patientId AND scheduledAt = :at AND status != 'CANCELADA'")
    public abstract int countActiveForPatientAt(long patientId, long at);

    @Query("DELETE FROM appointment_cache WHERE id = :id")
    public abstract void deleteById(long id);

    @Query("SELECT MIN(id) FROM appointment_cache WHERE id < 0")
    public abstract Long minLocalId();

    @Transaction
    public void replaceSynced(List<AppointmentCache> rows, Long patientId, Long staffId,
                              long from, long to) {
        deleteSynced(patientId, staffId, from, to);
        insertAll(rows);
    }
}
