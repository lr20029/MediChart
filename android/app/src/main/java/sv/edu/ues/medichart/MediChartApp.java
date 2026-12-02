package sv.edu.ues.medichart;

import android.app.Application;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.room.Room;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.gson.Gson;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import sv.edu.ues.medichart.data.local.AppDatabase;
import sv.edu.ues.medichart.data.remote.ApiClient;
import sv.edu.ues.medichart.data.remote.ApiService;
import sv.edu.ues.medichart.data.remote.AppRepository;
import sv.edu.ues.medichart.data.sync.DownloadWorker;
import sv.edu.ues.medichart.data.sync.SyncRepository;
import sv.edu.ues.medichart.data.sync.SyncWorker;
import sv.edu.ues.medichart.util.SessionManager;
import sv.edu.ues.medichart.util.ThemeHelper;

/** Punto de entrada: cliente de la API, sesión y ejecución en segundo plano. */
public class MediChartApp extends Application {

    private static final String TAG = "MediChartApp";

    private static MediChartApp instance;

    private SessionManager session;
    private AppRepository repository;
    private AppDatabase database;
    private SyncRepository syncRepository;
    private ConnectivityManager connectivityManager;
    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    scheduleSync();
                }

                @Override
                public void onCapabilitiesChanged(Network network,
                                                  NetworkCapabilities networkCapabilities) {
                    scheduleSync();
                }
            };
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeHelper.apply(this);
        instance = this;
        session = new SessionManager(this);
        repository = new AppRepository(this);
        database = Room.databaseBuilder(this, AppDatabase.class, "medichart.db")
                .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3,
                        AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5)
                .build();
        syncRepository = new SyncRepository(this, database);
        connectivityManager = getSystemService(ConnectivityManager.class);
        if (connectivityManager != null) {
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
        }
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

    public ApiService getApiService() {
        return ApiClient.getInstance(this);
    }

    public AppDatabase getDatabase() {
        return database;
    }

    public SyncRepository getSyncRepository() {
        return syncRepository;
    }

    /** Programa envío y descarga automáticos; WorkManager espera a que haya red. */
    public void scheduleSync() {
        long userId = session.getUserId();
        // Offline no crea sesión server: sin JWT/refresh se conserva cola, no se sube.
        if (userId <= 0L || !session.hasToken()) {
            return;
        }
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        Data input = new Data.Builder().putLong(SyncWorker.KEY_USER_ID, userId).build();

        OneTimeWorkRequest upload = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(constraints)
                .setInputData(input)
                .build();
        OneTimeWorkRequest download = new OneTimeWorkRequest.Builder(DownloadWorker.class)
                .setConstraints(constraints)
                .setInputData(input)
                .build();
        WorkManager.getInstance(this)
                .beginUniqueWork("medichart-sync-" + userId, ExistingWorkPolicy.KEEP, upload)
                .then(download)
                .enqueue();

        PeriodicWorkRequest periodic = new PeriodicWorkRequest.Builder(
                DownloadWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(input)
                .build();
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "medichart-download-" + userId,
                ExistingPeriodicWorkPolicy.KEEP,
                periodic);
    }

    @Override
    public void onTerminate() {
        if (connectivityManager != null) {
            connectivityManager.unregisterNetworkCallback(networkCallback);
        }
        super.onTerminate();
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
