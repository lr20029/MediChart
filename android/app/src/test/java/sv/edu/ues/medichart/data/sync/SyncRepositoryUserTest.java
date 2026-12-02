package sv.edu.ues.medichart.data.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;
import java.util.List;

import sv.edu.ues.medichart.data.local.AppDatabase;
import sv.edu.ues.medichart.data.local.entity.UserCache;
import sv.edu.ues.medichart.data.remote.dto.UserDto;
import sv.edu.ues.medichart.data.remote.dto.UserSummaryDto;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SyncRepositoryUserTest {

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
    public void offlineLogin_requiresActiveAccountAndVerifiedPassword() {
        UserDto user = fullUser(7L, "persona@example.com", "PACIENTE");
        repository.saveCurrentUser(user);

        assertNull(repository.findUserForLogin(user.email, "123456"));
        assertNull(repository.findUserForLogin(user.email, "secreto"));

        repository.savePasswordHash(user.email, "secreto");
        assertNotNull(repository.findUserForLogin(user.email, "secreto"));
        assertNull(repository.findUserForLogin(user.email, "incorrecta"));

        user.active = false;
        repository.saveCurrentUser(user);
        assertNull(repository.findUserForLogin(user.email, "secreto"));
    }

    @Test
    public void demoCatalogUser_keepsDocumentedOfflineLogin() {
        UserSummaryDto demo = summary(1L, "paciente@medichart.com", "PACIENTE");
        repository.replaceUserCatalog("PATIENT", Collections.singletonList(demo));

        assertNotNull(repository.findUserForLogin(demo.email, "123456"));
        assertNull(repository.findUserForLogin(demo.email, "otra"));

        UserSummaryDto regular = summary(2L, "regular@example.com", "PACIENTE");
        repository.replaceUserCatalog("PATIENT", Collections.singletonList(regular));
        assertNull(repository.findUserForLogin(regular.email, "123456"));
    }

    @Test
    public void catalogAndCurrentUser_mergeWithoutLosingFullDataOrHash() {
        UserDto full = fullUser(7L, "persona@example.com", "PACIENTE");
        repository.saveCurrentUser(full);
        repository.savePasswordHash(full.email, "secreto");
        String hash = database.userDao().findById(full.id).passwordHash;

        UserSummaryDto summary = summary(full.id, full.email, full.role);
        summary.fullName = "Nombre actualizado";
        repository.replaceUserCatalog("ALL", Collections.singletonList(summary));

        UserCache merged = database.userDao().findById(full.id);
        assertEquals("Nombre actualizado", merged.fullName);
        assertEquals(full.sex, merged.sex);
        assertEquals(full.birthDate, merged.birthDate);
        assertEquals(full.bloodType, merged.bloodType);
        assertEquals(full.address, merged.address);
        assertEquals(hash, merged.passwordHash);
        assertTrue(merged.active);

        UserDto partial = new UserDto();
        partial.id = full.id;
        partial.role = full.role;
        partial.active = true;
        repository.saveCurrentUser(partial);
        merged = database.userDao().findById(full.id);
        assertEquals("Nombre actualizado", merged.fullName);
        assertEquals(full.email, merged.email);
        assertEquals(hash, merged.passwordHash);
    }

    @Test
    public void search_filtersByRealRoleEvenInUnifiedCatalog() {
        database.userDao().insert(cached(1L, "doctor@example.com", "DOCTOR", "DOCTOR"));
        database.userDao().insert(cached(2L, "paciente@example.com", "PACIENTE", "ALL"));
        database.userDao().insert(cached(3L, "lab@example.com", "LABORATORIO", "ALL"));
        database.userDao().insert(cached(4L, "incorrecto@example.com", "PACIENTE", "DOCTOR"));

        List<UserCache> patients = repository.searchUsers("", "PATIENT");
        assertEquals(1, patients.size());
        assertEquals(2L, patients.get(0).id);

        List<UserCache> doctors = repository.searchUsers("", "DOCTOR");
        assertEquals(1, doctors.size());
        assertEquals(1L, doctors.get(0).id);

        List<UserCache> labs = repository.searchUsers("", "LAB");
        assertEquals(1, labs.size());
        assertEquals(3L, labs.get(0).id);
    }

    private static UserDto fullUser(long id, String email, String role) {
        UserDto user = new UserDto();
        user.id = id;
        user.fullName = "Persona completa";
        user.email = email;
        user.phone = "70000000";
        user.sex = "F";
        user.birthDate = "1990-01-02";
        user.code = "COD-1";
        user.bloodType = "O+";
        user.role = role;
        user.active = true;
        user.address = "San Salvador";
        user.services = "Consulta";
        return user;
    }

    private static UserSummaryDto summary(long id, String email, String role) {
        UserSummaryDto user = new UserSummaryDto();
        user.id = id;
        user.fullName = "Resumen";
        user.email = email;
        user.role = role;
        return user;
    }

    private static UserCache cached(long id, String email, String role, String category) {
        UserCache user = new UserCache();
        user.id = id;
        user.fullName = email;
        user.email = email;
        user.role = role;
        user.category = category;
        user.active = true;
        return user;
    }
}
