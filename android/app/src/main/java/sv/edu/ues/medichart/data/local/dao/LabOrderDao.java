package sv.edu.ues.medichart.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.medichart.data.local.entity.LabOrderCache;

@Dao
public interface LabOrderDao {

    @Query("SELECT * FROM lab_order_cache "
            + "WHERE (:patientId IS NULL OR patientId = :patientId) "
            + "AND (:orderedById IS NULL OR orderedById = :orderedById) "
            + "ORDER BY createdAt DESC")
    List<LabOrderCache> list(Long patientId, Long orderedById);

    @Query("SELECT * FROM lab_order_cache WHERE id = :id")
    LabOrderCache findById(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(LabOrderCache row);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<LabOrderCache> rows);

    @Query("DELETE FROM lab_order_cache WHERE id > 0 "
            + "AND (:patientId IS NULL OR patientId = :patientId) "
            + "AND (:orderedById IS NULL OR orderedById = :orderedById)")
    void deleteSynced(Long patientId, Long orderedById);

    @Query("DELETE FROM lab_order_cache WHERE id = :id")
    void deleteById(long id);

    @Query("SELECT MIN(id) FROM lab_order_cache WHERE id < 0")
    Long minLocalId();
}
