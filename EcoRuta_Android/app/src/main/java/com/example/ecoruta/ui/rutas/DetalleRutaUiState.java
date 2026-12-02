package com.example.ecoruta.ui.rutas;

import com.example.ecoruta.data.model.PuntoRuta;
import com.example.ecoruta.data.model.Ruta;

import java.util.List;

public class DetalleRutaUiState {

    public enum Estado {
        LOADING,
        CONTENT,
        ERROR
    }

    private final Estado estado;
    private final Ruta ruta;
    private final List<PuntoRuta> puntos;
    private final String mensaje;
    private final boolean desdeCache;

    private DetalleRutaUiState(Estado estado, Ruta ruta, List<PuntoRuta> puntos, String mensaje, boolean desdeCache) {
        this.estado = estado;
        this.ruta = ruta;
        this.puntos = puntos;
        this.mensaje = mensaje;
        this.desdeCache = desdeCache;
    }

    public static DetalleRutaUiState loading() {
        return new DetalleRutaUiState(Estado.LOADING, null, null, null, false);
    }

    public static DetalleRutaUiState content(Ruta ruta, List<PuntoRuta> puntos, boolean desdeCache) {
        return new DetalleRutaUiState(Estado.CONTENT, ruta, puntos, null, desdeCache);
    }

    public static DetalleRutaUiState error(String mensaje) {
        return new DetalleRutaUiState(Estado.ERROR, null, null, mensaje, false);
    }

    public Estado getEstado() { return estado; }
    public Ruta getRuta() { return ruta; }
    public List<PuntoRuta> getPuntos() { return puntos; }
    public String getMensaje() { return mensaje; }
    public boolean isDesdeCache() { return desdeCache; }
}
