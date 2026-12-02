package com.example.ecoruta.sharedpreferences;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.ecoruta.data.model.Usuario;

public class SessionManager {

    private static final String PREF_NAME = "ecoruta_session";

    private static final String KEY_TOKEN = "token";
    private static final String KEY_USUARIO_ID = "usuario_id";
    private static final String KEY_NOMBRE = "nombre";
    private static final String KEY_CORREO = "correo";
    private static final String KEY_ROL = "rol";
    private static final String KEY_LAST_SYNC = "last_sync";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_LAST_SYSTEM_DARK_MODE = "last_system_dark_mode";

    public static final String DEFAULT_API_URL = "http://10.10.44.215:5000/api/";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void guardarSesion(Usuario usuario) {
        preferences.edit()
                .putString(KEY_TOKEN, usuario.getToken())
                .putInt(KEY_USUARIO_ID, usuario.getUsuarioId())
                .putString(KEY_NOMBRE, usuario.getNombre())
                .putString(KEY_CORREO, usuario.getCorreo())
                .putString(KEY_ROL, usuario.getRol())
                .apply();
    }

    public String getServerUrl() {
        return DEFAULT_API_URL;
    }

    public void guardarUltimaSincronizacion(String fechaHora) {
        preferences.edit().putString(KEY_LAST_SYNC, fechaHora).apply();
    }

    public String getUltimaSincronizacion() {
        return preferences.getString(KEY_LAST_SYNC, "Sin sincronizaciones recientes");
    }

    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    public int getUsuarioId() {
        return preferences.getInt(KEY_USUARIO_ID, 0);
    }

    public String getNombre() {
        return preferences.getString(KEY_NOMBRE, "");
    }

    public String getCorreo() {
        return preferences.getString(KEY_CORREO, "");
    }

    public String getRol() {
        return preferences.getString(KEY_ROL, "");
    }

    public boolean existeSesion() {
        String token = getToken();
        return token != null && !token.isEmpty();
    }

    public void setModoOscuro(boolean activado) {
        preferences.edit().putBoolean(KEY_DARK_MODE, activado).commit();
    }

    public void setModoOscuro(boolean activado, boolean sistemaOscuroActual) {
        preferences.edit()
                .putBoolean(KEY_DARK_MODE, activado)
                .putBoolean(KEY_LAST_SYSTEM_DARK_MODE, sistemaOscuroActual)
                .commit();
    }

    public void limpiarModoOscuroManual(boolean sistemaOscuroActual) {
        preferences.edit()
                .remove(KEY_DARK_MODE)
                .putBoolean(KEY_LAST_SYSTEM_DARK_MODE, sistemaOscuroActual)
                .commit();
    }

    public void guardarUltimoModoOscuroSistema(boolean sistemaOscuroActual) {
        if (!preferences.contains(KEY_LAST_SYSTEM_DARK_MODE)
                || preferences.getBoolean(KEY_LAST_SYSTEM_DARK_MODE, false) != sistemaOscuroActual) {
            preferences.edit()
                    .putBoolean(KEY_LAST_SYSTEM_DARK_MODE, sistemaOscuroActual)
                    .apply();
        }
    }

    public boolean hasRecordedSystemDarkMode() {
        return preferences.contains(KEY_LAST_SYSTEM_DARK_MODE);
    }

    public boolean getLastSystemDarkMode() {
        return preferences.getBoolean(KEY_LAST_SYSTEM_DARK_MODE, false);
    }

    public boolean isModoOscuro() {
        return preferences.getBoolean(KEY_DARK_MODE, false);
    }

    public boolean hasConfiguredDarkMode() {
        return preferences.contains(KEY_DARK_MODE);
    }

    public void setIdiomaPreferido(String idioma) {
        preferences.edit().putString("key_idioma_preferido", idioma).apply();
    }

    public String getIdiomaPreferido() {
        return preferences.getString("key_idioma_preferido", "");
    }

    public void cerrarSesion() {
        preferences.edit()
                .remove(KEY_TOKEN)
                .remove(KEY_USUARIO_ID)
                .remove(KEY_NOMBRE)
                .remove(KEY_CORREO)
                .remove(KEY_ROL)
                .remove(KEY_LAST_SYNC)
                .apply();
    }
}
