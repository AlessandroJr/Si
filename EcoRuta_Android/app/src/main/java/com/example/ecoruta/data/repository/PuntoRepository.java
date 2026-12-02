package com.example.ecoruta.data.repository;

import android.content.Context;

import com.example.ecoruta.data.local.dao.OperacionPendienteDao;
import com.example.ecoruta.data.local.dao.PuntoRutaDao;
import com.example.ecoruta.data.local.database.EcoRutaDatabase;
import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.api.ApiService;
import com.example.ecoruta.data.remote.dto.request.AtenderPuntoRequest;
import com.example.ecoruta.data.remote.dto.request.CrearPuntoRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.util.ImageUtils;
import com.example.ecoruta.worker.SyncScheduler;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MultipartBody;
import retrofit2.Callback;

public class PuntoRepository {

    private final Context appContext;
    private final ApiService apiService;
    private final OperacionPendienteDao opDao;
    private final PuntoRutaDao puntoDao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public PuntoRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = RetrofitClient.createService();
        EcoRutaDatabase db = EcoRutaDatabase.getInstance(appContext);
        this.opDao = db.operacionPendienteDao();
        this.puntoDao = db.puntoRutaDao();
    }

    public void crearPunto(CrearPuntoRequest request, Callback<ApiResponse<Map<String, Object>>> callback) {
        apiService.crearPunto(request).enqueue(callback);
    }

    public void atenderOnline(
            int rutaPuntoId,
            String codigoQr,
            double lat,
            double lon,
            String observacion,
            String operationId,
            String rutaFotoLocal,
            Callback<ApiResponse<Map<String, Object>>> callback) {

        MultipartBody.Part fotoPart = ImageUtils.crearMultipartFoto("foto", rutaFotoLocal);
        if (fotoPart != null) {
            apiService.atenderPuntoMultipart(
                    rutaPuntoId,
                    ImageUtils.crearTextoRequestBody(codigoQr),
                    ImageUtils.crearTextoRequestBody(String.valueOf(lat)),
                    ImageUtils.crearTextoRequestBody(String.valueOf(lon)),
                    ImageUtils.crearTextoRequestBody(observacion),
                    ImageUtils.crearTextoRequestBody(operationId),
                    fotoPart
            ).enqueue(callback);
        } else {
            AtenderPuntoRequest req = new AtenderPuntoRequest(codigoQr, lat, lon, observacion, operationId);
            apiService.atenderPuntoJson(rutaPuntoId, req).enqueue(callback);
        }
    }

    public void marcarAtendidoLocal(int rutaPuntoId, String observacion) {
        executor.execute(() ->
                puntoDao.actualizarEstadoLocal(rutaPuntoId, "Atendido", Helper.fechaHoraActual(), observacion)
        );
    }

    public void guardarAtencionOffline(
            String operationId,
            int rutaPuntoId,
            int idRuta,
            String nombrePunto,
            String codigoQr,
            double lat,
            double lon,
            String observacion,
            String rutaFotoLocal,
            Runnable onSaved) {

        executor.execute(() -> {
            OperacionPendienteEntity op = new OperacionPendienteEntity();
            op.setOperationId(operationId);
            op.setTipoOperacion(OperacionPendienteEntity.TIPO_ATENDER_PUNTO);
            op.setRutaPuntoId(rutaPuntoId);
            op.setIdRuta(idRuta);
            op.setNombrePunto(nombrePunto);
            op.setCodigoQr(codigoQr);
            op.setLatitud(lat);
            op.setLongitud(lon);
            op.setObservacion(observacion);
            op.setRutaFotoLocal(rutaFotoLocal);
            op.setEstadoSync(OperacionPendienteEntity.SYNC_PENDIENTE);
            op.setIntentos(0);
            op.setFechaCreacion(Helper.fechaHoraActual());

            opDao.insertar(op);
            puntoDao.actualizarEstadoLocal(rutaPuntoId, "Atendido", Helper.fechaHoraActual(), observacion);
            SyncScheduler.programarSincronizacion(appContext);

            if (onSaved != null) {
                onSaved.run();
            }
        });
    }
}
