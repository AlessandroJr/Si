package com.example.ecoruta.ui.rutas;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.ecoruta.R;
import com.example.ecoruta.adapter.PuntoRutaAdapter;
import com.example.ecoruta.data.model.PuntoRuta;
import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.model.Vehiculo;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.util.OpcionSelector;
import com.example.ecoruta.util.SelectorBuscadorDialog;

import java.util.ArrayList;
import com.example.ecoruta.data.remote.dto.request.CrearVehiculoRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.IncidenciaRepository;
import com.example.ecoruta.data.repository.RutaRepository;
import com.example.ecoruta.databinding.FragmentDetalleRutaBinding;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.util.LocationUtils;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DetalleRutaFragment extends Fragment {

    private FragmentDetalleRutaBinding binding;
    private DetalleRutaViewModel viewModel;
    private PuntoRutaAdapter puntoAdapter;
    private SessionManager sessionManager;
    private IncidenciaRepository incidenciaRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private FusedLocationProviderClient fusedLocationClient;

    private int rutaId;
    private Ruta rutaActual;
    private List<PuntoRuta> puntosActuales;

    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) obtenerUbicacionAproximada();
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentDetalleRutaBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        sessionManager = new SessionManager(requireContext());
        incidenciaRepository = new IncidenciaRepository(requireContext());
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        Bundle args = getArguments();
        rutaId = args != null ? args.getInt("ruta_id", 0) : 0;

        configurarRecyclerView();
        configurarViewModel();
        configurarEventos();
        solicitarUbicacionDistancia();

        if (rutaId > 0) {
            viewModel.cargarDetalle(rutaId);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (rutaId > 0 && viewModel != null) {
            viewModel.cargarDetalle(rutaId);
        }
    }

    private void configurarRecyclerView() {
        boolean esOperario = "Operario".equalsIgnoreCase(sessionManager.getRol());
        puntoAdapter = new PuntoRutaAdapter(esOperario, new PuntoRutaAdapter.OnPuntoActionListener() {
            @Override
            public void onComoLlegar(PuntoRuta punto) {
                abrirIndicacionesGoogleMaps(punto);
            }

            @Override
            public void onAtender(PuntoRuta punto) {
                // Validación: si la ruta no ha iniciado (Programada) o ya está finalizada, bloquear
                if (rutaActual != null && !"En curso".equalsIgnoreCase(rutaActual.getEstado())) {
                    if ("Programada".equalsIgnoreCase(rutaActual.getEstado())) {
                        Toast.makeText(requireContext(), getString(R.string.error_start_route_before_attend), Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), Helper.traducirEstadoRuta(requireContext(), rutaActual.getEstado()), Toast.LENGTH_SHORT).show();
                    }
                    return;
                }

                // Validación de secuencia obligatoria: no se puede atender un punto si existen paradas previas pendientes
                if (puntosActuales != null) {
                    for (PuntoRuta previo : puntosActuales) {
                        if (previo.getOrden() < punto.getOrden() && "Pendiente".equalsIgnoreCase(previo.getEstado())) {
                            String seqPrevio = PuntoRutaAdapter.obtenerEtiquetaSecuencia(previo.getOrden(), puntosActuales.size());
                            String mensaje = getString(R.string.status_previous_stop_pending, previo.getOrden())
                                    + " [" + seqPrevio + " · " + previo.getNombrePunto() + "]";
                            new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                                    .setTitle(getString(R.string.dialog_mandatory_sequence_title))
                                    .setMessage(mensaje)
                                    .setIcon(android.R.drawable.ic_dialog_alert)
                                    .setPositiveButton(getString(R.string.btn_understood), null)
                                    .show();
                            return;
                        }
                    }
                }

                Bundle bundle = new Bundle();
                bundle.putInt("ruta_punto_id", punto.getId());
                bundle.putInt("id_ruta", rutaId);
                bundle.putString("nombre_punto", punto.getNombrePunto());
                bundle.putString("direccion", punto.getDireccion());
                bundle.putString("codigo_qr", punto.getCodigoQr());
                bundle.putDouble("latitud", punto.getLatitud());
                bundle.putDouble("longitud", punto.getLongitud());
                bundle.putInt("radio_validacion", punto.getRadioValidacion());
                bundle.putInt("orden", punto.getOrden());
                bundle.putInt("total_puntos", rutaActual != null ? rutaActual.getTotalPuntos() : 0);
                Navigation.findNavController(requireView())
                        .navigate(R.id.action_detalleRutaFragment_to_atenderPuntoFragment, bundle);
            }

            @Override
            public void onIncidencia(PuntoRuta punto) {
                if (rutaActual != null && !"En curso".equalsIgnoreCase(rutaActual.getEstado())) {
                    if ("Programada".equalsIgnoreCase(rutaActual.getEstado())) {
                        Toast.makeText(requireContext(), getString(R.string.error_start_route_before_report), Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), Helper.traducirEstadoRuta(requireContext(), rutaActual.getEstado()), Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                Bundle bundle = new Bundle();
                bundle.putInt("ruta_punto_id", punto.getId());
                bundle.putInt("id_ruta", rutaId);
                bundle.putString("nombre_punto", punto.getNombrePunto());
                Navigation.findNavController(requireView())
                        .navigate(R.id.action_detalleRutaFragment_to_reportarIncidenciaFragment, bundle);
            }

            @Override
            public void onVerEvidencia(PuntoRuta punto) {
                mostrarDialogoEvidenciaPunto(punto);
            }
        });

        binding.rvPuntosRuta.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPuntosRuta.setAdapter(puntoAdapter);
    }

    private void configurarViewModel() {
        viewModel = new ViewModelProvider(this).get(DetalleRutaViewModel.class);

        viewModel.getUiState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;
            switch (state.getEstado()) {
                case LOADING:
                    binding.progressDetalle.setVisibility(View.VISIBLE);
                    binding.layoutContenidoDetalle.setVisibility(View.GONE);
                    binding.layoutErrorDetalle.setVisibility(View.GONE);
                    break;
                case CONTENT:
                    binding.progressDetalle.setVisibility(View.GONE);
                    binding.layoutErrorDetalle.setVisibility(View.GONE);
                    binding.layoutContenidoDetalle.setVisibility(View.VISIBLE);
                    mostrarRuta(state.getRuta(), state.getPuntos(), state.isDesdeCache());
                    break;
                case ERROR:
                    binding.progressDetalle.setVisibility(View.GONE);
                    binding.layoutContenidoDetalle.setVisibility(View.GONE);
                    binding.layoutErrorDetalle.setVisibility(View.VISIBLE);
                    binding.txtErrorDetalle.setText(state.getMensaje());
                    break;
            }
        });

        viewModel.getAccionResultado().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && getView() != null) {
                Snackbar.make(binding.getRoot(), msg, Snackbar.LENGTH_LONG).show();
                viewModel.limpiarResultadoAccion();
            }
        });

        viewModel.getErrorIniciarRuta().observe(getViewLifecycleOwner(), errMsg -> {
            if (errMsg != null && isAdded() && binding != null) {
                viewModel.limpiarErrorIniciarRuta();
                binding.btnIniciarRuta.setText(getString(R.string.btn_start_route));
                binding.btnIniciarRuta.setEnabled(true);
                new AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.dialog_active_route_title))
                        .setMessage(errMsg)
                        .setIcon(android.R.drawable.ic_dialog_alert)
                        .setPositiveButton(getString(R.string.btn_understood), null)
                        .show();
            }
        });

        // Al iniciar la ruta con éxito, mostrar confirmación y enviar al mapa (la notificación push la envía el servidor al Supervisor)
        viewModel.getEventoRutaIniciada().observe(getViewLifecycleOwner(), iniciada -> {
            if (iniciada != null && iniciada && getView() != null && isAdded()) {
                viewModel.limpiarEventoRutaIniciada();
                Toast.makeText(requireContext(), getString(R.string.msg_route_started_success), Toast.LENGTH_SHORT).show();
                if (getActivity() instanceof com.example.ecoruta.MenuActivity) {
                    ((com.example.ecoruta.MenuActivity) getActivity()).navegarAMapaRuta(rutaId);
                } else {
                    Bundle bundle = new Bundle();
                    bundle.putInt("ruta_id", rutaId);
                    try {
                        androidx.navigation.NavOptions navOptions = new androidx.navigation.NavOptions.Builder()
                                .setLaunchSingleTop(true)
                                .build();
                        Navigation.findNavController(requireView())
                                .navigate(R.id.mapaRutaFragment, bundle, navOptions);
                    } catch (Exception e) {
                        android.util.Log.e("DetalleRutaFragment", "Error al navegar al mapa", e);
                    }
                }
            }
        });

        viewModel.getAccionEnProceso().observe(getViewLifecycleOwner(), enProceso -> {
            boolean enabled = enProceso == null || !enProceso;
            binding.btnIniciarRuta.setEnabled(enabled);
            binding.btnFinalizarRuta.setEnabled(enabled);
            binding.btnAsignarRuta.setEnabled(enabled);
            binding.btnControlFiscalizador.setEnabled(enabled);
        });
    }

    private void mostrarRuta(Ruta ruta, List<PuntoRuta> puntos, boolean desdeCache) {
        this.rutaActual = ruta;
        this.puntosActuales = puntos;
        binding.txtCodigoDetalle.setText(ruta.getCodigo());
        binding.chipEstadoDetalle.setText(Helper.traducirEstadoRuta(requireContext(), ruta.getEstado()));
        aplicarEstiloEstado(ruta.getEstado());
        binding.txtInfoFechaTurno.setText(getString(R.string.prefix_date, ruta.getFecha())
                + " · " + getString(R.string.prefix_shift, Helper.traducirTurno(requireContext(), ruta.getTurno())));
        binding.txtInfoOperarioVehiculo.setText(getString(R.string.prefix_operator, ruta.getNombreOperario())
                + " · " + getString(R.string.prefix_vehicle, ruta.getPlacaVehiculo()));

        int porcentaje = Math.round(ruta.getPorcentajeAvance());
        binding.progressAvanceDetalle.setProgress(porcentaje);
        binding.txtAvanceDetalle.setText(getString(R.string.prefix_progress,
                porcentaje,
                ruta.getPuntosAtendidos(),
                ruta.getTotalPuntos()));

        configurarBotonesPorRol(ruta);
        puntoAdapter.setEstadoRuta(ruta.getEstado());
        puntoAdapter.actualizarLista(puntos);

        if (desdeCache && getView() != null) {
            Snackbar.make(binding.getRoot(), getString(R.string.banner_offline_mode), Snackbar.LENGTH_SHORT).show();
        }
    }

    private void aplicarEstiloEstado(String estado) {
        if (binding == null || getContext() == null) return;
        int textColor;
        int bgColor;
        if (estado == null) estado = "Programada";
        switch (estado) {
            case "En curso":
                textColor = ContextCompat.getColor(requireContext(), R.color.ecoruta_progress);
                bgColor = ContextCompat.getColor(requireContext(), R.color.ecoruta_progress_bg);
                break;
            case "Finalizada":
                textColor = ContextCompat.getColor(requireContext(), R.color.ecoruta_available);
                bgColor = ContextCompat.getColor(requireContext(), R.color.ecoruta_available_bg);
                break;
            case "Observada":
                textColor = ContextCompat.getColor(requireContext(), R.color.ecoruta_danger);
                bgColor = ContextCompat.getColor(requireContext(), R.color.ecoruta_danger_bg);
                break;
            default:
                textColor = ContextCompat.getColor(requireContext(), R.color.ecoruta_pending);
                bgColor = ContextCompat.getColor(requireContext(), R.color.ecoruta_pending_bg);
                break;
        }
        binding.chipEstadoDetalle.setTextColor(textColor);
        binding.chipEstadoDetalle.setChipBackgroundColor(ColorStateList.valueOf(bgColor));
    }

    private void configurarBotonesPorRol(Ruta ruta) {
        String rol = sessionManager.getRol();
        String estado = ruta.getEstado();
        boolean esFinalizada = "Finalizada".equalsIgnoreCase(estado);
        boolean esObservada = "Observada".equalsIgnoreCase(estado);

        if (esFinalizada) {
            binding.cardBannerFinalizada.setVisibility(View.VISIBLE);
            binding.cardBannerFinalizada.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_available_bg));
            binding.cardBannerFinalizada.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_available));
            binding.txtBannerFinalizada.setText(R.string.banner_route_finished);
            binding.txtBannerFinalizada.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_available));
        } else if (esObservada) {
            binding.cardBannerFinalizada.setVisibility(View.VISIBLE);
            binding.cardBannerFinalizada.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger_bg));
            binding.cardBannerFinalizada.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
            binding.txtBannerFinalizada.setText(R.string.banner_route_observed);
            binding.txtBannerFinalizada.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
        } else {
            binding.cardBannerFinalizada.setVisibility(View.GONE);
        }

        // Bloquear y deshabilitar acciones de edición / registro en puntos si la ruta está finalizada u observada
        if (puntoAdapter != null) {
            puntoAdapter.setRutaFinalizada(esFinalizada || esObservada);
            puntoAdapter.setEstadoRuta(estado);
        }

        binding.btnIniciarRuta.setVisibility(View.GONE);
        binding.btnFinalizarRuta.setVisibility(View.GONE);
        binding.btnAsignarRuta.setVisibility(View.GONE);
        binding.btnControlFiscalizador.setVisibility(View.GONE);

        if ("Operario".equalsIgnoreCase(rol)) {
            binding.btnIncidenciasHistorial.setVisibility(View.GONE);

            if ("Programada".equalsIgnoreCase(estado)) {
                binding.btnIniciarRuta.setVisibility(View.VISIBLE);
                binding.btnIniciarRuta.setText(getString(R.string.btn_start_route));
            } else if ("En curso".equalsIgnoreCase(estado)) {
                binding.btnFinalizarRuta.setVisibility(View.VISIBLE);
                binding.btnFinalizarRuta.setText(getString(R.string.btn_finish_route));
            }
        } else if ("Supervisor".equalsIgnoreCase(rol)) {
            binding.btnIncidenciasHistorial.setVisibility(View.VISIBLE);
            if (!esFinalizada && !esObservada) {
                binding.btnAsignarRuta.setVisibility(View.VISIBLE);
                binding.btnAsignarRuta.setText(getString(R.string.btn_reassign_operator));
                binding.btnFinalizarRuta.setVisibility(View.VISIBLE);
                binding.btnFinalizarRuta.setText(getString(R.string.btn_supervisor_manual_close));
            } else {
                binding.btnAsignarRuta.setVisibility(View.VISIBLE);
                binding.btnAsignarRuta.setText(getString(R.string.btn_reassign_operator));
                binding.btnControlFiscalizador.setText(getString(R.string.btn_supervisor_reopen));
                binding.btnControlFiscalizador.setVisibility(View.VISIBLE);
            }
        } else if ("Fiscalizador".equalsIgnoreCase(rol)) {
            binding.btnIncidenciasHistorial.setVisibility(View.VISIBLE);
            if (esFinalizada || esObservada) {
                binding.btnControlFiscalizador.setText(getString(R.string.btn_audit_observe));
                binding.btnControlFiscalizador.setVisibility(View.VISIBLE);
            }
        }
    }

    private void configurarEventos() {
        binding.btnReintentarDetalle.setOnClickListener(v -> viewModel.cargarDetalle(rutaId));

        // Transición y efecto visual atractivo al pulsar 'Iniciar recorrido'
        binding.btnIniciarRuta.setOnClickListener(v -> {
            if (rutaActual != null) {
                String errorHorario = Helper.validarHorarioTurnoParaIniciar(requireContext(), rutaActual.getFecha(), rutaActual.getTurno());
                if (errorHorario != null) {
                    new AlertDialog.Builder(requireContext())
                            .setTitle(getString(R.string.dialog_shift_not_allowed_title))
                            .setMessage(errorHorario)
                            .setIcon(android.R.drawable.ic_dialog_alert)
                            .setPositiveButton(getString(R.string.btn_understood), (dialog, which) -> viewModel.cargarDetalle(rutaId))
                            .show();
                    return;
                }
            }

            v.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
            v.animate()
                    .scaleX(0.90f)
                    .scaleY(0.90f)
                    .setDuration(120)
                    .withEndAction(() -> {
                        v.animate()
                                .scaleX(1.06f)
                                .scaleY(1.06f)
                                .setDuration(140)
                                .withEndAction(() -> {
                                    v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100).start();
                                    binding.btnIniciarRuta.setText(getString(R.string.status_starting_route));
                                    binding.btnIniciarRuta.setEnabled(false);
                                    viewModel.iniciarRuta(rutaId);
                                })
                                .start();
                    })
                    .start();
        });

        binding.btnFinalizarRuta.setOnClickListener(v -> {
            String rol = sessionManager.getRol();
            if ("Supervisor".equalsIgnoreCase(rol)) {
                abrirDialogoCierreSupervisor();
            } else {
                confirmarFinalizacionOperario();
            }
        });

        binding.btnVerMapa.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putInt("ruta_id", rutaId);
            Navigation.findNavController(requireView())
                    .navigate(R.id.action_detalleRutaFragment_to_mapaRutaFragment, bundle);
        });

        binding.btnIncidenciasHistorial.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putInt("ruta_id", rutaId);
            bundle.putString("codigo_ruta", rutaActual != null ? rutaActual.getCodigo() : "");
            Navigation.findNavController(requireView())
                    .navigate(R.id.action_detalleRutaFragment_to_incidenciasHistorialFragment, bundle);
        });

        binding.btnAsignarRuta.setOnClickListener(v -> abrirDialogoAsignacion());
        binding.btnControlFiscalizador.setOnClickListener(v -> abrirDialogoEstadoControl());
    }

    private void abrirDialogoCierreSupervisor() {
        ScrollView scrollView = new ScrollView(requireContext());
        scrollView.setFillViewport(true);
        scrollView.setScrollContainer(true);

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 24);

        EditText inputMotivo = new EditText(requireContext());
        inputMotivo.setHint(getString(R.string.hint_observation));
        inputMotivo.setText(getString(R.string.msg_manual_close_reason_default));
        inputMotivo.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
        inputMotivo.setHintTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));

        layout.addView(inputMotivo);
        scrollView.addView(layout);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.dialog_manual_close_title))
                .setMessage(getString(R.string.dialog_manual_close_msg))
                .setView(scrollView)
                .setPositiveButton(getString(R.string.btn_finish_route), (d, which) -> {
                    String motivo = inputMotivo.getText().toString().trim();
                    viewModel.finalizarRuta(rutaId, motivo);
                })
                .setNegativeButton(getString(R.string.btn_cancel), null)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
    }

    private void confirmarFinalizacionOperario() {
        new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.dialog_finish_route_title))
                .setMessage(getString(R.string.dialog_finish_route_msg))
                .setPositiveButton(getString(R.string.btn_yes_finish), (dialog, which) -> viewModel.finalizarRuta(rutaId, null))
                .setNegativeButton(getString(R.string.btn_cancel), null)
                .show();
    }

    private void abrirIndicacionesGoogleMaps(PuntoRuta punto) {
        Uri uri = Uri.parse(String.format(Locale.US, "google.navigation:q=%f,%f",
                punto.getLatitud(), punto.getLongitud()));
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, uri);
        mapIntent.setPackage("com.google.android.apps.maps");
        if (mapIntent.resolveActivity(requireContext().getPackageManager()) != null) {
            startActivity(mapIntent);
        } else {
            Uri webUri = Uri.parse(String.format(Locale.US,
                    "https://www.google.com/maps/dir/?api=1&destination=%f,%f",
                    punto.getLatitud(), punto.getLongitud()));
            startActivity(new Intent(Intent.ACTION_VIEW, webUri));
        }
    }

    private void abrirDialogoAsignacion() {
        RutaRepository repo = new RutaRepository(requireContext());
        repo.listarOperarios(new Callback<ApiResponse<List<Usuario>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<Usuario>>> call,
                                   @NonNull Response<ApiResponse<List<Usuario>>> respOp) {
                if (!respOp.isSuccessful() || respOp.body() == null || respOp.body().getData() == null) {
                    Toast.makeText(requireContext(), getString(R.string.msg_load_operators_error), Toast.LENGTH_SHORT).show();
                    return;
                }
                List<Usuario> operarios = respOp.body().getData();
                repo.listarVehiculos(new Callback<ApiResponse<List<Vehiculo>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<Vehiculo>>> call,
                                           @NonNull Response<ApiResponse<List<Vehiculo>>> respVeh) {
                        if (!respVeh.isSuccessful() || respVeh.body() == null || respVeh.body().getData() == null) {
                            Toast.makeText(requireContext(), getString(R.string.msg_load_vehicles_error), Toast.LENGTH_SHORT).show();
                            return;
                        }
                        mostrarDialogoSeleccionAsignacion(operarios, respVeh.body().getData());
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<Vehiculo>>> call, @NonNull Throwable t) {
                        Toast.makeText(requireContext(), getString(R.string.error_network_generic), Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<Usuario>>> call, @NonNull Throwable t) {
                Toast.makeText(requireContext(), getString(R.string.error_network_generic), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void mostrarDialogoSeleccionAsignacion(List<Usuario> operarios, List<Vehiculo> vehiculos) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(36, 16, 36, 8);

        final Usuario[] opSelHolder = {operarios != null && !operarios.isEmpty() ? operarios.get(0) : null};
        final Vehiculo[] vehSelHolder = {vehiculos != null && !vehiculos.isEmpty() ? vehiculos.get(0) : null};

        final SelectorBuscadorDialog.SelectorTrigger[] triggerOp = new SelectorBuscadorDialog.SelectorTrigger[1];
        final SelectorBuscadorDialog.SelectorTrigger[] triggerVeh = new SelectorBuscadorDialog.SelectorTrigger[1];

        TextView lblDesc = new TextView(requireContext());
        lblDesc.setText(getString(R.string.card_assign_operator_hint));
        lblDesc.setTextSize(12);
        lblDesc.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
        lblDesc.setPadding(0, 0, 0, 10);
        layout.addView(lblDesc);

        // 1. Selector Buscador de Operario
        triggerOp[0] = SelectorBuscadorDialog.crearTrigger(
                requireContext(),
                "",
                getString(R.string.role_operator) + " *",
                opSelHolder[0] != null ? (opSelHolder[0].getNombre() + " (" + opSelHolder[0].getCorreo() + ")") : getString(R.string.selector_search_hint),
                v -> {
                    List<OpcionSelector> opciones = new ArrayList<>();
                    if (operarios != null) {
                        for (Usuario u : operarios) {
                            opciones.add(new OpcionSelector(
                                    String.valueOf(u.getUsuarioId()),
                                    u.getNombre(),
                                    u.getCorreo(),
                                    Helper.traducirRol(requireContext(), u.getRol()),
                                    "",
                                    u
                            ));
                        }
                    }
                    SelectorBuscadorDialog.mostrar(
                            requireContext(),
                            getString(R.string.btn_assign_operator),
                            getString(R.string.selector_subtitle_default),
                            getString(R.string.selector_search_hint),
                            opciones,
                            opcion -> {
                                opSelHolder[0] = (Usuario) opcion.getPayload();
                                if (opSelHolder[0] != null) {
                                    triggerOp[0].setValor(opSelHolder[0].getNombre() + " (" + opSelHolder[0].getCorreo() + ")");
                                }
                            }
                    );
                }
        );
        layout.addView(triggerOp[0].getView());

        // 2. Selector Buscador de Vehículo
        triggerVeh[0] = SelectorBuscadorDialog.crearTrigger(
                requireContext(),
                "",
                getString(R.string.hint_vehicle_type),
                vehSelHolder[0] != null ? (vehSelHolder[0].getPlaca() + " · " + vehSelHolder[0].getTipo()) : getString(R.string.selector_search_hint),
                v -> {
                    List<OpcionSelector> opciones = new ArrayList<>();
                    if (vehiculos != null) {
                        for (Vehiculo veh : vehiculos) {
                            String sub = veh.getTipo() + (veh.getCapacidad() > 0 ? " · " + veh.getCapacidad() + " Tn" : "");
                            opciones.add(new OpcionSelector(
                                    String.valueOf(veh.getId()),
                                    veh.getPlaca(),
                                    sub,
                                    veh.getEstado() != null ? veh.getEstado() : getString(R.string.state_active),
                                    "",
                                    veh
                            ));
                        }
                    }
                    SelectorBuscadorDialog.mostrar(
                            requireContext(),
                            getString(R.string.hint_vehicle_type),
                            getString(R.string.selector_subtitle_default),
                            getString(R.string.selector_search_hint),
                            opciones,
                            opcion -> {
                                vehSelHolder[0] = (Vehiculo) opcion.getPayload();
                                if (vehSelHolder[0] != null) {
                                    triggerVeh[0].setValor(vehSelHolder[0].getPlaca() + " · " + vehSelHolder[0].getTipo());
                                }
                            }
                    );
                }
        );
        layout.addView(triggerVeh[0].getView());

        MaterialButton btnNuevoVeh = new MaterialButton(requireContext());
        btnNuevoVeh.setText(getString(R.string.card_vehicle_not_found_prompt));
        btnNuevoVeh.setTextSize(12);
        btnNuevoVeh.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_light));
        btnNuevoVeh.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_dark));
        btnNuevoVeh.setCornerRadius(12);
        LinearLayout.LayoutParams lpBtn = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBtn.topMargin = 12;
        lpBtn.bottomMargin = 8;
        btnNuevoVeh.setLayoutParams(lpBtn);
        layout.addView(btnNuevoVeh);

        btnNuevoVeh.setOnClickListener(v -> mostrarDialogoFormularioVehiculo(vehiculos, triggerVeh[0], vehSelHolder));

        com.example.ecoruta.util.DialogKeyboardHelper.crearDialogoFormulario(
                requireContext(),
                getString(R.string.dialog_assign_title),
                layout,
                getString(R.string.btn_save),
                getString(R.string.btn_cancel),
                false,
                true,
                (dlg, btnPos) -> {
                    if (opSelHolder[0] == null) {
                        Toast.makeText(requireContext(), getString(R.string.error_select_valid_operator), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (vehSelHolder[0] == null) {
                        Toast.makeText(requireContext(), getString(R.string.error_select_valid_vehicle), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dlg.dismiss();
                    viewModel.asignarRuta(rutaId, opSelHolder[0].getUsuarioId(), vehSelHolder[0].getId());
                }
        ).show();
    }

    private void mostrarDialogoFormularioVehiculo(List<Vehiculo> vehiculosCatalogo,
                                                 SelectorBuscadorDialog.SelectorTrigger triggerVeh,
                                                 Vehiculo[] vehSelHolder) {
        View formView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_formulario_nuevo_vehiculo, null);
        TextInputEditText edtPlacaVehiculo = formView.findViewById(R.id.edtPlacaVehiculo);
        AutoCompleteTextView actvTipoVehiculo = formView.findViewById(R.id.actvTipoVehiculo);
        TextInputEditText edtCapacidadVehiculo = formView.findViewById(R.id.edtCapacidadVehiculo);
        TextInputEditText edtCodigoQrVehiculo = formView.findViewById(R.id.edtCodigoQrVehiculo);
        MaterialButton btnCancelar = formView.findViewById(R.id.btnCancelarFormularioVehiculo);
        MaterialButton btnGuardar = formView.findViewById(R.id.btnGuardarVehiculo);

        String[] tiposApi = new String[]{"Compactador", "Camión Baranda", "Furgón Recolector", "Camión Cisterna", "Trimóvil de Carga"};
        String[] tiposUi = new String[]{
                getString(R.string.vehicle_type_compactor),
                getString(R.string.vehicle_type_baranda),
                getString(R.string.vehicle_type_furgon),
                getString(R.string.vehicle_type_cisterna),
                getString(R.string.vehicle_type_trimoto)
        };
        ArrayAdapter<String> adapterTipos = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, tiposUi);
        actvTipoVehiculo.setAdapter(adapterTipos);
        actvTipoVehiculo.setText(tiposUi[0], false);

        android.app.Dialog dialogForm = com.example.ecoruta.util.DialogKeyboardHelper.envolverEnDialogoTarjeta(
                requireContext(), formView, false
        );

        btnCancelar.setOnClickListener(v -> dialogForm.dismiss());

        btnGuardar.setOnClickListener(v -> {
            String placa = edtPlacaVehiculo.getText() != null ? edtPlacaVehiculo.getText().toString().trim().toUpperCase() : "";
            String tipoRaw = actvTipoVehiculo.getText() != null ? actvTipoVehiculo.getText().toString().trim() : tiposUi[0];
            String tipo = tipoRaw;
            for (int i = 0; i < tiposUi.length; i++) {
                if (tiposUi[i].equalsIgnoreCase(tipoRaw)) {
                    tipo = tiposApi[i];
                    break;
                }
            }
            String capStr = edtCapacidadVehiculo.getText() != null ? edtCapacidadVehiculo.getText().toString().trim() : "";
            String qr = edtCodigoQrVehiculo.getText() != null ? edtCodigoQrVehiculo.getText().toString().trim().toUpperCase() : "";

            if (placa.isEmpty()) {
                edtPlacaVehiculo.setError(getString(R.string.error_vehicle_plate_required));
                edtPlacaVehiculo.requestFocus();
                return;
            }

            if (placa.length() < 3 || placa.length() > 10) {
                edtPlacaVehiculo.setError(getString(R.string.error_vehicle_plate_length));
                edtPlacaVehiculo.requestFocus();
                return;
            }

            if (tipo.isEmpty()) {
                actvTipoVehiculo.setError(getString(R.string.error_vehicle_type_required));
                actvTipoVehiculo.requestFocus();
                return;
            }

            if (capStr.isEmpty()) {
                edtCapacidadVehiculo.setError(getString(R.string.error_vehicle_capacity_required));
                edtCapacidadVehiculo.requestFocus();
                return;
            }

            double capacidad;
            try {
                capacidad = Double.parseDouble(capStr);
                if (capacidad <= 0) {
                    edtCapacidadVehiculo.setError(getString(R.string.error_vehicle_capacity_positive));
                    edtCapacidadVehiculo.requestFocus();
                    return;
                }
            } catch (NumberFormatException e) {
                edtCapacidadVehiculo.setError(getString(R.string.error_vehicle_capacity_numeric));
                edtCapacidadVehiculo.requestFocus();
                return;
            }

            if (qr.isEmpty()) {
                qr = "QR_VEH_" + placa;
            }

            btnGuardar.setEnabled(false);
            Toast.makeText(requireContext(), getString(R.string.vehicle_registering_msg), Toast.LENGTH_SHORT).show();

            final String tipoFinal = tipo;
            CrearVehiculoRequest request = new CrearVehiculoRequest(placa, tipoFinal, capacidad, qr, "Operativo");
            RetrofitClient.createService().crearVehiculo(request).enqueue(new Callback<ApiResponse<Vehiculo>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<Vehiculo>> call,
                                       @NonNull Response<ApiResponse<Vehiculo>> response) {
                    if (!isAdded()) return;

                    if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                        Vehiculo nuevoVehiculo = response.body().getData();
                        if (nuevoVehiculo == null) {
                            nuevoVehiculo = new Vehiculo(0, placa, tipoFinal, capacidad, "Operativo");
                        }

                        if (vehiculosCatalogo != null) {
                            vehiculosCatalogo.add(nuevoVehiculo);
                            if (vehSelHolder != null) {
                                vehSelHolder[0] = nuevoVehiculo;
                            }
                            if (triggerVeh != null) {
                                triggerVeh.setValor(nuevoVehiculo.getPlaca() + " · " + nuevoVehiculo.getTipo());
                            }
                        }

                        Toast.makeText(requireContext(), getString(R.string.vehicle_registered_success, placa), Toast.LENGTH_LONG).show();
                        dialogForm.dismiss();
                    } else {
                        btnGuardar.setEnabled(true);
                        String err = Helper.extraerMensajeError(response, "Error al registrar el vehículo");
                        Toast.makeText(requireContext(), err, Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<Vehiculo>> call, @NonNull Throwable t) {
                    if (isAdded()) {
                        btnGuardar.setEnabled(true);
                        Toast.makeText(requireContext(), Helper.describirErrorRed(t), Toast.LENGTH_LONG).show();
                    }
                }
            });
        });

        dialogForm.show();
    }


    private void abrirDialogoEstadoControl() {
        String rol = sessionManager.getRol();
        boolean esFiscalizador = "Fiscalizador".equalsIgnoreCase(rol);

        ScrollView scrollView = new ScrollView(requireContext());
        scrollView.setFillViewport(true);
        scrollView.setScrollContainer(true);

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 28, 48, 16);

        TextView txtInstruccion = new TextView(requireContext());
        txtInstruccion.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
        txtInstruccion.setTextSize(13f);
        txtInstruccion.setPadding(0, 0, 0, 16);

        Spinner spEstado = new Spinner(requireContext());
        final String[] opciones;
        final String[] opcionesUi;

        if (esFiscalizador) {
            opciones = new String[]{"Observada", "Finalizada"};
            opcionesUi = new String[]{getString(R.string.filter_observada), getString(R.string.filter_finalizada)};
            txtInstruccion.setText(getString(R.string.dialog_audit_desc));
        } else {
            opciones = new String[]{"Programada", "En curso"};
            opcionesUi = new String[]{getString(R.string.filter_programada), getString(R.string.filter_en_curso)};
            txtInstruccion.setText(getString(R.string.dialog_reopen_desc));
        }

        spEstado.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, opcionesUi));

        layout.addView(txtInstruccion);

        TextView lblEstado = new TextView(requireContext());
        lblEstado.setText(getString(R.string.prefix_target_state));
        lblEstado.setTextSize(13);
        lblEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
        lblEstado.setTypeface(null, android.graphics.Typeface.BOLD);
        lblEstado.setPadding(0, 8, 0, 4);
        layout.addView(lblEstado);
        layout.addView(spEstado);

        // Variables para Fecha y Turno (solo cuando el Supervisor reabre la ruta)
        final Calendar calSeleccionada = Calendar.getInstance();
        final SimpleDateFormat sdfFecha = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        final String[] fechaSeleccionada = new String[]{sdfFecha.format(calSeleccionada.getTime())};
        final List<String> turnosValidos = new ArrayList<>();
        final List<String> turnosApi = new ArrayList<>();
        final Spinner spTurno = new Spinner(requireContext());
        final TextView lblAvisoTurno = new TextView(requireContext());
        final MaterialButton btnSeleccionarFecha = new MaterialButton(requireContext());

        if (!esFiscalizador) {
            // Label y Botón Fecha
            TextView lblFecha = new TextView(requireContext());
            lblFecha.setText(getString(R.string.prefix_new_date));
            lblFecha.setTextSize(13);
            lblFecha.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
            lblFecha.setTypeface(null, android.graphics.Typeface.BOLD);
            lblFecha.setPadding(0, 16, 0, 4);
            layout.addView(lblFecha);

            btnSeleccionarFecha.setText(getString(R.string.prefix_date, fechaSeleccionada[0]));
            btnSeleccionarFecha.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            btnSeleccionarFecha.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_dark));
            btnSeleccionarFecha.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_light));
            btnSeleccionarFecha.setCornerRadius(16);
            layout.addView(btnSeleccionarFecha);

            // Label y Spinner Turno
            TextView lblTurno = new TextView(requireContext());
            lblTurno.setText(getString(R.string.prefix_new_shift));
            lblTurno.setTextSize(13);
            lblTurno.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
            lblTurno.setTypeface(null, android.graphics.Typeface.BOLD);
            lblTurno.setPadding(0, 16, 0, 4);
            layout.addView(lblTurno);

            lblAvisoTurno.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_progress));
            lblAvisoTurno.setTextSize(12);
            lblAvisoTurno.setPadding(0, 4, 0, 8);
            lblAvisoTurno.setVisibility(View.GONE);
            layout.addView(lblAvisoTurno);

            layout.addView(spTurno);

            Runnable actualizarOpcionesTurno = () -> {
                turnosValidos.clear();
                turnosApi.clear();
                Calendar hoy = Calendar.getInstance();
                boolean esHoy = (calSeleccionada.get(Calendar.YEAR) == hoy.get(Calendar.YEAR)
                        && calSeleccionada.get(Calendar.DAY_OF_YEAR) == hoy.get(Calendar.DAY_OF_YEAR));

                String tManana = getString(R.string.shift_morning) + " (07:00 - 13:00)";
                String tTarde = getString(R.string.shift_afternoon) + " (13:00 - 18:00)";
                String tNoche = getString(R.string.shift_night) + " (18:00 - 06:00)";

                if (!esHoy) {
                    turnosValidos.add(tManana); turnosApi.add("Mañana");
                    turnosValidos.add(tTarde); turnosApi.add("Tarde");
                    turnosValidos.add(tNoche); turnosApi.add("Noche");
                    lblAvisoTurno.setVisibility(View.GONE);
                    spTurno.setEnabled(true);
                } else {
                    int hora = hoy.get(Calendar.HOUR_OF_DAY);
                    int minuto = hoy.get(Calendar.MINUTE);
                    int minutosActuales = hora * 60 + minuto;

                    if (minutosActuales >= 1080 || minutosActuales < 360) {
                        turnosValidos.add(tNoche); turnosApi.add("Noche");
                        lblAvisoTurno.setText(getString(R.string.shift_notice_night_only));
                        lblAvisoTurno.setVisibility(View.VISIBLE);
                        spTurno.setEnabled(true);
                    } else if (minutosActuales >= 780) {
                        turnosValidos.add(tTarde); turnosApi.add("Tarde");
                        turnosValidos.add(tNoche); turnosApi.add("Noche");
                        lblAvisoTurno.setText(getString(R.string.shift_notice_afternoon_night));
                        lblAvisoTurno.setVisibility(View.VISIBLE);
                        spTurno.setEnabled(true);
                    } else {
                        turnosValidos.add(tManana); turnosApi.add("Mañana");
                        turnosValidos.add(tTarde); turnosApi.add("Tarde");
                        turnosValidos.add(tNoche); turnosApi.add("Noche");
                        lblAvisoTurno.setVisibility(View.GONE);
                        spTurno.setEnabled(true);
                    }
                }

                if (turnosValidos.isEmpty()) {
                    spTurno.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, new String[]{"--"}));
                } else {
                    spTurno.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, turnosValidos));
                }
            };

            actualizarOpcionesTurno.run();

            btnSeleccionarFecha.setOnClickListener(v -> {
                DatePickerDialog dp = new DatePickerDialog(
                        requireContext(),
                        (view, year, month, dayOfMonth) -> {
                            Calendar elegida = Calendar.getInstance();
                            elegida.set(year, month, dayOfMonth, 0, 0, 0);
                            elegida.set(Calendar.MILLISECOND, 0);

                            Calendar hoyMin = Calendar.getInstance();
                            hoyMin.set(Calendar.HOUR_OF_DAY, 0);
                            hoyMin.set(Calendar.MINUTE, 0);
                            hoyMin.set(Calendar.SECOND, 0);
                            hoyMin.set(Calendar.MILLISECOND, 0);

                            if (elegida.before(hoyMin)) {
                                Toast.makeText(requireContext(), getString(R.string.error_date_past), Toast.LENGTH_SHORT).show();
                                return;
                            }

                            calSeleccionada.set(year, month, dayOfMonth);
                            fechaSeleccionada[0] = sdfFecha.format(calSeleccionada.getTime());
                            btnSeleccionarFecha.setText(getString(R.string.prefix_date, fechaSeleccionada[0]));
                            actualizarOpcionesTurno.run();
                        },
                        calSeleccionada.get(Calendar.YEAR),
                        calSeleccionada.get(Calendar.MONTH),
                        calSeleccionada.get(Calendar.DAY_OF_MONTH)
                );
                dp.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
                dp.show();
            });
        }

        // Comentario / Motivo
        TextView lblComentario = new TextView(requireContext());
        lblComentario.setText(getString(R.string.hint_observation));
        lblComentario.setTextSize(13);
        lblComentario.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
        lblComentario.setTypeface(null, android.graphics.Typeface.BOLD);
        lblComentario.setPadding(0, 16, 0, 4);
        layout.addView(lblComentario);

        EditText txtComentario = new EditText(requireContext());
        txtComentario.setHint(getString(R.string.hint_incidence_description));
        txtComentario.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
        txtComentario.setHintTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
        layout.addView(txtComentario);

        scrollView.addView(layout);

        String titulo = esFiscalizador ? getString(R.string.dialog_audit_title) : getString(R.string.dialog_reopen_title);
        String textoBoton = getString(R.string.btn_confirm);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(titulo)
                .setView(scrollView)
                .setPositiveButton(textoBoton, null)
                .setNegativeButton(getString(R.string.btn_cancel), null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String nuevoEstado = opciones[spEstado.getSelectedItemPosition()];
                String comentario = txtComentario.getText().toString().trim();

                if (esFiscalizador) {
                    if ("Observada".equalsIgnoreCase(nuevoEstado) && comentario.isEmpty()) {
                        txtComentario.setError(getString(R.string.hint_incidence_description));
                        txtComentario.requestFocus();
                        return;
                    }
                    viewModel.cambiarEstadoRuta(rutaId, nuevoEstado, comentario);
                    dialog.dismiss();
                    return;
                }

                // Validación Supervisor
                if (turnosApi.isEmpty() || spTurno.getSelectedItemPosition() < 0) {
                    Toast.makeText(requireContext(), getString(R.string.error_no_shifts_today), Toast.LENGTH_LONG).show();
                    return;
                }

                int posTurno = spTurno.getSelectedItemPosition();
                if (posTurno >= turnosApi.size()) {
                    Toast.makeText(requireContext(), getString(R.string.error_select_valid_shift), Toast.LENGTH_SHORT).show();
                    return;
                }

                String turnoElegido = turnosApi.get(posTurno);

                if (comentario.isEmpty()) {
                    txtComentario.setError(getString(R.string.hint_incidence_description));
                    txtComentario.requestFocus();
                    return;
                }

                viewModel.cambiarEstadoRuta(rutaId, nuevoEstado, comentario, fechaSeleccionada[0], turnoElegido);
                dialog.dismiss();
            });
        });

        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
    }

    private void mostrarDialogoEvidenciaPunto(PuntoRuta punto) {
        if (punto == null || getContext() == null) return;

        ScrollView scrollView = new ScrollView(requireContext());
        scrollView.setFillViewport(true);
        scrollView.setScrollContainer(true);

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 28, 48, 24);

        int colorPrimario = ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary);
        int colorSecundario = ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary);

        // Subtítulo con secuencia y dirección
        TextView txtSub = new TextView(requireContext());
        String seq = PuntoRutaAdapter.obtenerEtiquetaSecuencia(punto.getOrden(), 0);
        txtSub.setText(getString(R.string.label_stop_number, punto.getOrden()) + " (" + seq + ")\n" + getString(R.string.label_address) + ": " + punto.getDireccion());
        txtSub.setTextColor(colorSecundario);
        txtSub.setTextSize(13f);
        txtSub.setPadding(0, 0, 0, 16);
        layout.addView(txtSub);

        // Datos de auditoría y trazabilidad
        TextView txtDatos = new TextView(requireContext());
        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.profile_label_status)).append(": ")
                .append(Helper.traducirEstadoPunto(requireContext(), punto.getEstado() != null ? punto.getEstado() : "Atendido")).append("\n");
        sb.append(getString(R.string.prefix_qr, punto.getCodigoQr() != null ? punto.getCodigoQr() : "—")).append("\n");
        sb.append(getString(R.string.prefix_date, punto.getFechaAtencion() != null ? punto.getFechaAtencion() : "—")).append("\n");

        if (punto.getLatRegistro() != null && punto.getLonRegistro() != null) {
            sb.append(String.format(Locale.US, "GPS: %.6f, %.6f\n", punto.getLatRegistro(), punto.getLonRegistro()));
            double dist = LocationUtils.calcularDistanciaMetros(
                    punto.getLatRegistro(), punto.getLonRegistro(), punto.getLatitud(), punto.getLongitud());
            sb.append(getString(R.string.prefix_distance, String.format(Locale.US, "%.1f m (%d m)", dist, punto.getRadioValidacion()))).append("\n");
        }

        if (punto.getObservacion() != null && !punto.getObservacion().trim().isEmpty()) {
            sb.append(getString(R.string.hint_observation)).append(": ").append(punto.getObservacion()).append("\n");
        }

        txtDatos.setText(sb.toString());
        txtDatos.setTextColor(colorPrimario);
        txtDatos.setTextSize(13.5f);
        txtDatos.setLineSpacing(6f, 1f);
        layout.addView(txtDatos);

        // Título de fotografía
        TextView txtTituloFoto = new TextView(requireContext());
        txtTituloFoto.setText("\n" + getString(R.string.label_photo_evidence_captured));
        txtTituloFoto.setTextColor(colorPrimario);
        txtTituloFoto.setTextSize(14f);
        txtTituloFoto.setTypeface(null, android.graphics.Typeface.BOLD);
        txtTituloFoto.setPadding(0, 8, 0, 12);
        layout.addView(txtTituloFoto);

        String fotoEvidencia = punto.getFotoEvidencia();
        if (fotoEvidencia != null && !fotoEvidencia.trim().isEmpty()) {
            ProgressBar progressBar = new ProgressBar(requireContext());
            progressBar.setIndeterminate(true);
            progressBar.setPadding(0, 16, 0, 16);
            layout.addView(progressBar);

            ImageView imageView = new ImageView(requireContext());
            imageView.setAdjustViewBounds(true);
            imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            imageView.setVisibility(View.GONE);
            layout.addView(imageView);

            incidenciaRepository.descargarEvidencia(fotoEvidencia, new Callback<ResponseBody>() {
                @Override
                public void onResponse(@NonNull Call<ResponseBody> call, @NonNull Response<ResponseBody> response) {
                    if (!isAdded() || getContext() == null) return;
                    if (response.isSuccessful() && response.body() != null) {
                        executor.execute(() -> {
                            try (InputStream is = response.body().byteStream()) {
                                Bitmap bmp = BitmapFactory.decodeStream(is);
                                if (bmp != null && getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        progressBar.setVisibility(View.GONE);
                                        imageView.setImageBitmap(bmp);
                                        imageView.setVisibility(View.VISIBLE);
                                    });
                                }
                            } catch (Exception e) {
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        progressBar.setVisibility(View.GONE);
                                        mostrarErrorFoto(layout, getString(R.string.msg_image_process_error, e.getMessage()));
                                    });
                                }
                            }
                        });
                    } else {
                        progressBar.setVisibility(View.GONE);
                        mostrarErrorFoto(layout, getString(R.string.msg_download_evidence_error));
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                    if (isAdded() && getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            progressBar.setVisibility(View.GONE);
                            mostrarErrorFoto(layout, getString(R.string.error_network_generic));
                        });
                    }
                }
            });
        } else {
            TextView txtSinFoto = new TextView(requireContext());
            txtSinFoto.setText(getString(R.string.label_no_photo_attached));
            txtSinFoto.setTextColor(colorSecundario);
            txtSinFoto.setTextSize(13f);
            txtSinFoto.setPadding(0, 8, 0, 8);
            layout.addView(txtSinFoto);
        }

        scrollView.addView(layout);

        new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.label_audit_stop_title, punto.getNombrePunto()))
                .setView(scrollView)
                .setPositiveButton(getString(R.string.btn_close), null)
                .show();
    }

    private void mostrarErrorFoto(LinearLayout layout, String mensaje) {
        if (getContext() == null) return;
        TextView err = new TextView(requireContext());
        err.setText(mensaje);
        err.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
        err.setTextSize(12.5f);
        err.setPadding(0, 8, 0, 8);
        layout.addView(err);
    }

    private void solicitarUbicacionDistancia() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            obtenerUbicacionAproximada();
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    @SuppressLint("MissingPermission")
    private void obtenerUbicacionAproximada() {
        fusedLocationClient.getLastLocation().addOnSuccessListener(loc -> {
            if (loc != null && puntoAdapter != null) {
                puntoAdapter.actualizarUbicacionActual(loc.getLatitude(), loc.getLongitude());
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
