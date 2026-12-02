package com.example.ecoruta.data.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class ResumenSupervision {
    private String fecha;
    private KpiRutas rutas;
    private KpiPuntos puntos;
    private KpiIncidencias incidencias;

    @SerializedName("incidencias_recientes")
    private List<IncidenciaReciente> incidenciasRecientes;

    public String getFecha() { return fecha; }
    public KpiRutas getRutas() { return rutas; }
    public KpiPuntos getPuntos() { return puntos; }
    public KpiIncidencias getIncidencias() { return incidencias; }
    public List<IncidenciaReciente> getIncidenciasRecientes() { return incidenciasRecientes; }

    public static class KpiRutas {
        @SerializedName("total_rutas") public int totalRutas;
        @SerializedName("rutas_programadas") public int rutasProgramadas;
        @SerializedName("rutas_en_curso") public int rutasEnCurso;
        @SerializedName("rutas_finalizadas") public int rutasFinalizadas;
        @SerializedName("rutas_observadas") public int rutasObservadas;
    }

    public static class KpiPuntos {
        @SerializedName("total_puntos") public int totalPuntos;
        @SerializedName("puntos_atendidos") public int puntosAtendidos;
        @SerializedName("puntos_pendientes") public int puntosPendientes;
        @SerializedName("puntos_con_incidencia") public int puntosConIncidencia;
        @SerializedName("porcentaje_avance_global") public double porcentajeAvanceGlobal;
    }

    public static class KpiIncidencias {
        @SerializedName("total_incidencias") public int totalIncidencias;
        @SerializedName("incidencias_registradas") public int incidenciasRegistradas;
        @SerializedName("incidencias_revisadas") public int incidenciasRevisadas;
        @SerializedName("incidencias_resueltas") public int incidenciasResueltas;
    }

    public static class IncidenciaReciente {
        @SerializedName("incidencia_id") public int incidenciaId;
        public String tipo;
        public String descripcion;
        public String estado;
        @SerializedName("fecha_registro") public String fechaRegistro;
        @SerializedName("id_ruta") public int idRuta;
        @SerializedName("codigo_ruta") public String codigoRuta;
        @SerializedName("nombre_punto") public String nombrePunto;
        @SerializedName("nombre_operario") public String nombreOperario;
    }
}
