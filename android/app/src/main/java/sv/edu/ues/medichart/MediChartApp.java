package sv.edu.ues.medichart;

import android.app.Application;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.room.Room;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.google.gson.Gson;

import sv.edu.ues.medichart.data.local.AppDatabase;
import sv.edu.ues.medichart.data.remote.ApiClient;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.sync.SyncRepository;
import sv.edu.ues.medichart.data.sync.SyncWorker;
import sv.edu.ues.medichart.util.SessionManager;

/** Punto de entrada: cliente de la API, sesión y ejecución en segundo plano. */
public class MediChartApp extends Application {

    private static final String TAG = "MediChartApp";

    private static MediChartApp instance;

    private SessionManager session;
    private AppRepository repository;
    private AppDatabase database;
    private SyncRepository syncRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        session = new SessionManager(this);
        repository = new AppRepository(this);
        database = Room.databaseBuilder(this, AppDatabase.class, "medichart.db")
                .addMigrations(AppDatabase.MIGRATION_1_2)
                .build();
        syncRepository = new SyncRepository(this, database);
    }

    public static MediChartApp get(Context context) {
        return (MediChartApp) context.getApplicationContext();
    }

    public SessionManager getSession() {
        return session;
    }

    public AppRepository getRepository() {
        return repository;
    }

    public AppDatabase getDatabase() {
        return database;
    }

    public SyncRepository getSyncRepository() {
        return syncRepository;
    }

    /** Programa el envío de la cola local; WorkManager espera a que haya red. */
    public void scheduleSync() {
        long userId = session.getUserId();
        if (userId <= 0L) {
            return;
        }
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        Data input = new Data.Builder().putLong(SyncWorker.KEY_USER_ID, userId).build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(constraints)
                .setInputData(input)
                .build();
        WorkManager.getInstance(this)
                .beginUniqueWork("medichart-sync-" + userId, ExistingWorkPolicy.KEEP, request)
                .enqueue();
    }

    /** Ejecuta una tarea genérica fuera del hilo principal. */
    public void runAsync(Runnable task) {
        executor.execute(() -> {
            try {
                task.run();
            } catch (Exception e) {
                Log.e(TAG, "Error ejecutando tarea en segundo plano", e);
            }
        });
    }

    public void runOnMain(Runnable task) {
        mainHandler.post(task);
    }
}
