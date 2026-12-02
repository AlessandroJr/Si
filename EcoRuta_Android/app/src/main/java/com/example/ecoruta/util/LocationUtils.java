package com.example.ecoruta.util;

import android.location.Location;
import java.util.Locale;

public class LocationUtils {

    /**
     * Calcula la distancia en metros entre dos coordenadas geográficas
     * usando el algoritmo geodésico integrado de Android (WGS84).
     */
    public static double calcularDistanciaMetros(double lat1, double lon1, double lat2, double lon2) {
        float[] resultados = new float[1];
        Location.distanceBetween(lat1, lon1, lat2, lon2, resultados);
        return resultados[0];
    }

    public static String formatearDistancia(double metros) {
        if (metros < 1000) {
            return String.format(Locale.getDefault(), "%.0f m", metros);
        }
        return String.format(Locale.getDefault(), "%.2f km", metros / 1000.0);
    }
}
