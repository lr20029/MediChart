package sv.edu.ues.medichart.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Copia local de un bloque horario. Los ids negativos son operaciones pendientes. */
@Entity(tableName = "schedule_cache")
public class ScheduleCache {

    @PrimaryKey
    public long id;
    public long doctorId;
    public String doctorName;
    public long startAt;
    public long endAt;
    public String status;
    public long updatedAt;
    public long cachedAt;

    public ScheduleCache() {
    }
}
