package sv.edu.ues.medichart.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

import sv.edu.ues.medichart.data.local.entity.MedicalRecordCache;

@Dao
public abstract class MedicalRecordDao {

    @Query("SELECT * FROM medical_record_cache WHERE patientId = :patientId "
            + "AND (:type IS NULL OR UPPER(type) = UPPER(:type)) ORDER BY createdAt DESC")
    public abstract List<MedicalRecordCache> list(long patientId, String type);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void insertAll(List<MedicalRecordCache> rows);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void insert(MedicalRecordCache row);

    @Query("DELETE FROM medical_record_cache WHERE patientId = :patientId AND id > 0")
    public abstract void deleteSynced(long patientId);

    @Query("DELETE FROM medical_record_cache WHERE id = :id")
    public abstract void deleteById(long id);

    @Query("SELECT MIN(id) FROM medical_record_cache WHERE id < 0")
    public abstract Long minLocalId();

    @Transaction
    public void replaceSynced(long patientId, List<MedicalRecordCache> rows) {
        deleteSynced(patientId);
        insertAll(rows);
    }
}
