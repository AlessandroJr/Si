package com.example.ecoruta.data.repository;

import android.content.Context;

import com.example.ecoruta.data.local.dao.OperacionPendienteDao;
import com.example.ecoruta.data.local.dao.PuntoRutaDao;
import com.example.ecoruta.data.local.dao.RutaDao;
import com.example.ecoruta.data.local.database.EcoRutaDatabase;
import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.data.local.entity.PuntoRutaEntity;
import com.example.ecoruta.data.local.entity.RutaEntity;
import com.example.ecoruta.data.model.HistorialRuta;
import com.example.ecoruta.data.model.PuntoRuta;
import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.model.Vehiculo;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.api.ApiService;
import com.example.ecoruta.data.remote.dto.request.AsignarRutaRequest;
import com.example.ecoruta.data.remote.dto.request.CrearRutaRequest;
import com.example.ecoruta.data.remote.dto.request.CrearVehiculoRequest;
import com.example.ecoruta.data.remote.dto.request.EstadoRutaRequest;
import com.example.ecoruta.data.remote.dto.request.FinalizarRutaRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.worker.SyncScheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Callback;

public class RutaRepository {

    private final Context appContext;
    private final ApiService apiService;
    private final RutaDao rutaDao;
    private final PuntoRutaDao puntoRutaDao;
    private final OperacionPendienteDao opDao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public interface LocalCallback<T> {
        void onResultado(T resultado);
    }

    public RutaRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = RetrofitClient.createService();
        EcoRutaDatabase db = EcoRutaDatabase.getInstance(context);
        this.rutaDao = db.rutaDao();
        this.puntoRutaDao = db.puntoRutaDao();
        this.opDao = db.operacionPendienteDao();
    }

    // ── Remoto ───────────────────────────────────────────────────────────────
    public void obtenerRutas(String estado, String fecha, String turno, Integer idOperario,
                             Callback<ApiResponse<List<Ruta>>> callback) {
        obtenerRutas(estado, fecha, turno, idOperario, null, callback);
    }

    public void obtenerRutas(String estado, String fecha, String turno, Integer idOperario, String vigencia,
                             Callback<ApiResponse<List<Ruta>>> callback) {
        apiService.listarRutas(fecha, estado, turno, idOperario, vigencia).enqueue(callback);
    }

    public void obtenerRuta(int rutaId, Callback<ApiResponse<Ruta>> callback) {
        apiService.obtenerRuta(rutaId).enqueue(callback);
    }

    public void obtenerPuntosRuta(int rutaId, Callback<ApiResponse<List<PuntoRuta>>> callback) {
        apiService.obtenerPuntosRuta(rutaId).enqueue(callback);
    }

    public void iniciarRuta(int rutaId, Callback<ApiResponse<Map<String, Object>>> callback) {
        apiService.iniciarRuta(rutaId).enqueue(callback);
    }

    public void finalizarRuta(int rutaId, Callback<ApiResponse<Map<String, Object>>> callback) {
        finalizarRuta(rutaId, null, callback);
    }

    public void finalizarRuta(int rutaId, String motivo, Callback<ApiResponse<Map<String, Object>>> callback) {
        apiService.finalizarRuta(rutaId, new FinalizarRutaRequest(motivo)).enqueue(callback);
    }

    public void crearRuta(CrearRutaRequest request, Callback<ApiResponse<Ruta>> callback) {
        apiService.crearRuta(request).enqueue(callback);
    }

    public void asignarRuta(int rutaId, int idOperario, int idVehiculo,
                            Callback<ApiResponse<Map<String, Object>>> callback) {
        apiService.asignarRuta(rutaId, new AsignarRutaRequest(idOperario, idVehiculo)).enqueue(callback);
    }

    public void cambiarEstadoRuta(int rutaId, String estado, String comentario,
                                  Callback<ApiResponse<Map<String, Object>>> callback) {
        cambiarEstadoRuta(rutaId, estado, comentario, null, null, callback);
    }

    public void cambiarEstadoRuta(int rutaId, String estado, String comentario, String fecha, String turno,
                                  Callback<ApiResponse<Map<String, Object>>> callback) {
        apiService.cambiarEstadoRuta(rutaId, new EstadoRutaRequest(estado, comentario, fecha, turno)).enqueue(callback);
    }

    public void obtenerHistorialRuta(int rutaId, Callback<ApiResponse<List<HistorialRuta>>> callback) {
        apiService.obtenerHistorialRuta(rutaId).enqueue(callback);
    }

    public void listarOperarios(Callback<ApiResponse<List<Usuario>>> callback) {
        apiService.listarOperarios().enqueue(callback);
    }

    public void listarVehiculos(Callback<ApiResponse<List<Vehiculo>>> callback) {
        apiService.listarVehiculos().enqueue(callback);
    }

    public void crearVehiculo(CrearVehiculoRequest request, Callback<ApiResponse<Vehiculo>> callback) {
        apiService.crearVehiculo(request).enqueue(callback);
    }

    // ── Local (Room Caché - Sesión 22) ───────────────────────────────────────
    public void guardarRutasEnCache(List<Ruta> rutas) {
        if (rutas == null) return;
        executor.execute(() -> {
            List<RutaEntity> entities = new ArrayList<>();
            for (Ruta r : rutas) {
                entities.add(RutaEntity.fromModel(r));
            }
            rutaDao.insertarTodas(entities);
        });
    }

    public void guardarRutaEnCache(Ruta ruta) {
        if (ruta == null) return;
        executor.execute(() -> rutaDao.insertar(RutaEntity.fromModel(ruta)));
    }

    public void obtenerRutasLocales(String estado, String fecha, String busqueda,
                                    LocalCallback<List<Ruta>> callback) {
        executor.execute(() -> {
            List<RutaEntity> entities = rutaDao.buscar(estado, fecha, busqueda);
            List<Ruta> lista = new ArrayList<>();
            for (RutaEntity e : entities) {
                lista.add(e.toModel());
            }
            callback.onResultado(lista);
        });
    }

    public void obtenerRutaLocal(int rutaId, LocalCallback<Ruta> callback) {
        executor.execute(() -> {
            RutaEntity e = rutaDao.obtenerPorId(rutaId);
            callback.onResultado(e != null ? e.toModel() : null);
        });
    }

    public void guardarPuntosEnCache(int idRuta, List<PuntoRuta> puntos) {
        if (puntos == null) return;
        executor.execute(() -> {
            puntoRutaDao.eliminarPorRuta(idRuta);
            List<PuntoRutaEntity> entities = new ArrayList<>();
            for (PuntoRuta p : puntos) {
                entities.add(PuntoRutaEntity.fromModel(p));
            }
            puntoRutaDao.insertarTodos(entities);
        });
    }

    public void obtenerPuntosLocales(int idRuta, LocalCallback<List<PuntoRuta>> callback) {
        executor.execute(() -> {
            List<PuntoRutaEntity> entities = puntoRutaDao.obtenerPorRuta(idRuta);
            List<PuntoRuta> lista = new ArrayList<>();
            for (PuntoRutaEntity e : entities) {
                lista.add(e.toModel());
            }
            callback.onResultado(lista);
        });
    }

    public void limpiarCacheTotal() {
        executor.execute(() -> {
            puntoRutaDao.eliminarTodos();
            rutaDao.eliminarTodas();
        });
    }

    public void iniciarRutaOffline(int rutaId, Runnable onComplete) {
        executor.execute(() -> {
            RutaEntity entity = rutaDao.obtenerPorId(rutaId);
            String codigo = (entity != null && entity.getCodigo() != null && !entity.getCodigo().isEmpty())
                    ? entity.getCodigo()
                    : ("Ruta #" + rutaId);

            int yaEncolado = opDao.contarInicioRutaPendiente(rutaId);
            if (yaEncolado == 0) {
                OperacionPendienteEntity op = new OperacionPendienteEntity();
                op.setOperationId(UUID.randomUUID().toString());
                op.setTipoOperacion(OperacionPendienteEntity.TIPO_INICIAR_RUTA);
                op.setIdRuta(rutaId);
                op.setNombrePunto(codigo);
                op.setEstadoSync(OperacionPendienteEntity.SYNC_PENDIENTE);
                op.setIntentos(0);
                op.setFechaCreacion(Helper.fechaHoraActual());
                opDao.insertar(op);
            }

            rutaDao.actualizarEstado(rutaId, "En curso");
            SyncScheduler.programarSincronizacion(appContext);

            if (onComplete != null) {
                onComplete.run();
            }
        });
    }

    public void contarPuntosPendientesLocales(int idRuta, LocalCallback<Integer> callback) {
        executor.execute(() -> {
            int pendientes = puntoRutaDao.contarPuntosPendientes(idRuta);
            callback.onResultado(pendientes);
        });
    }

    public void finalizarRutaOffline(int rutaId, String motivo, Runnable onComplete) {
        executor.execute(() -> {
            RutaEntity entity = rutaDao.obtenerPorId(rutaId);
            String codigo = (entity != null && entity.getCodigo() != null && !entity.getCodigo().isEmpty())
                    ? entity.getCodigo()
                    : ("Ruta #" + rutaId);

            int yaEncolado = opDao.contarFinalizarRutaPendiente(rutaId);
            if (yaEncolado == 0) {
                OperacionPendienteEntity op = new OperacionPendienteEntity();
                op.setOperationId(UUID.randomUUID().toString());
                op.setTipoOperacion(OperacionPendienteEntity.TIPO_FINALIZAR_RUTA);
                op.setIdRuta(rutaId);
                op.setNombrePunto(codigo);
                op.setObservacion(motivo);
                op.setEstadoSync(OperacionPendienteEntity.SYNC_PENDIENTE);
                op.setIntentos(0);
                op.setFechaCreacion(Helper.fechaHoraActual());
                opDao.insertar(op);
            }

            rutaDao.actualizarEstado(rutaId, "Finalizada");
            SyncScheduler.programarSincronizacion(appContext);

            if (onComplete != null) {
                onComplete.run();
            }
        });
    }
}
