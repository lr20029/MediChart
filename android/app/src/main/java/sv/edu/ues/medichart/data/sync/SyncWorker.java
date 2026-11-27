package sv.edu.ues.medichart.data.sync;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import sv.edu.ues.medichart.MediChartApp;
import sv.edu.ues.medichart.util.SessionManager;

/** Envía la cola local de citas y visitas cuando hay red. */
public class SyncWorker extends Worker {

    public static final String KEY_USER_ID = "user_id";

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        long userId = getInputData().getLong(KEY_USER_ID, -1L);
        if (userId <= 0L) {
            SessionManager session = new SessionManager(getApplicationContext());
            userId = session.getUserId();
        }
        if (userId <= 0L) {
            return Result.success();
        }

        SyncRepository repository = MediChartApp.get(getApplicationContext()).getSyncRepository();
        SyncRepository.SyncOutcome outcome = repository.syncPending(userId);

        Data output = new Data.Builder().putInt("outcome", outcome.ordinal()).build();
        if (outcome == SyncRepository.SyncOutcome.RETRY) {
            return Result.retry();
        }
        return Result.success(output);
    }
}
