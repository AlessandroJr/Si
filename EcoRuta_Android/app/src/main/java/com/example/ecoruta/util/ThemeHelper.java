package com.example.ecoruta.util;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import androidx.appcompat.app.AppCompatDelegate;

import com.example.ecoruta.sharedpreferences.SessionManager;

/**
 * Centraliza la sincronización entre el modo oscuro del sistema operativo Android
 * y la preferencia manual elegida por el usuario dentro de EcoRuta.
 */
public final class ThemeHelper {

    private ThemeHelper() {}

    /**
     * Devuelve si el sistema operativo del teléfono tiene actualmente activo el modo oscuro,
     * sin verse afectado por el override local de AppCompatDelegate.
     */
    public static boolean esModoOscuroSistema(Context context) {
        int systemNight = Resources.getSystem().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (systemNight == Configuration.UI_MODE_NIGHT_YES) {
            return true;
        }
        if (systemNight == Configuration.UI_MODE_NIGHT_NO) {
            return false;
        }
        int appNight = context.getApplicationContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return appNight == Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * Devuelve si el contexto visual actual está renderizándose en modo oscuro.
     */
    public static boolean esModoOscuroActivo(Context context) {
        int nightMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightMode == Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * Aplica el tema correspondiente al iniciar la app, al volver de segundo plano
     * o cuando cambia la configuración del teléfono.
     * Si el usuario cambió el modo oscuro desde el sistema del teléfono, se limpia cualquier
     * override manual anterior para respetar inmediatamente la configuración del teléfono.
     */
    public static void aplicarTema(Context context) {
        SessionManager sessionManager = new SessionManager(context);
        boolean sistemaOscuro = esModoOscuroSistema(context);

        if (sessionManager.hasConfiguredDarkMode()) {
            if (!sessionManager.hasRecordedSystemDarkMode()
                    || sessionManager.getLastSystemDarkMode() != sistemaOscuro) {
                sessionManager.limpiarModoOscuroManual(sistemaOscuro);
            }
        } else {
            sessionManager.guardarUltimoModoOscuroSistema(sistemaOscuro);
        }

        int targetMode;
        if (sessionManager.hasConfiguredDarkMode()) {
            targetMode = sessionManager.isModoOscuro()
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO;
        } else {
            targetMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }

        if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
            AppCompatDelegate.setDefaultNightMode(targetMode);
        }
    }

    /**
     * Guarda y aplica el cambio manual hecho por el usuario desde el switch de Perfil.
     * Si coincide con el modo actual del teléfono, vuelve a seguir al sistema automáticamente.
     */
    public static void cambiarModoOscuroManual(Context context, boolean activarOscuro) {
        SessionManager sessionManager = new SessionManager(context);
        boolean sistemaOscuro = esModoOscuroSistema(context);

        int targetMode;
        if (activarOscuro == sistemaOscuro) {
            sessionManager.limpiarModoOscuroManual(sistemaOscuro);
            targetMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        } else {
            sessionManager.setModoOscuro(activarOscuro, sistemaOscuro);
            targetMode = activarOscuro
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO;
        }

        if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
            AppCompatDelegate.setDefaultNightMode(targetMode);
        }
    }
}
