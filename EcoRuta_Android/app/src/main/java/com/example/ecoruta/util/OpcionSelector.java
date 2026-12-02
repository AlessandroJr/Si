package com.example.ecoruta.util;

import java.text.Normalizer;

public class OpcionSelector {
    private final String id;
    private final String titulo;
    private final String subtitulo;
    private final String badge;
    private final String icono;
    private final Object payload;
    private Integer badgeTextColorRes;
    private Integer badgeBgColorRes;

    public OpcionSelector(String id, String titulo, String subtitulo, String badge, String icono, Object payload) {
        this.id = id != null ? id : "";
        this.titulo = titulo != null ? titulo : "";
        this.subtitulo = subtitulo != null ? subtitulo : "";
        this.badge = badge != null ? badge : "";
        this.icono = icono != null ? icono : "";
        this.payload = payload;
    }

    public OpcionSelector withBadgeColors(int textColorRes, int bgColorRes) {
        this.badgeTextColorRes = textColorRes;
        this.badgeBgColorRes = bgColorRes;
        return this;
    }

    public Integer getBadgeTextColorRes() {
        return badgeTextColorRes;
    }

    public Integer getBadgeBgColorRes() {
        return badgeBgColorRes;
    }

    public String getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getSubtitulo() {
        return subtitulo;
    }

    public String getBadge() {
        return badge;
    }

    public String getIcono() {
        return icono;
    }

    public Object getPayload() {
        return payload;
    }

    public boolean coincideCon(String query) {
        if (query == null || query.trim().isEmpty()) {
            return true;
        }
        String qNorm = normalizar(query);
        String titNorm = normalizar(titulo);
        String subNorm = normalizar(subtitulo);
        String idNorm = normalizar(id);
        String bgNorm = normalizar(badge);

        return titNorm.contains(qNorm)
                || subNorm.contains(qNorm)
                || idNorm.contains(qNorm)
                || bgNorm.contains(qNorm);
    }

    private static String normalizar(String texto) {
        if (texto == null) return "";
        String descompuesto = Normalizer.normalize(texto.toLowerCase().trim(), Normalizer.Form.NFD);
        return descompuesto.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    }
}
