package com.example.ecoruta.worker;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.ecoruta.data.local.dao.OperacionPendienteDao;
import com.example.ecoruta.data.local.dao.PuntoRutaDao;
import com.example.ecoruta.data.local.dao.RutaDao;
import com.example.ecoruta.data.local.database.EcoRutaDatabase;
import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.api.ApiService;
import com.example.ecoruta.data.remote.dto.request.AtenderPuntoRequest;
import com.example.ecoruta.data.remote.dto.request.FinalizarRutaRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.util.ImageUtils;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import retrofit2.Response;

/**
 * Reto R1 & Módulo 6:
 * Sincroniza automáticamente las operaciones pendientes almacenadas en Room
 * cuando el dispositivo recupera conectividad. Utiliza client_operation_id
 * para garantizar idempotencia en reintentos.
 */
public class SyncPendientesWorker extends Worker {

    public SyncPendientesWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        SessionManager sessionManager = new SessionManager(context);
        if (!sessionManager.existeSesion()) {
            return Result.success();
        }

        RetrofitClient.init(context);
        ApiService apiService = RetrofitClient.createService();

        EcoRutaDatabase db = EcoRutaDatabase.getInstance(context);
        OperacionPendienteDao opDao = db.operacionPendienteDao();
        PuntoRutaDao puntoDao = db.puntoRutaDao();
        RutaDao rutaDao = db.rutaDao();

        List<OperacionPendienteEntity> pendientes = opDao.obtenerPendientesPorSincronizar();
        if (pendientes == null || pendientes.isEmpty()) {
            return Result.success();
        }

        boolean requiereReintento = false;

        for (OperacionPendienteEntity op : pendientes) {
            try {
                Response<ApiResponse<Map<String, Object>>> response;

                if (OperacionPendienteEntity.TIPO_INICIAR_RUTA.equals(op.getTipoOperacion())) {
                    Map<String, String> body = new HashMap<>();
                    if (op.getFechaCreacion() != null && !op.getFechaCreacion().isEmpty()) {
                        body.put("fecha_inicio", op.getFechaCreacion());
                    }
                    response = apiService.iniciarRutaOfflineSync(op.getIdRuta(), body).execute();
                    if ((response.isSuccessful() && response.body() != null && response.body().isStatus()) || response.code() == 409) {
                        opDao.actualizarEstado(op.getOperationId(), OperacionPendienteEntity.SYNC_SINCRONIZADO, null);
                        rutaDao.actualizarEstado(op.getIdRuta(), "En curso");
                    } else if (response.code() >= 500 || response.code() == 408 || response.code() == 429) {
                        opDao.actualizarEstado(
                                op.getOperationId(),
                                OperacionPendienteEntity.SYNC_ERROR,
                                Helper.extraerMensajeError(response, "Error temporal del servidor")
                        );
                        requiereReintento = true;
                    } else {
                        opDao.actualizarEstado(
                                op.getOperationId(),
                                OperacionPendienteEntity.SYNC_ERROR,
                                Helper.extraerMensajeError(response, "Error al iniciar ruta")
                        );
                    }
                    continue;
                }

                if (OperacionPendienteEntity.TIPO_FINALIZAR_RUTA.equals(op.getTipoOperacion())) {
                    FinalizarRutaRequest req = new FinalizarRutaRequest(op.getObservacion());
                    response = apiService.finalizarRuta(op.getIdRuta(), req).execute();
                    if ((response.isSuccessful() && response.body() != null && response.body().isStatus()) || response.code() == 409) {
                        opDao.actualizarEstado(op.getOperationId(), OperacionPendienteEntity.SYNC_SINCRONIZADO, null);
                        rutaDao.actualizarEstado(op.getIdRuta(), "Finalizada");
                    } else if (response.code() >= 500 || response.code() == 408 || response.code() == 429) {
                        opDao.actualizarEstado(
                                op.getOperationId(),
                                OperacionPendienteEntity.SYNC_ERROR,
                                Helper.extraerMensajeError(response, "Error temporal del servidor")
                        );
                        requiereReintento = true;
                    } else {
                        opDao.actualizarEstado(
                                op.getOperationId(),
                                OperacionPendienteEntity.SYNC_ERROR,
                                Helper.extraerMensajeError(response, "Error al finalizar ruta")
                        );
                    }
                    continue;
                }

                if (OperacionPendienteEntity.TIPO_ATENDER_PUNTO.equals(op.getTipoOperacion())) {
                    MultipartBody.Part fotoPart = ImageUtils.crearMultipartFoto("foto", op.getRutaFotoLocal());
                    if (fotoPart != null) {
                        response = apiService.atenderPuntoMultipart(
                                op.getRutaPuntoId(),
                                ImageUtils.crearTextoRequestBody(op.getCodigoQr()),
                                ImageUtils.crearTextoRequestBody(String.valueOf(op.getLatitud())),
                                ImageUtils.crearTextoRequestBody(String.valueOf(op.getLongitud())),
                                ImageUtils.crearTextoRequestBody(op.getObservacion()),
                                ImageUtils.crearTextoRequestBody(op.getOperationId()),
                                fotoPart
                        ).execute();
                    } else {
                        AtenderPuntoRequest req = new AtenderPuntoRequest(
                                op.getCodigoQr(),
                                op.getLatitud(),
                                op.getLongitud(),
                                op.getObservacion(),
                                op.getOperationId()
                        );
                        response = apiService.atenderPuntoJson(op.getRutaPuntoId(), req).execute();
                    }
                } else {
                    MultipartBody.Part fotoPart = ImageUtils.crearMultipartFoto("foto", op.getRutaFotoLocal());
                    response = apiService.registrarIncidenciaMultipart(
                            op.getRutaPuntoId(),
                            ImageUtils.crearTextoRequestBody(op.getTipoIncidencia()),
                            ImageUtils.crearTextoRequestBody(op.getDescripcion()),
                            ImageUtils.crearTextoRequestBody(op.getOperationId()),
                            fotoPart
                    ).execute();
                }

                if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                    opDao.actualizarEstado(op.getOperationId(), OperacionPendienteEntity.SYNC_SINCRONIZADO, null);
                    String nuevoEstadoPunto = OperacionPendienteEntity.TIPO_ATENDER_PUNTO.equals(op.getTipoOperacion())
                            ? "Atendido"
                            : "Con Incidencia";
                    puntoDao.actualizarEstadoLocal(
                            op.getRutaPuntoId(),
                            nuevoEstadoPunto,
                            op.getFechaCreacion(),
                            op.getObservacion()
                    );
                } else if (response.code() >= 500 || response.code() == 408 || response.code() == 429) {
                    // Error temporal del servidor -> reintentar con WorkManager
                    opDao.actualizarEstado(
                            op.getOperationId(),
                            OperacionPendienteEntity.SYNC_ERROR,
                            Helper.extraerMensajeError(response, "Error temporal del servidor")
                    );
                    requiereReintento = true;
                } else if (response.code() == 409) {
                    // El punto ya fue atendido en servidor -> marcar sincronizado para evitar bloqueo infinito
                    opDao.actualizarEstado(
                            op.getOperationId(),
                            OperacionPendienteEntity.SYNC_SINCRONIZADO,
                            "Ya procesado previamente en servidor"
                    );
                } else {
                    // Error definitivo de validación (400/403/404)
                    opDao.actualizarEstado(
                            op.getOperationId(),
                            OperacionPendienteEntity.SYNC_ERROR,
                            Helper.extraerMensajeError(response, "Error de validación")
                    );
                }
            } catch (IOException ex) {
                opDao.actualizarEstado(
                        op.getOperationId(),
                        OperacionPendienteEntity.SYNC_ERROR,
                        Helper.describirErrorRed(ex)
                );
                requiereReintento = true;
            } catch (Exception ex) {
                opDao.actualizarEstado(
                        op.getOperationId(),
                        OperacionPendienteEntity.SYNC_ERROR,
                        "Error inesperado: " + ex.getMessage()
                );
            }
        }

        if (!requiereReintento) {
            sessionManager.guardarUltimaSincronizacion(Helper.fechaHoraActual());
            return Result.success();
        }
        return Result.retry();
    }
}
