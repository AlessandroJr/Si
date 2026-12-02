package com.example.ecoruta.sharedpreferences;

import android.content.Context;
import android.content.SharedPreferences;

public class SplashStorage {

    private static final String PREFS_NAME = "ecoruta_ingreso_app";

    public static void registrarIngreso(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean("ingreso", true).apply();
    }

    public static void limpiarIngreso(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().clear().apply();
    }

    public static boolean consultarIngreso(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean("ingreso", false);
    }
}
