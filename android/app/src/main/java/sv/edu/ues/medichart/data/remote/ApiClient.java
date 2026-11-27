package sv.edu.ues.medichart.data.remote;

import android.content.Context;

import com.google.gson.Gson;

import java.io.IOException;

import okhttp3.Authenticator;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import sv.edu.ues.medichart.BuildConfig;
import sv.edu.ues.medichart.data.remote.dto.AuthResponse;
import sv.edu.ues.medichart.util.SessionManager;

/** Cliente Retrofit único: Gson, JWT automático, refresh en 401 y registro de peticiones. */
public final class ApiClient {

    private static volatile ApiService instance;

    private ApiClient() {
    }

    public static synchronized ApiService getInstance(Context context) {
        if (instance == null) {
            SessionManager session = new SessionManager(context.getApplicationContext());
            String baseUrl = BuildConfig.API_BASE_URL;
            if (!baseUrl.endsWith("/")) {
                baseUrl = baseUrl + "/";
            }
            final String refreshUrl = baseUrl + "auth/refresh";

            Interceptor authInterceptor = chain -> {
                Request request = chain.request();
                String path = request.url().encodedPath();
                boolean publicEndpoint = path.contains("/auth/login")
                        || path.contains("/auth/refresh")
                        || path.contains("/users/register");
                String token = session.getToken();
                if (!publicEndpoint && token != null && !token.isEmpty()) {
                    request = request.newBuilder()
                            .header("Authorization", "Bearer " + token)
                            .build();
                }
                return chain.proceed(request);
            };

            Authenticator refreshAuthenticator = (route, response) -> {
                if (response.code() != 401 || response.priorResponse() != null) {
                    return null;
                }
                String path = response.request().url().encodedPath();
                if (path.contains("/auth/login") || path.contains("/auth/refresh")
                        || path.contains("/users/register") || path.contains("/auth/logout")) {
                    return null;
                }
                String refreshToken = session.getRefreshToken();
                if (refreshToken == null || refreshToken.trim().isEmpty()) {
                    return null;
                }
                synchronized (ApiClient.class) {
                    // Otro hilo pudo refrescar mientras esperábamos el candado.
                    String current = session.getRefreshToken();
                    if (current == null || !current.equals(refreshToken)) {
                        String newer = session.getToken();
                        return newer == null ? null : response.request().newBuilder()
                                .header("Authorization", "Bearer " + newer).build();
                    }
                    AuthResponse refreshed = requestRefresh(refreshUrl, refreshToken);
                    if (refreshed == null || refreshed.token == null) {
                        return null;
                    }
                    session.saveTokens(refreshed.token, refreshed.refreshToken == null
                            ? refreshToken : refreshed.refreshToken);
                    return response.request().newBuilder()
                            .header("Authorization", "Bearer " + refreshed.token)
                            .build();
                }
            };

            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BODY);

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(authInterceptor)
                    .authenticator(refreshAuthenticator)
                    .addInterceptor(logging)
                    .build();

            instance = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(ApiService.class);
        }
        return instance;
    }

    /** Llamada directa (sin authenticador) para evitar recursion al renovar el access token. */
    private static AuthResponse requestRefresh(String url, String refreshToken) {
        MediaType json = MediaType.get("application/json; charset=utf-8");
        String body = "{\"refreshToken\":\"" + refreshToken.replace("\\", "\\\\")
                .replace("\"", "\\\"") + "\"}";
        Request request = new Request.Builder()
                .url(url)
                .post(RequestBody.create(json, body))
                .build();
        OkHttpClient client = new OkHttpClient.Builder().build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return null;
            }
            ResponseBody responseBody = response.body();
            if (responseBody == null) {
                return null;
            }
            return new Gson().fromJson(responseBody.string(), AuthResponse.class);
        } catch (IOException e) {
            return null;
        }
    }
}
