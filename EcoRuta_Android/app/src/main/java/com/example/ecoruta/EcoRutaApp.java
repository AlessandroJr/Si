package com.example.ecoruta;

import android.app.Application;
import android.content.res.Configuration;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.ThemeHelper;

public class EcoRutaApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        RetrofitClient.init(this);

        ThemeHelper.aplicarTema(this);

        SessionManager sessionManager = new SessionManager(this);

        // Restaurar preferencia de idioma configurada por el usuario
        String idiomaGuardado = sessionManager.getIdiomaPreferido();
        if (idiomaGuardado != null && !idiomaGuardado.isEmpty()) {
            if ("native".equalsIgnoreCase(idiomaGuardado)) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList());
            } else {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(idiomaGuardado));
            }
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        ThemeHelper.aplicarTema(this);
    }
}
