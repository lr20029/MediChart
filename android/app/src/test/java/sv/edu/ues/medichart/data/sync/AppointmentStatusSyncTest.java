package sv.edu.ues.medichart.data.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.google.gson.Gson;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Method;

import retrofit2.http.PUT;
import sv.edu.ues.medichart.data.local.AppDatabase;
import sv.edu.ues.medichart.data.local.entity.SyncOperation;
import sv.edu.ues.medichart.data.remote.ApiService;
import sv.edu.ues.medichart.data.remote.dto.AppointmentStatusRequest;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AppointmentStatusSyncTest {

    private final Gson gson = new Gson();
    private AppDatabase database;
    private SyncRepository repository;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        repository = new SyncRepository(context, database);
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void statusRequest_serializesBackendBody() {
        assertEquals("{\"status\":\"CONFIRMADA\"}",
                gson.toJson(new AppointmentStatusRequest("CONFIRMADA")));
        assertEquals("FINALIZADA", gson.fromJson("{\"status\":\"FINALIZADA\"}",
                AppointmentStatusRequest.class).status);
    }

    @Test
    public void enqueueStatus_usesSpecificActionAndServerId() {
        long operationId = repository.enqueueAppointmentStatus(7L, 42L,
                new AppointmentStatusRequest("CONFIRMADA"));

        SyncOperation operation = database.syncOperationDao().findById(operationId);
        assertNotNull(operation);
        assertEquals(SyncOperation.ENTITY_APPOINTMENT, operation.entity);
        assertEquals(SyncOperation.ACTION_UPDATE_STATUS, operation.action);
        assertNotEquals(SyncOperation.ACTION_CREATE, operation.action);
        assertEquals(42L, operation.localId);
        assertEquals(42L, operation.serverId);
        assertEquals(SyncOperation.STATUS_PENDING, operation.status);
        assertEquals("CONFIRMADA", gson.fromJson(operation.payloadJson,
                AppointmentStatusRequest.class).status);
    }

    @Test
    public void apiStatusAction_usesPutStatusEndpoint() throws NoSuchMethodException {
        Method method = ApiService.class.getMethod("updateAppointmentStatus",
                long.class, AppointmentStatusRequest.class);
        PUT put = method.getAnnotation(PUT.class);

        assertNotNull(put);
        assertEquals("appointments/{id}/status", put.value());
    }
}
