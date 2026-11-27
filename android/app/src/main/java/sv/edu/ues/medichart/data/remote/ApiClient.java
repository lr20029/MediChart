package sv.edu.ues.medichart.data.remote;

import android.content.Context;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import sv.edu.ues.medichart.BuildConfig;
import sv.edu.ues.medichart.util.SessionManager;

/** Cliente Retrofit único: Gson, JWT automático y registro de peticiones. */
public final class ApiClient {

    private static volatile ApiService instance;

    private ApiClient() {
    }

    public static synchronized ApiService getInstance(Context context) {
        if (instance == null) {
            SessionManager session = new SessionManager(context.getApplicationContext());

            Interceptor authInterceptor = chain -> {
                Request request = chain.request();
                String path = request.url().encodedPath();
                boolean publicEndpoint = path.contains("/auth/login")
                        || path.contains("/users/register");
                String token = session.getToken();
                if (!publicEndpoint && token != null && !token.isEmpty()) {
                    request = request.newBuilder()
                            .header("Authorization", "Bearer " + token)
                            .build();
                }
                return chain.proceed(request);
            };

            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BODY);

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(authInterceptor)
                    .addInterceptor(logging)
                    .build();

            String baseUrl = BuildConfig.API_BASE_URL;
            if (!baseUrl.endsWith("/")) {
                baseUrl = baseUrl + "/";
            }

            instance = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(ApiService.class);
        }
        return instance;
    }
}
