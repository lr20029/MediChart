package sv.edu.ues.medichart.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Copia local de un registro médico. Los ids negativos son operaciones pendientes. */
@Entity(tableName = "medical_record_cache")
public class MedicalRecordCache {

    @PrimaryKey
    public long id;
    public long patientId;
    public long createdById;
    public String createdByName;
    public String type;
    public String title;
    public String description;
    public String bloodPressure;
    public String temperature;
    public String heartRate;
    public String symptoms;
    public String notes;
    public String diagnosis;
    public String prescription;
    /** Cita a la que pertenece el registro (0 si no está asociado). */
    public long appointmentId;
    public long createdAt;
    public long cachedAt;

    public MedicalRecordCache() {
    }
}
