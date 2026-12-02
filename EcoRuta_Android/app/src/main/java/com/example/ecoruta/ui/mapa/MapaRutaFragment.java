package com.example.ecoruta.ui.mapa;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.ecoruta.R;
import com.example.ecoruta.data.model.Incidencia;
import com.example.ecoruta.data.model.PuntoRuta;
import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.RutaRepository;
import com.example.ecoruta.databinding.FragmentMapaRutaBinding;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.example.ecoruta.util.OpcionSelector;
import com.example.ecoruta.util.SelectorBuscadorDialog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MapaRutaFragment extends Fragment implements OnMapReadyCallback {

    private FragmentMapaRutaBinding binding;
    private GoogleMap googleMap;
    private RutaRepository rutaRepository;
    private int rutaId = 0;
    private Ruta rutaActual = null;
    private final List<Ruta> listaRutasDisponibles = new ArrayList<>();
    private LatLng destinoSeleccionado = null;
    private Map<Integer, String> ultimasIncidencias = new HashMap<>();
    private LatLngBounds ultimoBounds = null;
    private List<PuntoRuta> ultimosPuntos = null;

    private final ActivityResultLauncher<String> locationPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) activarMiUbicacion();
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentMapaRutaBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        rutaRepository = new RutaRepository(requireContext());
        Bundle args = getArguments();
        if (args != null) {
            rutaId = args.getInt("ruta_id", 0);
        }

        // Validar disponibilidad de Google Play Services
        com.google.android.gms.common.GoogleApiAvailability apiAvailability =
                com.google.android.gms.common.GoogleApiAvailability.getInstance();
        int resultCode = apiAvailability.isGooglePlayServicesAvailable(requireContext());
        if (resultCode != com.google.android.gms.common.ConnectionResult.SUCCESS) {
            if (apiAvailability.isUserResolvableError(resultCode)) {
                apiAvailability.getErrorDialog(requireActivity(), resultCode, 9000).show();
            }
        }

        SupportMapFragment mapFrag = (SupportMapFragment)
                getChildFragmentManager().findFragmentById(R.id.mapFragment);
        if (mapFrag == null) {
            mapFrag = SupportMapFragment.newInstance();
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.mapFragment, mapFrag)
                    .commit();
        }
        mapFrag.getMapAsync(this);

        binding.btnVolverMapa.setOnClickListener(v -> {
            if (!androidx.navigation.Navigation.findNavController(v).navigateUp()) {
                if (getActivity() instanceof com.example.ecoruta.MenuActivity) {
                    ((com.example.ecoruta.MenuActivity) getActivity()).navegarARutas();
                }
            }
        });

        // Botón principal para escoger la ruta a visualizar (ubicado a la izquierda para no tapar mapas)
        binding.btnSeleccionarRuta.setOnClickListener(v -> mostrarDialogoSeleccionarRuta());

        // Botón para recentrar la cámara en los puntos de la ruta actual
        binding.btnRecentrarRuta.setOnClickListener(v -> recentrarEnRuta());

        binding.btnMapaComoLlegar.setOnClickListener(v -> {
            if (destinoSeleccionado == null) return;
            Uri uri = Uri.parse(String.format(Locale.US, "google.navigation:q=%f,%f",
                    destinoSeleccionado.latitude, destinoSeleccionado.longitude));
            Intent i = new Intent(Intent.ACTION_VIEW, uri);
            i.setPackage("com.google.android.apps.maps");
            if (i.resolveActivity(requireContext().getPackageManager()) != null) {
                startActivity(i);
            } else {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(String.format(Locale.US,
                        "https://www.google.com/maps/dir/?api=1&destination=%f,%f",
                        destinoSeleccionado.latitude, destinoSeleccionado.longitude))));
            }
        });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        googleMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setCompassEnabled(true);
        googleMap.getUiSettings().setMapToolbarEnabled(true);
        googleMap.getUiSettings().setMyLocationButtonEnabled(true);

        // Centrar por defecto en Chiclayo/USAT
        LatLng chiclayo = new LatLng(-6.763, -79.862);
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(chiclayo, 14f));

        googleMap.setOnMarkerClickListener(marker -> {
            seleccionarPuntoEnMapa(marker, false);
            return false;
        });

        verificarPermisoUbicacion();
        cargarRutasDisponibles(true);
    }

    private void verificarPermisoUbicacion() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            activarMiUbicacion();
        } else {
            locationPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    @SuppressLint("MissingPermission")
    private void activarMiUbicacion() {
        if (googleMap != null && ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            googleMap.setMyLocationEnabled(true);
        }
    }

    /**
     * Carga todas las rutas disponibles para permitir seleccionarlas dinámicamente.
     * @param autoSeleccionarPrimerRuta si es true, carga automáticamente los puntos de la ruta inicial
     */
    private void cargarRutasDisponibles(boolean autoSeleccionarPrimerRuta) {
        rutaRepository.obtenerRutas(null, null, null, null, new Callback<ApiResponse<List<Ruta>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<Ruta>>> call,
                                   @NonNull Response<ApiResponse<List<Ruta>>> response) {
                if (!isAdded() || binding == null) return;
                listaRutasDisponibles.clear();
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    listaRutasDisponibles.addAll(response.body().getData());
                }
                if (listaRutasDisponibles.isEmpty()) {
                    cargarRutasLocalesFallback(autoSeleccionarPrimerRuta);
                } else if (autoSeleccionarPrimerRuta) {
                    procesarRutaInicial();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<Ruta>>> call, @NonNull Throwable t) {
                cargarRutasLocalesFallback(autoSeleccionarPrimerRuta);
            }
        });
    }

    private void cargarRutasLocalesFallback(boolean autoSeleccionarPrimerRuta) {
        rutaRepository.obtenerRutasLocales(null, null, null, rutas -> {
            if (!isAdded() || getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                listaRutasDisponibles.clear();
                if (rutas != null && !rutas.isEmpty()) {
                    listaRutasDisponibles.addAll(rutas);
                }
                if (autoSeleccionarPrimerRuta) {
                    procesarRutaInicial();
                }
            });
        });
    }

    private void procesarRutaInicial() {
        if (listaRutasDisponibles.isEmpty()) {
            if (binding != null) {
                binding.btnSeleccionarRuta.setText(getString(R.string.map_no_routes_title));
                binding.txtInfoMapa.setText(getString(R.string.map_no_routes_msg));
            }
            return;
        }

        Ruta seleccionada = null;
        if (rutaId > 0) {
            for (Ruta r : listaRutasDisponibles) {
                if (r.getRutaId() == rutaId) {
                    seleccionada = r;
                    break;
                }
            }
        }

        // Si no se encontró por ID o no venía ID por argumento, tomar la primera
        if (seleccionada == null) {
            seleccionada = listaRutasDisponibles.get(0);
        }

        seleccionarRuta(seleccionada);
    }

    /**
     * Abre un diálogo con la lista de todas las rutas para que el usuario elija cuál ver en el mapa.
     */
    private void mostrarDialogoSeleccionarRuta() {
        if (!isAdded()) return;

        if (listaRutasDisponibles.isEmpty()) {
            Toast.makeText(requireContext(), getString(R.string.msg_loading_available_routes), Toast.LENGTH_SHORT).show();
            cargarRutasDisponibles(true);
            return;
        }

        List<OpcionSelector> opciones = new ArrayList<>();
        for (Ruta r : listaRutasDisponibles) {
            String codigo = r.getCodigo() != null && !r.getCodigo().isEmpty() ? r.getCodigo() : ("#" + r.getRutaId());
            String operario = r.getNombreOperario() != null && !r.getNombreOperario().isEmpty()
                    ? r.getNombreOperario() : "—";
            String estadoRaw = r.getEstado() != null ? r.getEstado() : "Programada";
            String estado = com.example.ecoruta.util.Helper.traducirEstadoRuta(requireContext(), estadoRaw);
            int total = r.getTotalPuntos();
            String fechaTurno = (r.getFecha() != null ? r.getFecha() : "") + (r.getTurno() != null ? " · " + com.example.ecoruta.util.Helper.traducirTurno(requireContext(), r.getTurno()) : "");
            String sub = operario + " · " + fechaTurno + (total > 0 ? " · " + total + " pts" : "");

            int badgeTextColorRes;
            int badgeBgColorRes;
            switch (estadoRaw) {
                case "En curso":
                    badgeTextColorRes = R.color.ecoruta_progress;
                    badgeBgColorRes = R.color.ecoruta_progress_bg;
                    break;
                case "Finalizada":
                    badgeTextColorRes = R.color.ecoruta_available;
                    badgeBgColorRes = R.color.ecoruta_available_bg;
                    break;
                case "Observada":
                    badgeTextColorRes = R.color.ecoruta_danger;
                    badgeBgColorRes = R.color.ecoruta_danger_bg;
                    break;
                default:
                    badgeTextColorRes = R.color.ecoruta_pending;
                    badgeBgColorRes = R.color.ecoruta_pending_bg;
                    break;
            }

            opciones.add(new OpcionSelector(
                    String.valueOf(r.getRutaId()),
                    codigo,
                    sub,
                    estado,
                    "",
                    r
            ).withBadgeColors(badgeTextColorRes, badgeBgColorRes));
        }

        SelectorBuscadorDialog.mostrar(
                requireContext(),
                getString(R.string.btn_choose_route),
                getString(R.string.selector_subtitle_default),
                getString(R.string.search_routes_hint),
                opciones,
                opcion -> {
                    Ruta elegida = (Ruta) opcion.getPayload();
                    if (elegida != null) {
                        seleccionarRuta(elegida);
                    }
                }
        );
    }

    /**
     * Aplica la ruta elegida al mapa, actualizando el encabezado y recargando sus puntos y polilínea.
     */
    private void seleccionarRuta(Ruta elegida) {
        if (elegida == null || binding == null) return;

        this.rutaActual = elegida;
        this.rutaId = elegida.getRutaId();

        actualizarHeaderRuta(elegida);

        binding.txtInfoMapa.setText(getString(R.string.map_loading_stops, elegida.getCodigo()));
        binding.txtPuntoSeleccionadoMapa.setText(getString(R.string.map_marker_hint));
        binding.btnMapaComoLlegar.setVisibility(View.GONE);
        this.destinoSeleccionado = null;

        cargarPuntosDeRuta(elegida.getRutaId());
    }

    private void actualizarHeaderRuta(Ruta ruta) {
        if (ruta == null || binding == null) return;

        String codigo = ruta.getCodigo() != null && !ruta.getCodigo().isEmpty()
                ? ruta.getCodigo() : ("#" + ruta.getRutaId());
        binding.btnSeleccionarRuta.setText(getString(R.string.prefix_route, codigo));
    }

    private void cargarPuntosDeRuta(int idRuta) {
        rutaRepository.obtenerPuntosRuta(idRuta, new Callback<ApiResponse<List<PuntoRuta>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<PuntoRuta>>> call,
                                   @NonNull Response<ApiResponse<List<PuntoRuta>>> response) {
                if (!isAdded() || binding == null) return;
                if (response.isSuccessful() && response.body() != null
                        && response.body().getData() != null && !response.body().getData().isEmpty()) {
                    List<PuntoRuta> puntos = response.body().getData();
                    cargarIncidenciasYPintar(idRuta, puntos);
                } else {
                    cargarPuntosLocalesFallback(idRuta);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<PuntoRuta>>> call, @NonNull Throwable t) {
                cargarPuntosLocalesFallback(idRuta);
            }
        });
    }

    private void cargarIncidenciasYPintar(int idRuta, List<PuntoRuta> puntos) {
        com.example.ecoruta.data.remote.RetrofitClient.createService()
                .obtenerIncidenciasRuta(idRuta)
                .enqueue(new Callback<ApiResponse<List<Incidencia>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<Incidencia>>> call,
                                           @NonNull Response<ApiResponse<List<Incidencia>>> response) {
                        Map<Integer, String> mapaIncidencias = new HashMap<>();
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            for (Incidencia inc : response.body().getData()) {
                                if (!mapaIncidencias.containsKey(inc.getIdRutaPunto())) {
                                    mapaIncidencias.put(inc.getIdRutaPunto(), inc.getEstado());
                                }
                            }
                        }
                        ultimasIncidencias = mapaIncidencias;
                        pintarMarcadores(puntos, mapaIncidencias);
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<Incidencia>>> call, @NonNull Throwable t) {
                        ultimasIncidencias = new HashMap<>();
                        pintarMarcadores(puntos, ultimasIncidencias);
                    }
                });
    }

    private void cargarPuntosLocalesFallback(int idRuta) {
        rutaRepository.obtenerPuntosLocales(idRuta, puntos -> {
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    ultimasIncidencias = new HashMap<>();
                    pintarMarcadores(puntos, ultimasIncidencias);
                });
            }
        });
    }

    private void pintarMarcadores(List<PuntoRuta> puntos, Map<Integer, String> mapaIncidencias) {
        if (googleMap == null || binding == null) return;

        if (puntos == null || puntos.isEmpty()) {
            this.ultimosPuntos = null;
            this.ultimoBounds = null;
            googleMap.clear();
            String cod = rutaActual != null && rutaActual.getCodigo() != null ? rutaActual.getCodigo() : ("#" + rutaId);
            binding.txtInfoMapa.setText(getString(R.string.map_no_stops_msg, cod));
            binding.txtPuntoSeleccionadoMapa.setText(getString(R.string.map_marker_hint));
            binding.btnMapaComoLlegar.setVisibility(View.GONE);
            return;
        }

        this.ultimosPuntos = puntos;
        googleMap.clear();

        List<LatLng> rutaPoints = new ArrayList<>();
        LatLngBounds.Builder boundsBuilder = new LatLngBounds.Builder();
        Map<Integer, Marker> markersMap = new HashMap<>();

        for (PuntoRuta p : puntos) {
            LatLng pos = new LatLng(p.getLatitud(), p.getLongitud());
            rutaPoints.add(pos);
            boundsBuilder.include(pos);

            String estadoPunto = p.getEstado() != null ? p.getEstado() : "Pendiente";
            String estadoInc = mapaIncidencias != null ? mapaIncidencias.get(p.getId()) : null;
            if (estadoInc == null && p.getEstadoIncidencia() != null) {
                estadoInc = p.getEstadoIncidencia();
            }

            float colorHue;
            String estadoVisual;

            if ("Resuelta".equalsIgnoreCase(estadoInc)) {
                // Si la incidencia ya se resuelve pasa a verde
                colorHue = BitmapDescriptorFactory.HUE_GREEN;
                estadoVisual = "Incidencia Resuelta";
            } else if ("Revisada".equalsIgnoreCase(estadoInc)) {
                // Cuando esté con incidencia revisada pasa a amarillo
                colorHue = BitmapDescriptorFactory.HUE_YELLOW;
                estadoVisual = "Incidencia Revisada";
            } else if ("Registrada".equalsIgnoreCase(estadoInc) || "Con Incidencia".equalsIgnoreCase(estadoPunto)) {
                // Pasa a rojo cuando hay incidencia (pendiente / registrada)
                colorHue = BitmapDescriptorFactory.HUE_RED;
                estadoVisual = "Con Incidencia";
            } else if ("Atendido".equalsIgnoreCase(estadoPunto)) {
                // Verde cuando ya se cumplió el punto
                colorHue = BitmapDescriptorFactory.HUE_GREEN;
                estadoVisual = "Atendido";
            } else {
                // Punto pendiente sin incidencia
                colorHue = BitmapDescriptorFactory.HUE_AZURE;
                estadoVisual = "Pendiente";
            }

            String etiquetaSecuencia = com.example.ecoruta.adapter.PuntoRutaAdapter.obtenerEtiquetaSecuencia(p.getOrden(), puntos.size());
            Marker marker = googleMap.addMarker(new MarkerOptions()
                    .position(pos)
                    .title("[" + etiquetaSecuencia + "] " + p.getNombrePunto())
                    .snippet(estadoVisual + " · " + (p.getDireccion() != null ? p.getDireccion() : p.getCodigoQr()))
                    .icon(BitmapDescriptorFactory.defaultMarker(colorHue)));
            if (marker != null) {
                marker.setTag(p);
                markersMap.put(p.getId(), marker);
            }
        }

        // Trazar el recorrido conectando los puntos secuencialmente
        if (rutaPoints.size() > 1) {
            googleMap.addPolyline(new PolylineOptions()
                    .addAll(rutaPoints)
                    .width(10f)
                    .color(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary))
                    .geodesic(true));
        }

        try {
            this.ultimoBounds = boundsBuilder.build();
        } catch (Exception e) {
            this.ultimoBounds = null;
        }

        String nomRuta = rutaActual != null && rutaActual.getCodigo() != null ? rutaActual.getCodigo() : ("#" + rutaId);
        binding.txtInfoMapa.setText(getString(R.string.map_route_legend_full, nomRuta, puntos.size()));

        // Determinar automáticamente la siguiente parada pendiente a realizar
        PuntoRuta puntoSiguiente = null;
        for (PuntoRuta p : puntos) {
            String estInc = mapaIncidencias != null ? mapaIncidencias.get(p.getId()) : p.getEstadoIncidencia();
            boolean completado = "Atendido".equalsIgnoreCase(p.getEstado())
                    || "Resuelta".equalsIgnoreCase(estInc)
                    || "Con Incidencia".equalsIgnoreCase(p.getEstado())
                    || "Registrada".equalsIgnoreCase(estInc)
                    || "Revisada".equalsIgnoreCase(estInc);
            if (!completado) {
                puntoSiguiente = p;
                break;
            }
        }
        if (puntoSiguiente == null && !puntos.isEmpty()) {
            puntoSiguiente = puntos.get(0);
        }

        Marker markerASeleccionar = (puntoSiguiente != null) ? markersMap.get(puntoSiguiente.getId()) : null;

        if (markerASeleccionar != null) {
            final Marker markerFinal = markerASeleccionar;
            binding.getRoot().post(() -> {
                if (googleMap == null || !isAdded() || binding == null) return;
                seleccionarPuntoEnMapa(markerFinal, true);
            });
        } else {
            // Centrar y animar cámara asegurando que la vista esté lista
            binding.getRoot().post(this::recentrarEnRuta);
        }
    }

    private void seleccionarPuntoEnMapa(Marker marker, boolean animarCamara) {
        if (marker == null || binding == null || !isAdded()) return;
        Object tag = marker.getTag();
        if (tag instanceof PuntoRuta) {
            PuntoRuta p = (PuntoRuta) tag;
            destinoSeleccionado = new LatLng(p.getLatitud(), p.getLongitud());
            int total = ultimosPuntos != null ? ultimosPuntos.size() : 0;
            String seq = com.example.ecoruta.adapter.PuntoRutaAdapter.obtenerEtiquetaSecuencia(p.getOrden(), total);

            String estadoInc = ultimasIncidencias != null ? ultimasIncidencias.get(p.getId()) : null;
            if (estadoInc == null && p.getEstadoIncidencia() != null) {
                estadoInc = p.getEstadoIncidencia();
            }

            String estadoVisual;
            if ("Resuelta".equalsIgnoreCase(estadoInc)) {
                estadoVisual = "Incidencia Resuelta (Verde)";
            } else if ("Revisada".equalsIgnoreCase(estadoInc)) {
                estadoVisual = "Incidencia Revisada (Amarillo)";
            } else if ("Registrada".equalsIgnoreCase(estadoInc) || "Con Incidencia".equalsIgnoreCase(p.getEstado())) {
                estadoVisual = "Con Incidencia (Rojo)";
            } else if ("Atendido".equalsIgnoreCase(p.getEstado())) {
                estadoVisual = "Atendido (Verde)";
            } else {
                estadoVisual = "Pendiente (Azul)";
            }

            binding.txtPuntoSeleccionadoMapa.setText(
                    seq + " · #" + p.getOrden() + " " + p.getNombrePunto() + " (" + estadoVisual + ") · " + (p.getDireccion() != null ? p.getDireccion() : "")
            );
            binding.btnMapaComoLlegar.setVisibility(View.VISIBLE);

            // Muestra el InfoWindow del marcador (abre la ventanita/burbuja sobre el pin en el mapa)
            marker.showInfoWindow();

            if (animarCamara && googleMap != null) {
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(destinoSeleccionado, 16.5f));
            }
        }
    }

    private void recentrarEnRuta() {
        if (googleMap == null || ultimosPuntos == null || ultimosPuntos.isEmpty() || !isAdded()) return;
        try {
            if (ultimosPuntos.size() == 1) {
                PuntoRuta p = ultimosPuntos.get(0);
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(p.getLatitud(), p.getLongitud()), 16f));
            } else if (ultimoBounds != null) {
                googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(ultimoBounds, 120));
            }
        } catch (Exception e) {
            PuntoRuta p = ultimosPuntos.get(0);
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(p.getLatitud(), p.getLongitud()), 14f));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
