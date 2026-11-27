package sv.edu.ues.medichart.data.local;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import sv.edu.ues.medichart.data.local.dao.AppointmentDao;
import sv.edu.ues.medichart.data.local.dao.LabOrderDao;
import sv.edu.ues.medichart.data.local.dao.MedicalRecordDao;
import sv.edu.ues.medichart.data.local.dao.ScheduleDao;
import sv.edu.ues.medichart.data.local.dao.SyncOperationDao;
import sv.edu.ues.medichart.data.local.entity.AppointmentCache;
import sv.edu.ues.medichart.data.local.entity.LabOrderCache;
import sv.edu.ues.medichart.data.local.entity.MedicalRecordCache;
import sv.edu.ues.medichart.data.local.entity.ScheduleCache;
import sv.edu.ues.medichart.data.local.entity.SyncOperation;

/** Base local de MediChart: caché de lectura y cola de escrituras pendientes. */
@Database(entities = {
        AppointmentCache.class,
        MedicalRecordCache.class,
        ScheduleCache.class,
        LabOrderCache.class,
        SyncOperation.class
}, version = 2, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `schedule_cache` ("
                    + "`id` INTEGER NOT NULL, "
                    + "`doctorId` INTEGER NOT NULL, "
                    + "`doctorName` TEXT, "
                    + "`startAt` INTEGER NOT NULL, "
                    + "`endAt` INTEGER NOT NULL, "
                    + "`status` TEXT, "
                    + "`updatedAt` INTEGER NOT NULL, "
                    + "`cachedAt` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`id`))");
            database.execSQL("CREATE TABLE IF NOT EXISTS `lab_order_cache` ("
                    + "`id` INTEGER NOT NULL, "
                    + "`patientId` INTEGER NOT NULL, "
                    + "`orderedById` INTEGER NOT NULL, "
                    + "`patientName` TEXT, "
                    + "`examName` TEXT, "
                    + "`status` TEXT, "
                    + "`note` TEXT, "
                    + "`orderedByName` TEXT, "
                    + "`labName` TEXT, "
                    + "`createdAt` INTEGER NOT NULL, "
                    + "`authorized` INTEGER NOT NULL, "
                    + "`updatedAt` INTEGER NOT NULL, "
                    + "`cachedAt` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`id`))");
            database.execSQL("ALTER TABLE `sync_operations` "
                    + "ADD COLUMN `expectedVersion` INTEGER NOT NULL DEFAULT 0");
        }
    };

    public abstract AppointmentDao appointmentDao();

    public abstract MedicalRecordDao medicalRecordDao();

    public abstract ScheduleDao scheduleDao();

    public abstract LabOrderDao labOrderDao();

    public abstract SyncOperationDao syncOperationDao();
}
