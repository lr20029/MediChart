package sv.edu.ues.medichart.util;

import android.content.Context;
import android.content.SharedPreferences;

/** Guarda la sesión activa, el refresh token y la última sincronización. */
public class SessionManager {

    private static final String PREFS_NAME = "medichart_session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USER_ROLE = "user_role";
    private static final String KEY_TOKEN = "jwt_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_LAST_SYNC_AT = "last_sync_at";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public long getUserId() {
        return preferences.getLong(KEY_USER_ID, -1L);
    }

    public String getUserRole() {
        return preferences.getString(KEY_USER_ROLE, null);
    }

    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    public String getRefreshToken() {
        return preferences.getString(KEY_REFRESH_TOKEN, null);
    }

    public boolean hasToken() {
        return getToken() != null && !getToken().trim().isEmpty();
    }

    public long getLastSyncAt() {
        return preferences.getLong(KEY_LAST_SYNC_AT, 0L);
    }

    public boolean isLoggedIn() {
        return getUserId() > 0L;
    }

    public void save(long userId) {
        preferences.edit().putLong(KEY_USER_ID, userId).apply();
    }

    public void saveUserRole(String role) {
        preferences.edit().putString(KEY_USER_ROLE, role).apply();
    }

    public void saveToken(String token) {
        preferences.edit().putString(KEY_TOKEN, token).apply();
    }

    public void saveRefreshToken(String refreshToken) {
        preferences.edit().putString(KEY_REFRESH_TOKEN, refreshToken).apply();
    }

    public void saveTokens(String token, String refreshToken) {
        preferences.edit()
                .putString(KEY_TOKEN, token)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .apply();
    }

    public void saveLastSyncAt(long timestamp) {
        preferences.edit().putLong(KEY_LAST_SYNC_AT, timestamp).apply();
    }

    /** Mantiene la identidad local pero fuerza un nuevo inicio de sesión en línea. */
    public void clearTokens() {
        preferences.edit()
                .remove(KEY_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .apply();
    }

    public void clear() {
        preferences.edit()
                .remove(KEY_USER_ID)
                .remove(KEY_USER_ROLE)
                .remove(KEY_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_LAST_SYNC_AT)
                .apply();
    }
}
