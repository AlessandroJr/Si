package com.example.ecoruta.data.repository;

import android.content.Context;

import com.example.ecoruta.data.local.dao.IncidenciaDao;
import com.example.ecoruta.data.local.dao.OperacionPendienteDao;
import com.example.ecoruta.data.local.dao.PuntoRutaDao;
import com.example.ecoruta.data.local.database.EcoRutaDatabase;
import com.example.ecoruta.data.local.entity.IncidenciaEntity;
import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.data.model.Incidencia;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.api.ApiService;
import com.example.ecoruta.data.remote.dto.request.EstadoIncidenciaRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.util.ImageUtils;
import com.example.ecoruta.worker.SyncScheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Callback;

public class IncidenciaRepository {

    private final Context appContext;
    private final ApiService apiService;
    private final IncidenciaDao incidenciaDao;
    private final OperacionPendienteDao opDao;
    private final PuntoRutaDao puntoDao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public IncidenciaRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = RetrofitClient.createService();
        EcoRutaDatabase db = EcoRutaDatabase.getInstance(appContext);
        this.incidenciaDao = db.incidenciaDao();
        this.opDao = db.operacionPendienteDao();
        this.puntoDao = db.puntoRutaDao();
    }

    public void obtenerIncidenciasRuta(int rutaId, Callback<ApiResponse<List<Incidencia>>> callback) {
        apiService.obtenerIncidenciasRuta(rutaId).enqueue(callback);
    }

    public void obtenerMisIncidencias(Callback<ApiResponse<List<Incidencia>>> callback) {
        apiService.obtenerMisIncidencias().enqueue(callback);
    }

    public void registrarIncidenciaOnline(
            int rutaPuntoId,
            String tipo,
            String descripcion,
            String operationId,
            String rutaFotoLocal,
            Callback<ApiResponse<Map<String, Object>>> callback) {

        MultipartBody.Part fotoPart = ImageUtils.crearMultipartFoto("foto", rutaFotoLocal);
        apiService.registrarIncidenciaMultipart(
                rutaPuntoId,
                ImageUtils.crearTextoRequestBody(tipo),
                ImageUtils.crearTextoRequestBody(descripcion),
                ImageUtils.crearTextoRequestBody(operationId),
                fotoPart
        ).enqueue(callback);
    }

    public void actualizarEstadoIncidencia(
            int incidenciaId,
            String nuevoEstado,
            String observacion,
            Callback<ApiResponse<Map<String, Object>>> callback) {
        apiService.actualizarEstadoIncidencia(
                incidenciaId,
                new EstadoIncidenciaRequest(nuevoEstado, observacion)
        ).enqueue(callback);
    }

    public void descargarEvidencia(String filename, Callback<ResponseBody> callback) {
        apiService.obtenerEvidencia(filename).enqueue(callback);
    }

    public void marcarPuntoConIncidenciaLocal(int rutaPuntoId, String descripcion) {
        executor.execute(() ->
                puntoDao.actualizarEstadoLocal(rutaPuntoId, "Con Incidencia", Helper.fechaHoraActual(), descripcion)
        );
    }

    public void guardarIncidenciaEnCache(int idRuta, List<Incidencia> incidencias) {
        if (incidencias == null) return;
        executor.execute(() -> {
            incidenciaDao.eliminarPorRuta(idRuta);
            List<IncidenciaEntity> entities = new ArrayList<>();
            for (Incidencia inc : incidencias) {
                entities.add(IncidenciaEntity.fromModel(inc));
            }
            incidenciaDao.insertarTodas(entities);
        });
    }

    public void guardarIncidenciaOffline(
            String operationId,
            int rutaPuntoId,
            int idRuta,
            String nombrePunto,
            String tipo,
            String descripcion,
            String rutaFotoLocal,
            Runnable onSaved) {

        executor.execute(() -> {
            OperacionPendienteEntity op = new OperacionPendienteEntity();
            op.setOperationId(operationId);
            op.setTipoOperacion(OperacionPendienteEntity.TIPO_INCIDENCIA);
            op.setRutaPuntoId(rutaPuntoId);
            op.setIdRuta(idRuta);
            op.setNombrePunto(nombrePunto);
            op.setTipoIncidencia(tipo);
            op.setDescripcion(descripcion);
            op.setRutaFotoLocal(rutaFotoLocal);
            op.setEstadoSync(OperacionPendienteEntity.SYNC_PENDIENTE);
            op.setIntentos(0);
            op.setFechaCreacion(Helper.fechaHoraActual());

            opDao.insertar(op);
            puntoDao.actualizarEstadoLocal(rutaPuntoId, "Con Incidencia", Helper.fechaHoraActual(), descripcion);
            SyncScheduler.programarSincronizacion(appContext);

            if (onSaved != null) {
                onSaved.run();
            }
        });
    }
}
