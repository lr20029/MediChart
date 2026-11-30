package sv.edu.ues.medichart.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Copia local de una orden de laboratorio; ids negativos = cambios pendientes. */
@Entity(tableName = "lab_order_cache")
public class LabOrderCache {

    @PrimaryKey
    public long id;
    public long patientId;
    public long orderedById;
    public String patientName;
    public String examName;
    public String status;
    public String note;
    public String orderedByName;
    public String labName;
    public long createdAt;
    public boolean authorized;
    public long updatedAt;
    /** Resultados clave-valor serializados como JSON. */
    public String resultsJson;
    public long cachedAt;

    public LabOrderCache() {
    }
}
