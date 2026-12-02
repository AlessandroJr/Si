package com.example.ecoruta.fcm;

import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;

import com.example.ecoruta.MenuActivity;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.dto.request.FcmTokenRequest;
import com.example.ecoruta.sharedpreferences.FirebaseTokenManager;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.NotificationUtils;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

public class FCMService extends FirebaseMessagingService {

    private static final String TAG = "EcoRutaFCM";

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        String deviceName = Settings.Global.getString(getContentResolver(), "device_name");
        if (deviceName == null || deviceName.isEmpty()) {
            deviceName = Build.MODEL;
        }
        FirebaseTokenManager.setFirebaseToken(getApplicationContext(), token, deviceName);

        // Si ya hay sesión iniciada, actualizar token automáticamente en la API
        SessionManager sessionManager = new SessionManager(getApplicationContext());
        if (sessionManager.existeSesion()) {
            RetrofitClient.init(getApplicationContext());
            try {
                RetrofitClient.createService().registrarFcmToken(new FcmTokenRequest(token)).execute();
            } catch (Exception e) {
                Log.w(TAG, "No se pudo sincronizar nuevo token FCM de inmediato");
            }
        }
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        super.onMessageReceived(message);

        Map<String, String> data = message.getData();
        String title = message.getNotification() != null ? message.getNotification().getTitle() : data.get("title");
        String body = message.getNotification() != null ? message.getNotification().getBody() : data.get("body");

        if (title == null) title = "EcoRuta";
        if (body == null) body = "Tienes una actualización operativa.";

        // Construir Intent con extras para Deep Link directo al abrir notificación (Reto R4)
        Intent intent = new Intent(getApplicationContext(), MenuActivity.class);
        if (data.containsKey("tipo")) {
            intent.putExtra(Config.EXTRA_DEEP_LINK_TIPO, data.get("tipo"));
        }
        if (data.containsKey("id_ruta")) {
            try {
                intent.putExtra(Config.EXTRA_ID_RUTA, Integer.parseInt(data.get("id_ruta")));
            } catch (NumberFormatException ignored) {}
        }
        if (data.containsKey("id_incidencia")) {
            try {
                intent.putExtra(Config.EXTRA_ID_INCIDENCIA, Integer.parseInt(data.get("id_incidencia")));
            } catch (NumberFormatException ignored) {}
        }

        new NotificationUtils(getApplicationContext()).showNotificationMessage(title, body, intent);
    }
}
