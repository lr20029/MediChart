package sv.edu.ues.medichart.data.local;

import androidx.room.Database;
import androidx.room.RoomDatabase;

import sv.edu.ues.medichart.data.local.dao.AppointmentDao;
import sv.edu.ues.medichart.data.local.dao.MedicalRecordDao;
import sv.edu.ues.medichart.data.local.dao.SyncOperationDao;
import sv.edu.ues.medichart.data.local.entity.AppointmentCache;
import sv.edu.ues.medichart.data.local.entity.MedicalRecordCache;
import sv.edu.ues.medichart.data.local.entity.SyncOperation;

/** Base local de MediChart: caché de lectura y cola de escrituras pendientes. */
@Database(entities = {
        AppointmentCache.class,
        MedicalRecordCache.class,
        SyncOperation.class
}, version = 1, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    public abstract AppointmentDao appointmentDao();

    public abstract MedicalRecordDao medicalRecordDao();

    public abstract SyncOperationDao syncOperationDao();
}
