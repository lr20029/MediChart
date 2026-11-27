package sv.edu.ues.medichart.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Copia local de una cita. Los ids negativos son operaciones aún no sincronizadas. */
@Entity(tableName = "appointment_cache")
public class AppointmentCache {

    @PrimaryKey
    public long id;
    public long patientId;
    public long staffId;
    public long scheduledAt;
    public String patientName;
    public String staffName;
    public String specialty;
    public String reason;
    public String place;
    public String status;
    public long cachedAt;

    public AppointmentCache() {
    }
}
