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

    @Query("DELETE FROM schedule_cache WHERE id > 0")
    void deleteSynced();

    @Query("DELETE FROM schedule_cache WHERE id = :id")
    void deleteById(long id);

    @Query("SELECT MIN(id) FROM schedule_cache WHERE id < 0")
    Long minLocalId();
}
