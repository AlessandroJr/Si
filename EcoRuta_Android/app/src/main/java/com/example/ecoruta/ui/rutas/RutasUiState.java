package com.example.ecoruta.ui.rutas;

import com.example.ecoruta.data.model.Ruta;
import java.util.List;

public class RutasUiState {

    public enum Estado {
        LOADING,
        CONTENT,
        EMPTY,
        ERROR
    }

    private final Estado estado;
    private final List<Ruta> rutas;
    private final String mensaje;
    private final boolean desdeCache;

    private RutasUiState(Estado estado, List<Ruta> rutas, String mensaje, boolean desdeCache) {
        this.estado = estado;
        this.rutas = rutas;
        this.mensaje = mensaje;
        this.desdeCache = desdeCache;
    }

    public static RutasUiState loading() {
        return new RutasUiState(Estado.LOADING, null, null, false);
    }

    public static RutasUiState content(List<Ruta> rutas, boolean desdeCache) {
        return new RutasUiState(Estado.CONTENT, rutas, null, desdeCache);
    }

    public static RutasUiState empty() {
        return new RutasUiState(Estado.EMPTY, null, null, false);
    }

    public static RutasUiState error(String mensaje) {
        return new RutasUiState(Estado.ERROR, null, mensaje, false);
    }

    public Estado getEstado() { return estado; }
    public List<Ruta> getRutas() { return rutas; }
    public String getMensaje() { return mensaje; }
    public boolean isDesdeCache() { return desdeCache; }
}
