package com.example.ecoruta.data.remote;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.example.ecoruta.BuildConfig;
import com.example.ecoruta.LoginActivity;
import com.example.ecoruta.R;
import com.example.ecoruta.data.remote.api.ApiService;
import com.example.ecoruta.sharedpreferences.SessionManager;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {

    public static String URL_API_SERVICE = SessionManager.DEFAULT_API_URL;
    public static volatile String API_TOKEN;

    private static Retrofit retrofitInstance;
    private static String activeBaseUrl = URL_API_SERVICE;
    private static Context appContext;
    private static final AtomicBoolean sesionExpiradaNotificada = new AtomicBoolean(false);

    public static void init(Context context) {
        if (context != null) {
            appContext = context.getApplicationContext();
        }
        SessionManager sessionManager = new SessionManager(context);
        String savedUrl = sessionManager.getServerUrl();
        if (savedUrl != null && !savedUrl.isEmpty()) {
            setBaseUrl(savedUrl);
        }
        String savedToken = sessionManager.getToken();
        if (savedToken != null && !savedToken.isEmpty()) {
            API_TOKEN = savedToken;
        }
    }

    public static void resetearEstadoSesionExpirada() {
        sesionExpiradaNotificada.set(false);
    }

    public static synchronized void setBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) return;
        String normalizada = baseUrl.trim();
        if (!normalizada.endsWith("/")) {
            normalizada += "/";
        }
        if (!normalizada.equals(activeBaseUrl)) {
            activeBaseUrl = normalizada;
            URL_API_SERVICE = normalizada;
            retrofitInstance = null;
        }
    }

    private static class AuthInterceptor implements Interceptor {
        @Override
        public Response intercept(Chain chain) throws IOException {
            Request original = chain.request();
            Request.Builder requestBuilder = original.newBuilder();

            // Solo asignar Accept JSON; no forzar Content-Type para no corromper MultipartBody
            if (original.header("Accept") == null) {
                requestBuilder.header("Accept", "application/json");
            }

            String token = API_TOKEN;
            if (token != null && !token.isEmpty()) {
                requestBuilder.header("Authorization", "Bearer " + token);
            }

            Response response = chain.proceed(requestBuilder.build());

            // Detección centralizada de HTTP 401 (Sesión Expirada o Token Inválido)
            if (response.code() == 401) {
                String path = original.url().encodedPath();
                if (!path.contains("/auth/login")) {
                    manejarSesionExpirada();
                }
            } else if (response.code() == 403) {
                String path = original.url().encodedPath();
                if (path.contains("/perfil")) {
                    manejarCuentaDesactivada();
                }
            }

            return response;
        }
    }

    private static void manejarCuentaDesactivada() {
        if (sesionExpiradaNotificada.compareAndSet(false, true)) {
            API_TOKEN = null;
            if (appContext != null) {
                SessionManager sm = new SessionManager(appContext);
                sm.cerrarSesion();

                new Handler(Looper.getMainLooper()).post(() -> {
                    Toast.makeText(appContext, appContext.getString(R.string.msg_access_denied_deactivated), Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(appContext, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    intent.putExtra("cuenta_inactiva", true);
                    appContext.startActivity(intent);
                });
            }
        }
    }

    private static void manejarSesionExpirada() {
        if (sesionExpiradaNotificada.compareAndSet(false, true)) {
            API_TOKEN = null;
            if (appContext != null) {
                SessionManager sm = new SessionManager(appContext);
                sm.cerrarSesion();

                new Handler(Looper.getMainLooper()).post(() -> {
                    Toast.makeText(appContext, appContext.getString(R.string.msg_session_expired), Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(appContext, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    intent.putExtra("sesion_expirada", true);
                    appContext.startActivity(intent);
                });
            }
        }
    }

    private static OkHttpClient buildHttpClient() {
        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(new AuthInterceptor());

        // Solo registrar metadatos básicos en depuración; nunca BODY completo para no exponer claves/JWT
        if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
            builder.addInterceptor(logging);
        }

        return builder.build();
    }

    public static synchronized Retrofit getRetrofit() {
        if (retrofitInstance == null) {
            retrofitInstance = new Retrofit.Builder()
                    .baseUrl(activeBaseUrl)
                    .client(buildHttpClient())
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofitInstance;
    }

    public static ApiService createService() {
        return getRetrofit().create(ApiService.class);
    }
}
