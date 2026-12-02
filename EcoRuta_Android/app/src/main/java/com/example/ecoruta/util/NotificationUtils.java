package com.example.ecoruta.util;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;

import androidx.core.app.NotificationCompat;

import com.example.ecoruta.R;
import com.example.ecoruta.fcm.Config;

public class NotificationUtils {

    private final Context mContext;

    public NotificationUtils(Context context) {
        this.mContext = context.getApplicationContext();
    }

    public static void notificar(Context context, String title, String message) {
        if (context == null || TextUtils.isEmpty(message)) return;
        Intent intent = new Intent(context, com.example.ecoruta.MenuActivity.class);
        new NotificationUtils(context).showNotificationMessage(title, message, intent);
    }

    public static void notificarRuta(Context context, int rutaId, String tipo, String title, String message) {
        if (context == null || TextUtils.isEmpty(message)) return;
        Intent intent = new Intent(context, com.example.ecoruta.MenuActivity.class);
        if (rutaId > 0) {
            intent.putExtra(Config.EXTRA_ID_RUTA, rutaId);
        }
        if (!TextUtils.isEmpty(tipo)) {
            intent.putExtra(Config.EXTRA_DEEP_LINK_TIPO, tipo);
        }
        new NotificationUtils(context).showNotificationMessage(title, message, intent);
    }

    public void showNotificationMessage(String title, String message, Intent intent) {
        if (TextUtils.isEmpty(message)) return;

        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        int idRuta = intent.getIntExtra(Config.EXTRA_ID_RUTA, 0);
        String tipo = intent.getStringExtra(Config.EXTRA_DEEP_LINK_TIPO);
        int requestCode = (idRuta > 0 && !TextUtils.isEmpty(tipo))
                ? ((tipo + "_" + idRuta).hashCode() & 0x7FFFFFFF)
                : (int) (System.currentTimeMillis() & 0x7FFFFFFF);
        PendingIntent pendingIntent = PendingIntent.getActivity(mContext, requestCode, intent, flags);

        NotificationManager notificationManager =
                (NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE);

        if (notificationManager == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    Config.CHANNEL_ID,
                    Config.CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Notificaciones operativas de rutas e incidencias EcoRuta");
            channel.setShowBadge(true);
            notificationManager.createNotificationChannel(channel);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(mContext, Config.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_ecoruta_logo)
                .setContentTitle(title != null ? title : "EcoRuta")
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent);

        notificationManager.notify(requestCode, builder.build());
    }
}
