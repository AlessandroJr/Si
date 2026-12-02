package com.example.ecoruta.ui.rutas;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.data.remote.dto.request.CrearRutaRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.RutaRepository;
import com.example.ecoruta.util.Helper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RutasViewModel extends AndroidViewModel {

    private final RutaRepository rutaRepository;
    private final MutableLiveData<RutasUiState> uiState = new MutableLiveData<>();

    public RutasViewModel(@NonNull Application application) {
        super(application);
        rutaRepository = new RutaRepository(application);
    }

    public interface OnRutaCreadaListener {
        void onSuccess(Ruta ruta);
        void onError(String mensaje);
    }

    public void crearRuta(CrearRutaRequest request, OnRutaCreadaListener listener) {
        rutaRepository.crearRuta(request, new Callback<ApiResponse<Ruta>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Ruta>> call,
                                   @NonNull Response<ApiResponse<Ruta>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                    if (listener != null) listener.onSuccess(response.body().getData());
                } else {
                    String msg = Helper.extraerMensajeError(response, "Error al crear la ruta");
                    if (listener != null) listener.onError(msg);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Ruta>> call, @NonNull Throwable t) {
                if (listener != null) listener.onError(Helper.describirErrorRed(t));
            }
        });
    }

    public LiveData<RutasUiState> getUiState() {
        return uiState;
    }

    public void cargarRutas(String estado, String fecha, String busquedaCodigo) {
        cargarRutas(estado, fecha, busquedaCodigo, null);
    }

    public void cargarRutas(String estado, String fecha, String busquedaCodigo, String vigencia) {
        uiState.setValue(RutasUiState.loading());

        rutaRepository.obtenerRutas(estado, fecha, null, null, vigencia, new Callback<ApiResponse<List<Ruta>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<Ruta>>> call,
                                   @NonNull Response<ApiResponse<List<Ruta>>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                    List<Ruta> rawLista = response.body().getData();
                    if (rawLista != null && !rawLista.isEmpty()) {
                        rutaRepository.guardarRutasEnCache(rawLista);
                    }

                    // 1. Filtrar por búsqueda de texto
                    List<Ruta> filtradas = filtrarPorTexto(rawLista, busquedaCodigo);

                    // 2. Filtrar por vigencia de forma segura y defensiva
                    List<Ruta> listaFinal = new ArrayList<>();
                    if (filtradas != null) {
                        for (Ruta r : filtradas) {
                            if (r == null) continue;
                            if ("hoy".equalsIgnoreCase(vigencia)) {
                                if (!Helper.esFechaHoy(r.getFecha())) {
                                    continue;
                                }
                            } else if ("vigentes".equalsIgnoreCase(vigencia) || "vigente".equalsIgnoreCase(vigencia)) {
                                if (!Helper.esRutaVigentePorRealizar(r)) {
                                    continue;
                                }
                            } else if ("pasadas".equalsIgnoreCase(vigencia) || "pasada".equalsIgnoreCase(vigencia)) {
                                if (!Helper.esFechaPasada(r.getFecha())) {
                                    continue;
                                }
                            }
                            listaFinal.add(r);
                        }
                    }

                    // 3. Orden descendente seguro: fecha futura a fecha pasada, luego id desc
                    if (!listaFinal.isEmpty()) {
                        listaFinal.sort((r1, r2) -> {
                            if (r1 == null && r2 == null) return 0;
                            if (r1 == null) return 1;
                            if (r2 == null) return -1;

                            Date d1 = Helper.parsearFecha(r1.getFecha());
                            Date d2 = Helper.parsearFecha(r2.getFecha());
                            if (d1 != null && d2 != null) {
                                int comp = d2.compareTo(d1);
                                if (comp != 0) return comp;
                            } else if (d1 != null) {
                                return -1;
                            } else if (d2 != null) {
                                return 1;
                            }
                            return Integer.compare(r2.getRutaId(), r1.getRutaId());
                        });
                    }

                    if (listaFinal.isEmpty()) {
                        uiState.setValue(RutasUiState.empty());
                    } else {
                        uiState.setValue(RutasUiState.content(listaFinal, false));
                    }
                } else {
                    if (response.code() == 401) {
                        return;
                    }
                    String msg = Helper.extraerMensajeError(response, "No se pudieron obtener las rutas");
                    cargarDesdeCacheOFallar(estado, fecha, busquedaCodigo, vigencia, msg);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<Ruta>>> call, @NonNull Throwable t) {
                cargarDesdeCacheOFallar(estado, fecha, busquedaCodigo, vigencia, Helper.describirErrorRed(t));
            }
        });
    }

    private void cargarDesdeCacheOFallar(String estado, String fecha, String busqueda, String vigencia, String motivoRed) {
        rutaRepository.obtenerRutasLocales(estado, fecha, busqueda, rutasLocales -> {
            List<Ruta> listaFinal = new ArrayList<>();
            if (rutasLocales != null) {
                for (Ruta r : rutasLocales) {
                    if (r == null) continue;
                    if ("hoy".equalsIgnoreCase(vigencia)) {
                        if (!Helper.esFechaHoy(r.getFecha())) {
                            continue;
                        }
                    } else if ("vigentes".equalsIgnoreCase(vigencia) || "vigente".equalsIgnoreCase(vigencia)) {
                        if (!Helper.esRutaVigentePorRealizar(r)) {
                            continue;
                        }
                    } else if ("pasadas".equalsIgnoreCase(vigencia) || "pasada".equalsIgnoreCase(vigencia)) {
                        if (!Helper.esFechaPasada(r.getFecha())) {
                            continue;
                        }
                    }
                    listaFinal.add(r);
                }
                if (!listaFinal.isEmpty()) {
                    listaFinal.sort((r1, r2) -> {
                        if (r1 == null && r2 == null) return 0;
                        if (r1 == null) return 1;
                        if (r2 == null) return -1;

                        Date d1 = Helper.parsearFecha(r1.getFecha());
                        Date d2 = Helper.parsearFecha(r2.getFecha());
                        if (d1 != null && d2 != null) {
                            int comp = d2.compareTo(d1);
                            if (comp != 0) return comp;
                        } else if (d1 != null) {
                            return -1;
                        } else if (d2 != null) {
                            return 1;
                        }
                        return Integer.compare(r2.getRutaId(), r1.getRutaId());
                    });
                }
            }

            if (listaFinal.isEmpty()) {
                uiState.postValue(RutasUiState.empty());
            } else {
                uiState.postValue(RutasUiState.content(listaFinal, true));
            }
        });
    }

    private List<Ruta> filtrarPorTexto(List<Ruta> lista, String busqueda) {
        List<Ruta> out = new ArrayList<>();
        if (lista == null) return out;
        if (busqueda == null || busqueda.trim().isEmpty()) {
            return lista;
        }
        String query = busqueda.trim().toLowerCase();
        for (Ruta r : lista) {
            boolean matchCodigo = r.getCodigo() != null && r.getCodigo().toLowerCase().contains(query);
            boolean matchOperario = r.getNombreOperario() != null && r.getNombreOperario().toLowerCase().contains(query);
            boolean matchPlaca = r.getPlacaVehiculo() != null && r.getPlacaVehiculo().toLowerCase().contains(query);
            if (matchCodigo || matchOperario || matchPlaca) {
                out.add(r);
            }
        }
        return out;
    }
}
