package sv.edu.ues.medichart.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.medichart.data.local.entity.ScheduleCache;

@Dao
public interface ScheduleDao {

    @Query("SELECT * FROM schedule_cache WHERE (:doctorId IS NULL OR doctorId = :doctorId) "
            + "ORDER BY startAt ASC")
    List<ScheduleCache> list(Long doctorId);

    @Query("SELECT * FROM schedule_cache WHERE id = :id")
    ScheduleCache findById(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(ScheduleCache row);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<ScheduleCache> rows);

    @Query("DELETE FROM schedule_cache WHERE id > 0 "
            + "AND (:doctorId IS NULL OR doctorId = :doctorId)")
    void deleteSynced(Long doctorId);

    @Query("UPDATE schedule_cache SET status = :status "
            + "WHERE doctorId = :doctorId AND startAt <= :at AND endAt > :at")
    void setStatusAt(long doctorId, long at, String status);

    @Query("DELETE FROM schedule_cache WHERE id = :id")
    void deleteById(long id);

    @Query("SELECT MIN(id) FROM schedule_cache WHERE id < 0")
    Long minLocalId();

    default void replaceSynced(Long doctorId, List<ScheduleCache> rows) {
        deleteSynced(doctorId);
        insertAll(rows);
    }
}
