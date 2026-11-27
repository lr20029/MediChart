package sv.edu.ues.medichart.util;

import android.content.Context;
import android.content.SharedPreferences;

/** Guarda el identificador del usuario y el JWT de la sesión activa. */
public class SessionManager {

    private static final String PREFS_NAME = "medichart_session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_TOKEN = "jwt_token";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public long getUserId() {
        return preferences.getLong(KEY_USER_ID, -1L);
    }

    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    public boolean isLoggedIn() {
        return getUserId() > 0L;
    }

    public void save(long userId) {
        preferences.edit().putLong(KEY_USER_ID, userId).apply();
    }

    public void saveToken(String token) {
        preferences.edit().putString(KEY_TOKEN, token).apply();
    }

    public void clear() {
        preferences.edit()
                .remove(KEY_USER_ID)
                .remove(KEY_TOKEN)
                .apply();
    }
}
