package com.example.ecoruta.ui.rutas;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.ecoruta.data.model.PuntoRuta;
import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.RutaRepository;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.util.NetworkUtils;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DetalleRutaViewModel extends AndroidViewModel {

    private final RutaRepository rutaRepository;
    private final MutableLiveData<DetalleRutaUiState> uiState = new MutableLiveData<>();
    private final MutableLiveData<String> accionResultado = new MutableLiveData<>();
    private final MutableLiveData<String> errorIniciarRuta = new MutableLiveData<>();
    private final MutableLiveData<Boolean> accionEnProceso = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> eventoRutaIniciada = new MutableLiveData<>();

    public DetalleRutaViewModel(@NonNull Application application) {
        super(application);
        rutaRepository = new RutaRepository(application);
    }

    public LiveData<DetalleRutaUiState> getUiState() { return uiState; }
    public LiveData<String> getAccionResultado() { return accionResultado; }
    public LiveData<String> getErrorIniciarRuta() { return errorIniciarRuta; }
    public void limpiarErrorIniciarRuta() { errorIniciarRuta.setValue(null); }
    public LiveData<Boolean> getAccionEnProceso() { return accionEnProceso; }
    public LiveData<Boolean> getEventoRutaIniciada() { return eventoRutaIniciada; }
    public void limpiarEventoRutaIniciada() { eventoRutaIniciada.setValue(null); }

    public void cargarDetalle(int rutaId) {
        uiState.setValue(DetalleRutaUiState.loading());

        rutaRepository.obtenerRuta(rutaId, new Callback<ApiResponse<Ruta>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Ruta>> call,
                                   @NonNull Response<ApiResponse<Ruta>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    Ruta ruta = response.body().getData();
                    rutaRepository.guardarRutaEnCache(ruta);
                    cargarPuntosRemoto(ruta);
                } else {
                    if (response.code() == 401) {
                        return;
                    }
                    String err = Helper.extraerMensajeError(response, "No se pudo cargar la ruta");
                    cargarDetalleOffline(rutaId, err);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Ruta>> call, @NonNull Throwable t) {
                cargarDetalleOffline(rutaId, Helper.describirErrorRed(t));
            }
        });
    }

    private void cargarPuntosRemoto(Ruta ruta) {
        rutaRepository.obtenerPuntosRuta(ruta.getRutaId(), new Callback<ApiResponse<List<PuntoRuta>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<PuntoRuta>>> call,
                                   @NonNull Response<ApiResponse<List<PuntoRuta>>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<PuntoRuta> puntos = response.body().getData();
                    rutaRepository.guardarPuntosEnCache(ruta.getRutaId(), puntos);
                    uiState.setValue(DetalleRutaUiState.content(ruta, puntos, false));
                } else {
                    if (response.code() == 401) {
                        return;
                    }
                    rutaRepository.obtenerPuntosLocales(ruta.getRutaId(), puntosLocales ->
                            uiState.postValue(DetalleRutaUiState.content(ruta, puntosLocales, true))
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<PuntoRuta>>> call, @NonNull Throwable t) {
                rutaRepository.obtenerPuntosLocales(ruta.getRutaId(), puntosLocales ->
                        uiState.postValue(DetalleRutaUiState.content(ruta, puntosLocales, true))
                );
            }
        });
    }

    private void cargarDetalleOffline(int rutaId, String motivo) {
        rutaRepository.obtenerRutaLocal(rutaId, rutaLocal -> {
            if (rutaLocal == null) {
                uiState.postValue(DetalleRutaUiState.error(motivo));
                return;
            }
            rutaRepository.obtenerPuntosLocales(rutaId, puntosLocales ->
                    uiState.postValue(DetalleRutaUiState.content(rutaLocal, puntosLocales, true))
            );
        });
    }

    public void iniciarRuta(int rutaId) {
        accionEnProceso.setValue(true);

        if (!NetworkUtils.hayConexionInternet(getApplication())) {
            iniciarRutaModoOffline(rutaId);
            return;
        }

        // Validar primero que el operario no tenga otra ruta "En curso" pendiente por finalizar
        rutaRepository.obtenerRutas("En curso", null, null, null, new Callback<ApiResponse<List<Ruta>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<Ruta>>> call,
                                   @NonNull Response<ApiResponse<List<Ruta>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    for (Ruta r : response.body().getData()) {
                        if (r != null && r.getRutaId() != rutaId && "En curso".equalsIgnoreCase(r.getEstado())) {
                            accionEnProceso.setValue(false);
                            String codigo = (r.getCodigo() != null && !r.getCodigo().trim().isEmpty())
                                    ? r.getCodigo().trim()
                                    : ("#" + r.getRutaId());
                            errorIniciarRuta.setValue(getApplication().getString(
                                    com.example.ecoruta.R.string.error_active_route_pending, codigo));
                            return;
                        }
                    }
                }
                ejecutarIniciarRuta(rutaId);
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<Ruta>>> call, @NonNull Throwable t) {
                // Si falla el pre-chequeo por red, delegar a ejecución o fallback offline
                ejecutarIniciarRuta(rutaId);
            }
        });
    }

    private void ejecutarIniciarRuta(int rutaId) {
        rutaRepository.iniciarRuta(rutaId, new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                accionEnProceso.setValue(false);
                if ((response.isSuccessful() && response.body() != null && response.body().isStatus()) || response.code() == 409) {
                    String msg = (response.body() != null && response.body().getMessage() != null)
                            ? response.body().getMessage()
                            : "Recorrido iniciado";
                    accionResultado.setValue(msg);
                    eventoRutaIniciada.setValue(true);
                    cargarDetalle(rutaId);
                } else if (response.code() >= 500) {
                    iniciarRutaModoOffline(rutaId);
                } else {
                    errorIniciarRuta.setValue(Helper.extraerMensajeError(response, "No se pudo iniciar el recorrido"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                iniciarRutaModoOffline(rutaId);
            }
        });
    }

    private void iniciarRutaModoOffline(int rutaId) {
        rutaRepository.obtenerRutasLocales("En curso", null, null, rutasLocales -> {
            if (rutasLocales != null) {
                for (Ruta r : rutasLocales) {
                    if (r != null && r.getRutaId() != rutaId && "En curso".equalsIgnoreCase(r.getEstado())) {
                        accionEnProceso.postValue(false);
                        String codigo = (r.getCodigo() != null && !r.getCodigo().trim().isEmpty())
                                ? r.getCodigo().trim()
                                : ("#" + r.getRutaId());
                        errorIniciarRuta.postValue(getApplication().getString(
                                com.example.ecoruta.R.string.error_active_route_pending, codigo));
                        return;
                    }
                }
            }

            rutaRepository.iniciarRutaOffline(rutaId, () -> {
                accionEnProceso.postValue(false);
                accionResultado.postValue(getApplication().getString(com.example.ecoruta.R.string.msg_route_started_offline));
                eventoRutaIniciada.postValue(true);
                cargarDetalleOffline(rutaId, "Modo sin conexión");
            });
        });
    }

    public void finalizarRuta(int rutaId) {
        finalizarRuta(rutaId, null);
    }

    public void finalizarRuta(int rutaId, String motivo) {
        accionEnProceso.setValue(true);

        if (!NetworkUtils.hayConexionInternet(getApplication())) {
            finalizarRutaModoOffline(rutaId, motivo);
            return;
        }

        rutaRepository.finalizarRuta(rutaId, motivo, new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                accionEnProceso.setValue(false);
                if ((response.isSuccessful() && response.body() != null && response.body().isStatus()) || response.code() == 409) {
                    String msg = (response.body() != null && response.body().getMessage() != null)
                            ? response.body().getMessage() : "Ruta finalizada";
                    accionResultado.setValue(msg);
                    cargarDetalle(rutaId);
                } else if (response.code() >= 500) {
                    finalizarRutaModoOffline(rutaId, motivo);
                } else {
                    accionResultado.setValue(Helper.extraerMensajeError(response, "No se pudo finalizar la ruta"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                finalizarRutaModoOffline(rutaId, motivo);
            }
        });
    }

    private void finalizarRutaModoOffline(int rutaId, String motivo) {
        rutaRepository.contarPuntosPendientesLocales(rutaId, pendientes -> {
            if ((motivo == null || motivo.trim().isEmpty()) && pendientes != null && pendientes > 0) {
                accionEnProceso.postValue(false);
                accionResultado.postValue(getApplication().getString(
                        com.example.ecoruta.R.string.error_pending_stops_cannot_finish, pendientes));
                return;
            }

            rutaRepository.finalizarRutaOffline(rutaId, motivo, () -> {
                accionEnProceso.postValue(false);
                accionResultado.postValue(getApplication().getString(
                        com.example.ecoruta.R.string.msg_route_finished_offline));
                cargarDetalleOffline(rutaId, "Modo sin conexión");
            });
        });
    }

    public void asignarRuta(int rutaId, int idOperario, int idVehiculo) {
        accionEnProceso.setValue(true);
        rutaRepository.asignarRuta(rutaId, idOperario, idVehiculo,
                crearCallbackAccion(rutaId, "Asignación actualizada"));
    }

    public void cambiarEstadoRuta(int rutaId, String nuevoEstado, String comentario) {
        cambiarEstadoRuta(rutaId, nuevoEstado, comentario, null, null);
    }

    public void cambiarEstadoRuta(int rutaId, String nuevoEstado, String comentario, String fecha, String turno) {
        accionEnProceso.setValue(true);
        String msg = (fecha != null && turno != null)
                ? String.format("Ruta reabierta para %s (%s)", fecha, turno)
                : "Estado actualizado a " + nuevoEstado;
        rutaRepository.cambiarEstadoRuta(rutaId, nuevoEstado, comentario, fecha, turno,
                crearCallbackAccion(rutaId, msg));
    }

    private Callback<ApiResponse<Map<String, Object>>> crearCallbackAccion(int rutaId, String msgExito) {
        return new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                accionEnProceso.setValue(false);
                if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                    accionResultado.setValue(response.body().getMessage() != null
                            ? response.body().getMessage() : msgExito);
                    cargarDetalle(rutaId);
                } else {
                    accionResultado.setValue(Helper.extraerMensajeError(response, "No se pudo completar la acción"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                accionEnProceso.setValue(false);
                accionResultado.setValue(Helper.describirErrorRed(t));
            }
        };
    }

    public void limpiarResultadoAccion() {
        accionResultado.setValue(null);
    }
}
