package com.example.ecoruta.ui.rutas;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.ecoruta.R;
import com.example.ecoruta.adapter.PuntoRutaAdapter;
import com.example.ecoruta.adapter.RutaAdapter;
import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.model.Vehiculo;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.dto.request.CrearPuntoRequest;
import com.example.ecoruta.data.remote.dto.request.CrearRutaRequest;
import com.example.ecoruta.data.remote.dto.request.CrearVehiculoRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.databinding.FragmentRutasBinding;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.Helper;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.example.ecoruta.util.OpcionSelector;
import com.example.ecoruta.util.SelectorBuscadorDialog;

import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RutasFragment extends Fragment {

    private FragmentRutasBinding binding;
    private RutasViewModel viewModel;
    private RutaAdapter rutaAdapter;

    private String filtroEstado = null;
    private String filtroFecha = null;
    private String filtroBusqueda = null;
    private String filtroVigencia = null;
    private boolean actualizandoPorSwipe = false;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentRutasBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        configurarMenuToolbar();
        configurarRecyclerView();
        configurarSwipeRefresh();
        configurarViewModel();
        configurarEventos();
        configurarFabSegunRol();
        actualizarUiFiltroFecha();

        cargarRutas();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getActivity() != null) {
            getActivity().invalidateOptionsMenu();
        }
    }

    private void configurarMenuToolbar() {
        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_rutas, menu);
                aplicarVisibilidadMenu(menu);
            }

            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                aplicarVisibilidadMenu(menu);
            }

            private void aplicarVisibilidadMenu(@NonNull Menu menu) {
                if (!isAdded() || getContext() == null) return;
                SessionManager sm = new SessionManager(requireContext());
                String rolRaw = sm.getRol() != null ? sm.getRol().trim() : "";
                boolean esOperario = "Operario".equalsIgnoreCase(rolRaw) || rolRaw.toLowerCase().contains("opera");
                boolean esFiscalizador = "Fiscalizador".equalsIgnoreCase(rolRaw) || rolRaw.toLowerCase().contains("fiscal");
                boolean esSupervisor = !esOperario && !esFiscalizador;

                MenuItem itemPunto = menu.findItem(R.id.menu_rutas_nuevo_punto);
                if (itemPunto != null) {
                    itemPunto.setVisible(esSupervisor);
                }
                MenuItem itemVeh = menu.findItem(R.id.menu_rutas_nuevo_vehiculo);
                if (itemVeh != null) {
                    itemVeh.setVisible(esSupervisor);
                }
                MenuItem itemMisInc = menu.findItem(R.id.menu_rutas_mis_incidencias);
                if (itemMisInc != null) {
                    itemMisInc.setVisible(esOperario);
                }
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int id = menuItem.getItemId();
                if (id == R.id.menu_rutas_nuevo_punto) {
                    abrirDialogoNuevoPuntoRapido();
                    return true;
                } else if (id == R.id.menu_rutas_nuevo_vehiculo) {
                    mostrarDialogoFormularioVehiculo(null, null, null);
                    return true;
                } else if (id == R.id.menu_rutas_mis_incidencias) {
                    Bundle bundle = new Bundle();
                    bundle.putInt("ruta_id", 0);
                    Navigation.findNavController(requireView())
                            .navigate(R.id.action_rutasFragment_to_incidenciasHistorialFragment, bundle);
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    private void abrirDialogoNuevoPuntoRapido() {
        RetrofitClient.createService().listarPuntosCatalogo().enqueue(new Callback<ApiResponse<List<Map<String, Object>>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<Map<String, Object>>>> call,
                                   @NonNull Response<ApiResponse<List<Map<String, Object>>>> response) {
                if (!isAdded()) return;
                List<Map<String, Object>> catalogo = (response.isSuccessful()
                        && response.body() != null
                        && response.body().getData() != null)
                        ? new ArrayList<>(response.body().getData())
                        : new ArrayList<>();
                mostrarDialogoSeleccionarPuntoEnMapa(catalogo, null, null);
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<Map<String, Object>>>> call, @NonNull Throwable t) {
                if (!isAdded()) return;
                mostrarDialogoSeleccionarPuntoEnMapa(new ArrayList<>(), null, null);
            }
        });
    }

    private void actualizarUiFiltroFecha() {
        if (!isAdded() || getContext() == null || binding == null) return;
        if (filtroFecha != null && !filtroFecha.trim().isEmpty()) {
            binding.chipFiltroFecha.setText(getString(R.string.filter_routes_of_date, filtroFecha));
            binding.chipFiltroFecha.setCloseIconVisible(true);
            binding.chipFiltroFecha.setChipBackgroundColor(
                    android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_light))
            );
            binding.chipFiltroFecha.setChipStrokeColor(
                    android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary))
            );
            binding.chipFiltroFecha.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_dark));
            binding.chipFiltroFecha.setChipIconTint(
                    android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_dark))
            );
        } else {
            binding.chipFiltroFecha.setText(getString(R.string.filter_by_date));
            binding.chipFiltroFecha.setCloseIconVisible(false);
            binding.chipFiltroFecha.setChipBackgroundColor(
                    android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.ecoruta_card_background))
            );
            binding.chipFiltroFecha.setChipStrokeColor(
                    android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.ecoruta_card_border))
            );
            binding.chipFiltroFecha.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
            binding.chipFiltroFecha.setChipIconTint(
                    android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary))
            );
        }
    }

    private void abrirSelectorFecha() {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    filtroFecha = String.format(Locale.getDefault(), "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    actualizarUiFiltroFecha();
                    if (binding.chkRutasHoy.isChecked()) {
                        binding.chkRutasHoy.setChecked(false);
                        filtroVigencia = null;
                    }
                    actualizandoPorSwipe = false;
                    cargarRutas();
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.setButton(DatePickerDialog.BUTTON_NEUTRAL, getString(R.string.btn_all_dates), (d, w) -> {
            filtroFecha = null;
            actualizarUiFiltroFecha();
            actualizandoPorSwipe = false;
            cargarRutas();
        });
        dialog.show();
    }

    private void configurarRecyclerView() {
        rutaAdapter = new RutaAdapter(this::abrirDetalle);
        binding.rvRutas.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRutas.setAdapter(rutaAdapter);
    }

    private void configurarSwipeRefresh() {
        binding.swipeRefresh.setColorSchemeResources(R.color.ecoruta_primary, R.color.amber_700, R.color.red_700);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            actualizandoPorSwipe = true;
            cargarRutas();
        });
        binding.swipeRefresh.setOnChildScrollUpCallback((parent, child) -> binding.rvRutas.canScrollVertically(-1));
    }

    private void configurarViewModel() {
        viewModel = new ViewModelProvider(this).get(RutasViewModel.class);
        viewModel.getUiState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;
            switch (state.getEstado()) {
                case LOADING:
                    mostrarLoading();
                    break;
                case CONTENT:
                    mostrarContent(state.getRutas(), state.isDesdeCache());
                    break;
                case EMPTY:
                    mostrarEmpty();
                    break;
                case ERROR:
                    mostrarError(state.getMensaje());
                    break;
            }
        });
    }

    private void configurarEventos() {
        binding.txtBuscarRuta.setOnEditorActionListener((v, actionId, event) -> {
            boolean esEnter = event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE || esEnter) {
                aplicarBusqueda();
                com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(requireContext(), binding.txtBuscarRuta);
                binding.txtBuscarRuta.clearFocus();
                return true;
            }
            return false;
        });

        binding.chipGroupEstado.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipProgramada) filtroEstado = "Programada";
            else if (id == R.id.chipEnCurso) filtroEstado = "En curso";
            else if (id == R.id.chipFinalizada) filtroEstado = "Finalizada";
            else if (id == R.id.chipObservada) filtroEstado = "Observada";
            else filtroEstado = null;

            actualizandoPorSwipe = false;
            aplicarBusqueda();
        });

        binding.chkRutasHoy.setOnCheckedChangeListener((buttonView, isChecked) -> {
            filtroVigencia = isChecked ? "hoy" : null;
            if (isChecked && filtroFecha != null) {
                filtroFecha = null;
                actualizarUiFiltroFecha();
            }
            actualizandoPorSwipe = false;
            cargarRutas();
        });

        binding.chipFiltroFecha.setOnClickListener(v -> abrirSelectorFecha());

        binding.chipFiltroFecha.setOnCloseIconClickListener(v -> {
            if (filtroFecha != null) {
                filtroFecha = null;
                actualizarUiFiltroFecha();
                actualizandoPorSwipe = false;
                cargarRutas();
            }
        });

        binding.btnReintentar.setOnClickListener(v -> {
            actualizandoPorSwipe = false;
            cargarRutas();
        });
    }

    private void aplicarBusqueda() {
        String txt = binding.txtBuscarRuta.getText() != null ? binding.txtBuscarRuta.getText().toString().trim() : "";
        filtroBusqueda = txt.isEmpty() ? null : txt;
        cargarRutas();
    }

    private void cargarRutas() {
        viewModel.cargarRutas(filtroEstado, filtroFecha, filtroBusqueda, filtroVigencia);
    }

    private void abrirDetalle(Ruta ruta) {
        Bundle bundle = new Bundle();
        bundle.putInt("ruta_id", ruta.getRutaId());
        Navigation.findNavController(requireView())
                .navigate(R.id.action_rutasFragment_to_detalleRutaFragment, bundle);
    }

    private void ocultarEstados() {
        binding.layoutLoading.setVisibility(View.GONE);
        binding.rvRutas.setVisibility(View.GONE);
        binding.layoutEmpty.setVisibility(View.GONE);
        binding.layoutError.setVisibility(View.GONE);
    }

    private void mostrarLoading() {
        ocultarEstados();
        if (actualizandoPorSwipe) {
            binding.rvRutas.setVisibility(View.VISIBLE);
            binding.swipeRefresh.setRefreshing(true);
        } else {
            binding.swipeRefresh.setRefreshing(false);
            binding.layoutLoading.setVisibility(View.VISIBLE);
        }
    }

    private void mostrarContent(List<Ruta> rutas, boolean desdeCache) {
        binding.swipeRefresh.setRefreshing(false);
        actualizandoPorSwipe = false;
        ocultarEstados();
        rutaAdapter.actualizarLista(rutas);
        binding.rvRutas.setVisibility(View.VISIBLE);

        if (desdeCache && getView() != null) {
            Snackbar.make(binding.getRoot(), getString(R.string.banner_offline_mode), Snackbar.LENGTH_LONG).show();
        }
    }

    private void mostrarEmpty() {
        binding.swipeRefresh.setRefreshing(false);
        actualizandoPorSwipe = false;
        ocultarEstados();
        binding.layoutEmpty.setVisibility(View.VISIBLE);
    }

    private void mostrarError(String mensaje) {
        binding.swipeRefresh.setRefreshing(false);
        actualizandoPorSwipe = false;
        ocultarEstados();
        binding.txtError.setText(mensaje);
        binding.layoutError.setVisibility(View.VISIBLE);
    }

    private void configurarFabSegunRol() {
        SessionManager sm = new SessionManager(requireContext());
        String rolRaw = sm.getRol() != null ? sm.getRol().trim() : "";
        boolean esOperario = "Operario".equalsIgnoreCase(rolRaw) || rolRaw.toLowerCase().contains("opera");
        boolean esFiscalizador = "Fiscalizador".equalsIgnoreCase(rolRaw) || rolRaw.toLowerCase().contains("fiscal");
        boolean esSupervisor = !esOperario && !esFiscalizador;
        if (esSupervisor) {
            binding.fabCrearRuta.setVisibility(View.VISIBLE);
            binding.fabCrearRuta.setOnClickListener(v -> abrirDialogoCrearRuta());
        } else {
            binding.fabCrearRuta.setVisibility(View.GONE);
        }
    }

    private void abrirDialogoCrearRuta() {
        Toast.makeText(requireContext(), getString(R.string.msg_loading_catalog_data), Toast.LENGTH_SHORT).show();

        RetrofitClient.createService().listarOperarios().enqueue(new Callback<ApiResponse<List<Usuario>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<Usuario>>> call,
                                   @NonNull Response<ApiResponse<List<Usuario>>> responseOperarios) {
                if (!isAdded() || responseOperarios.body() == null || responseOperarios.body().getData() == null) {
                    Toast.makeText(requireContext(), getString(R.string.msg_load_operators_error), Toast.LENGTH_SHORT).show();
                    return;
                }
                List<Usuario> operarios = responseOperarios.body().getData();
                if (operarios.isEmpty()) {
                    Toast.makeText(requireContext(), getString(R.string.msg_no_operators_registered), Toast.LENGTH_SHORT).show();
                    return;
                }

                RetrofitClient.createService().listarVehiculos().enqueue(new Callback<ApiResponse<List<Vehiculo>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<Vehiculo>>> call2,
                                           @NonNull Response<ApiResponse<List<Vehiculo>>> responseVehiculos) {
                        if (!isAdded() || responseVehiculos.body() == null || responseVehiculos.body().getData() == null) {
                            Toast.makeText(requireContext(), getString(R.string.msg_load_vehicles_error), Toast.LENGTH_SHORT).show();
                            return;
                        }
                        List<Vehiculo> vehiculos = responseVehiculos.body().getData();

                        RetrofitClient.createService().listarPuntosCatalogo().enqueue(new Callback<ApiResponse<List<Map<String, Object>>>>() {
                            @Override
                            public void onResponse(@NonNull Call<ApiResponse<List<Map<String, Object>>>> call3,
                                                   @NonNull Response<ApiResponse<List<Map<String, Object>>>> responsePuntos) {
                                if (!isAdded() || responsePuntos.body() == null || responsePuntos.body().getData() == null) {
                                    Toast.makeText(requireContext(), getString(R.string.msg_load_points_error), Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                List<Map<String, Object>> puntos = responsePuntos.body().getData();
                                mostrarFormularioCrearRuta(operarios, vehiculos, puntos);
                            }

                            @Override
                            public void onFailure(@NonNull Call<ApiResponse<List<Map<String, Object>>>> call3, @NonNull Throwable t) {
                                if (isAdded()) Toast.makeText(requireContext(), getString(R.string.error_network_generic), Toast.LENGTH_SHORT).show();
                            }
                        });
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<Vehiculo>>> call2, @NonNull Throwable t) {
                        if (isAdded()) Toast.makeText(requireContext(), getString(R.string.error_network_generic), Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<Usuario>>> call, @NonNull Throwable t) {
                if (isAdded()) Toast.makeText(requireContext(), getString(R.string.error_network_generic), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void mostrarFormularioCrearRuta(List<Usuario> operarios, List<Vehiculo> vehiculos, List<Map<String, Object>> puntos) {
        final List<Map<String, Object>> puntosDisponiblesCatalogo = new ArrayList<>(puntos);
        final List<Map<String, Object>> puntosRutaSeleccionados = new ArrayList<>();
        // Inicia completamente vacía sin reciclar datos ni puntos previos

        ScrollView scrollView = new ScrollView(requireContext());
        scrollView.setFillViewport(true);
        scrollView.setScrollContainer(true);
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(48, 24, 48, 24);
        scrollView.addView(container);

        int colorTexto = ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary);
        int colorTextoSec = ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary);

        // 1. Código de ruta (inicia vacío)
        TextView lblCodigo = new TextView(requireContext());
        lblCodigo.setText(getString(R.string.route_code_label));
        lblCodigo.setTextSize(13);
        lblCodigo.setTextColor(colorTexto);
        lblCodigo.setTypeface(null, android.graphics.Typeface.BOLD);
        container.addView(lblCodigo);

        EditText edtCodigo = new EditText(requireContext());
        edtCodigo.setHint(getString(R.string.hint_route_code_example));
        edtCodigo.setText("");
        edtCodigo.setTextColor(colorTexto);
        edtCodigo.setHintTextColor(colorTextoSec);
        container.addView(edtCodigo);

        // 2. Fecha Programada (No anterior a hoy)
        TextView lblFecha = new TextView(requireContext());
        lblFecha.setText(getString(R.string.route_date_label));
        lblFecha.setTextSize(13);
        lblFecha.setTextColor(colorTexto);
        lblFecha.setPadding(0, 20, 0, 4);
        lblFecha.setTypeface(null, android.graphics.Typeface.BOLD);
        container.addView(lblFecha);

        final Calendar calSeleccionada = Calendar.getInstance();
        final SimpleDateFormat sdfFecha = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        final String[] fechaRuta = new String[]{sdfFecha.format(calSeleccionada.getTime())};

        MaterialButton btnSeleccionarFecha = new MaterialButton(requireContext());
        btnSeleccionarFecha.setText(getString(R.string.btn_date_tap_to_change, fechaRuta[0]));
        btnSeleccionarFecha.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        btnSeleccionarFecha.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_dark));
        btnSeleccionarFecha.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_light));
        btnSeleccionarFecha.setCornerRadius(16);
        container.addView(btnSeleccionarFecha);

        // 3. Turno de Recolección (Dinámico según fecha y hora actual)
        TextView lblTurno = new TextView(requireContext());
        lblTurno.setText(getString(R.string.route_shift_label));
        lblTurno.setTextSize(13);
        lblTurno.setTextColor(colorTexto);
        lblTurno.setPadding(0, 20, 0, 4);
        lblTurno.setTypeface(null, android.graphics.Typeface.BOLD);
        container.addView(lblTurno);

        TextView lblAvisoTurno = new TextView(requireContext());
        lblAvisoTurno.setTextSize(12);
        lblAvisoTurno.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_progress));
        lblAvisoTurno.setPadding(0, 0, 0, 8);
        lblAvisoTurno.setVisibility(View.GONE);
        container.addView(lblAvisoTurno);

        Spinner spTurno = new Spinner(requireContext());
        container.addView(spTurno);

        final List<String> turnosValidosUi = new ArrayList<>();
        final List<String> turnosValidosApi = new ArrayList<>();

        Runnable actualizarOpcionesTurno = () -> {
            turnosValidosUi.clear();
            turnosValidosApi.clear();
            Calendar hoy = Calendar.getInstance();
            boolean esHoy = calSeleccionada.get(Calendar.YEAR) == hoy.get(Calendar.YEAR)
                    && calSeleccionada.get(Calendar.DAY_OF_YEAR) == hoy.get(Calendar.DAY_OF_YEAR);

            if (!esHoy) {
                turnosValidosUi.add(getString(R.string.shift_option_morning));
                turnosValidosApi.add("Mañana");
                turnosValidosUi.add(getString(R.string.shift_option_afternoon));
                turnosValidosApi.add("Tarde");
                turnosValidosUi.add(getString(R.string.shift_option_night));
                turnosValidosApi.add("Noche");
                lblAvisoTurno.setVisibility(View.GONE);
                spTurno.setEnabled(true);
            } else {
                int hora = hoy.get(Calendar.HOUR_OF_DAY);
                int minuto = hoy.get(Calendar.MINUTE);
                int minutosActuales = hora * 60 + minuto;

                // Horarios: Mañana: 07:00 a 13:00 | Tarde: 13:00 a 18:00 | Noche: 18:00 a 06:00
                if (minutosActuales >= 1080 || minutosActuales < 360) {
                    turnosValidosUi.add(getString(R.string.shift_option_night));
                    turnosValidosApi.add("Noche");
                    lblAvisoTurno.setText(getString(R.string.shift_notice_night_only));
                    lblAvisoTurno.setVisibility(View.VISIBLE);
                    spTurno.setEnabled(true);
                } else if (minutosActuales >= 780) {
                    turnosValidosUi.add(getString(R.string.shift_option_afternoon));
                    turnosValidosApi.add("Tarde");
                    turnosValidosUi.add(getString(R.string.shift_option_night));
                    turnosValidosApi.add("Noche");
                    lblAvisoTurno.setText(getString(R.string.shift_notice_afternoon_night));
                    lblAvisoTurno.setVisibility(View.VISIBLE);
                    spTurno.setEnabled(true);
                } else {
                    turnosValidosUi.add(getString(R.string.shift_option_morning));
                    turnosValidosApi.add("Mañana");
                    turnosValidosUi.add(getString(R.string.shift_option_afternoon));
                    turnosValidosApi.add("Tarde");
                    turnosValidosUi.add(getString(R.string.shift_option_night));
                    turnosValidosApi.add("Noche");
                    lblAvisoTurno.setVisibility(View.GONE);
                    spTurno.setEnabled(true);
                }
            }

            if (turnosValidosUi.isEmpty()) {
                spTurno.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, new String[]{getString(R.string.shift_option_none_today)}));
            } else {
                spTurno.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, turnosValidosUi));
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
                        fechaRuta[0] = sdfFecha.format(calSeleccionada.getTime());
                        btnSeleccionarFecha.setText(getString(R.string.btn_date_tap_to_change, fechaRuta[0]));
                        actualizarOpcionesTurno.run();
                    },
                    calSeleccionada.get(Calendar.YEAR),
                    calSeleccionada.get(Calendar.MONTH),
                    calSeleccionada.get(Calendar.DAY_OF_MONTH)
            );
            dp.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
            dp.show();
        });

        // 3. Operario Asignado (Con selector con teclado)
        final Usuario[] opSelHolder = {null};
        final SelectorBuscadorDialog.SelectorTrigger[] triggerOperario = new SelectorBuscadorDialog.SelectorTrigger[1];
        triggerOperario[0] = SelectorBuscadorDialog.crearTrigger(
                requireContext(),
                "",
                getString(R.string.label_assigned_operator_required),
                getString(R.string.placeholder_search_operator),
                v -> {
                    com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(requireContext(), edtCodigo);
                    edtCodigo.clearFocus();
                    List<OpcionSelector> opciones = new ArrayList<>();
                    for (Usuario u : operarios) {
                        opciones.add(new OpcionSelector(
                                String.valueOf(u.getUsuarioId()),
                                u.getNombre(),
                                u.getCorreo(),
                                Helper.traducirRol(requireContext(), u.getRol() != null ? u.getRol() : "Operario"),
                                "",
                                u
                        ));
                    }
                    SelectorBuscadorDialog.mostrar(
                            requireContext(),
                            getString(R.string.dialog_select_operator_title),
                            getString(R.string.dialog_select_operator_sub),
                            getString(R.string.hint_search_operator),
                            opciones,
                            opcion -> {
                                opSelHolder[0] = (Usuario) opcion.getPayload();
                                if (opSelHolder[0] != null) {
                                    triggerOperario[0].setValor(opSelHolder[0].getNombre() + " (" + opSelHolder[0].getCorreo() + ")");
                                }
                            }
                    );
                }
        );
        container.addView(triggerOperario[0].getView());

        // 4. Vehículo Asignado (Con selector con teclado)
        final Vehiculo[] vehSelHolder = {null};
        final SelectorBuscadorDialog.SelectorTrigger[] triggerVehiculo = new SelectorBuscadorDialog.SelectorTrigger[1];
        triggerVehiculo[0] = SelectorBuscadorDialog.crearTrigger(
                requireContext(),
                "",
                getString(R.string.label_assigned_vehicle_required),
                getString(R.string.placeholder_search_vehicle),
                v -> {
                    com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(requireContext(), edtCodigo);
                    edtCodigo.clearFocus();
                    List<OpcionSelector> opciones = new ArrayList<>();
                    for (Vehiculo veh : vehiculos) {
                        String sub = veh.getTipo() + (veh.getCapacidad() > 0 ? " · " + getString(R.string.label_capacity_ton, String.valueOf(veh.getCapacidad())) : "");
                        opciones.add(new OpcionSelector(
                                String.valueOf(veh.getId()),
                                veh.getPlaca(),
                                sub,
                                veh.getEstado() != null ? veh.getEstado() : getString(R.string.label_operational),
                                "",
                                veh
                        ));
                    }
                    SelectorBuscadorDialog.mostrar(
                            requireContext(),
                            getString(R.string.dialog_select_vehicle_title),
                            getString(R.string.dialog_select_vehicle_sub),
                            getString(R.string.hint_search_vehicle),
                            opciones,
                            opcion -> {
                                vehSelHolder[0] = (Vehiculo) opcion.getPayload();
                                if (vehSelHolder[0] != null) {
                                    triggerVehiculo[0].setValor(vehSelHolder[0].getPlaca() + " · " + vehSelHolder[0].getTipo());
                                }
                            }
                    );
                }
        );
        container.addView(triggerVehiculo[0].getView());

        // =========================================================================
        // SECCIÓN VEHÍCULO: REGISTRAR NUEVO VEHÍCULO SI NO EXISTE
        // =========================================================================
        com.google.android.material.card.MaterialCardView cardNuevoVehiculo = new com.google.android.material.card.MaterialCardView(requireContext());
        cardNuevoVehiculo.setCardBackgroundColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_light));
        cardNuevoVehiculo.setStrokeColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_soft));
        cardNuevoVehiculo.setStrokeWidth(2);
        cardNuevoVehiculo.setRadius(20);
        cardNuevoVehiculo.setCardElevation(0);
        LinearLayout.LayoutParams lpCardVeh = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpCardVeh.topMargin = 10;
        lpCardVeh.bottomMargin = 8;
        cardNuevoVehiculo.setLayoutParams(lpCardVeh);

        LinearLayout innerCardVeh = new LinearLayout(requireContext());
        innerCardVeh.setOrientation(LinearLayout.VERTICAL);
        innerCardVeh.setPadding(24, 16, 24, 16);

        TextView txtTituloCardVeh = new TextView(requireContext());
        txtTituloCardVeh.setText(getString(R.string.card_new_vehicle_title));
        txtTituloCardVeh.setTextSize(13);
        txtTituloCardVeh.setTypeface(null, android.graphics.Typeface.BOLD);
        txtTituloCardVeh.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_dark));
        innerCardVeh.addView(txtTituloCardVeh);

        TextView txtDescCardVeh = new TextView(requireContext());
        txtDescCardVeh.setText(getString(R.string.card_new_vehicle_desc));
        txtDescCardVeh.setTextSize(11);
        txtDescCardVeh.setPadding(0, 4, 0, 10);
        txtDescCardVeh.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
        innerCardVeh.addView(txtDescCardVeh);

        MaterialButton btnCrearVehiculo = new MaterialButton(requireContext());
        btnCrearVehiculo.setText(getString(R.string.btn_new_vehicle));
        btnCrearVehiculo.setTextSize(12);
        btnCrearVehiculo.setBackgroundColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_primary));
        btnCrearVehiculo.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.white));
        btnCrearVehiculo.setCornerRadius(10);
        innerCardVeh.addView(btnCrearVehiculo);

        cardNuevoVehiculo.addView(innerCardVeh);
        container.addView(cardNuevoVehiculo);

        btnCrearVehiculo.setOnClickListener(v -> mostrarDialogoFormularioVehiculo(vehiculos, triggerVehiculo[0], vehSelHolder));

        // =========================================================================
        // SECCIÓN A: AGREGAR PUNTOS EXISTENTES A ESTA RUTA (CON BUSCADOR CON TECLADO)
        // =========================================================================
        TextView lblPuntos = new TextView(requireContext());
        lblPuntos.setText(getString(R.string.route_points_header));
        lblPuntos.setTextSize(13);
        lblPuntos.setTextColor(colorTexto);
        lblPuntos.setPadding(0, 24, 0, 4);
        lblPuntos.setTypeface(null, android.graphics.Typeface.BOLD);
        container.addView(lblPuntos);

        TextView lblPuntosSub = new TextView(requireContext());
        lblPuntosSub.setText(getString(R.string.route_points_touch_hint));
        lblPuntosSub.setTextSize(11);
        lblPuntosSub.setPadding(0, 0, 0, 8);
        lblPuntosSub.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
        container.addView(lblPuntosSub);

        // Contenedor dinámico de la secuencia de puntos de la ruta (inicia vacío)
        LinearLayout layoutPuntosAgregados = new LinearLayout(requireContext());
        layoutPuntosAgregados.setOrientation(LinearLayout.VERTICAL);
        layoutPuntosAgregados.setPadding(0, 4, 0, 8);

        // Botón destacado con icono para abrir el buscador con teclado
        MaterialButton btnBuscarYAñadirPunto = new MaterialButton(requireContext());
        btnBuscarYAñadirPunto.setText(getString(R.string.btn_search_catalog_add));
        btnBuscarYAñadirPunto.setTextSize(13);
        btnBuscarYAñadirPunto.setBackgroundColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_primary));
        btnBuscarYAñadirPunto.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.white));
        btnBuscarYAñadirPunto.setCornerRadius(12);
        LinearLayout.LayoutParams lpBtnAdd = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBtnAdd.topMargin = 6;
        lpBtnAdd.bottomMargin = 14;
        btnBuscarYAñadirPunto.setLayoutParams(lpBtnAdd);
        container.addView(btnBuscarYAñadirPunto);

        container.addView(layoutPuntosAgregados);

        // Actualizar visualización inicial (muestra estado vacío)
        actualizarVistaPuntosRuta(layoutPuntosAgregados, puntosRutaSeleccionados, puntosDisponiblesCatalogo);

        // Listener: Buscar y añadir punto mediante Selector con Teclado
        btnBuscarYAñadirPunto.setOnClickListener(v -> {
            com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(requireContext(), edtCodigo);
            edtCodigo.clearFocus();
            List<OpcionSelector> opcionesPuntos = new ArrayList<>();
            for (Map<String, Object> p : puntosDisponiblesCatalogo) {
                String cod = p.get("codigo") != null ? p.get("codigo").toString().trim() : "";
                String nom = p.get("nombre") != null ? p.get("nombre").toString().trim() : getString(R.string.label_stop_short);
                String dir = p.get("direccion") != null ? p.get("direccion").toString().trim() : "";
                String tipoRes = p.get("tipo_residuo") != null ? p.get("tipo_residuo").toString().trim() : "";
                String titulo = !cod.isEmpty() ? (cod + " · " + nom) : nom;
                String sub = (!dir.isEmpty() ? dir + " · " : "") + (!tipoRes.isEmpty() ? tipoRes : getString(R.string.label_waste_default));
                opcionesPuntos.add(new OpcionSelector(
                        String.valueOf(p.get("id")),
                        titulo,
                        sub,
                        "",
                        "",
                        p
                ));
            }

            SelectorBuscadorDialog.mostrar(
                    requireContext(),
                    getString(R.string.dialog_search_point_title),
                    getString(R.string.dialog_search_point_sub),
                    getString(R.string.hint_search_point),
                    opcionesPuntos,
                    opcion -> {
                        Map<String, Object> puntoSel = (Map<String, Object>) opcion.getPayload();
                        if (puntoSel == null) return;
                        String idSel = String.valueOf(puntoSel.get("id"));

                        for (Map<String, Object> p : puntosRutaSeleccionados) {
                            if (idSel.equals(String.valueOf(p.get("id")))) {
                                Toast.makeText(requireContext(), getString(R.string.error_point_already_in_route), Toast.LENGTH_SHORT).show();
                                return;
                            }
                        }

                        puntosRutaSeleccionados.add(puntoSel);
                        actualizarVistaPuntosRuta(layoutPuntosAgregados, puntosRutaSeleccionados, puntosDisponiblesCatalogo);
                        String codPunto = puntoSel.get("codigo") != null ? puntoSel.get("codigo").toString() : "";
                        Toast.makeText(requireContext(), getString(R.string.msg_point_added_stop_num, codPunto, puntosRutaSeleccionados.size()), Toast.LENGTH_SHORT).show();
                    }
            );
        });

        // =========================================================================
        // SECCIÓN B: SEPARADA PARA REGISTRAR NUEVO PUNTO EN EL MAPA
        // =========================================================================
        com.google.android.material.card.MaterialCardView cardNuevoPunto = new com.google.android.material.card.MaterialCardView(requireContext());
        cardNuevoPunto.setCardBackgroundColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_light));
        cardNuevoPunto.setStrokeColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_soft));
        cardNuevoPunto.setStrokeWidth(2);
        cardNuevoPunto.setRadius(20);
        cardNuevoPunto.setCardElevation(0);
        LinearLayout.LayoutParams lpCard = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpCard.topMargin = 24;
        lpCard.bottomMargin = 8;
        cardNuevoPunto.setLayoutParams(lpCard);

        LinearLayout innerCard = new LinearLayout(requireContext());
        innerCard.setOrientation(LinearLayout.VERTICAL);
        innerCard.setPadding(24, 20, 24, 20);

        TextView txtTituloCard = new TextView(requireContext());
        txtTituloCard.setText(getString(R.string.route_point_not_exists));
        txtTituloCard.setTextSize(13);
        txtTituloCard.setTypeface(null, android.graphics.Typeface.BOLD);
        txtTituloCard.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_primary_dark));
        innerCard.addView(txtTituloCard);

        TextView txtDescCard = new TextView(requireContext());
        txtDescCard.setText(getString(R.string.route_point_not_exists_desc));
        txtDescCard.setTextSize(11);
        txtDescCard.setPadding(0, 4, 0, 14);
        txtDescCard.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
        innerCard.addView(txtDescCard);

        MaterialButton btnCrearEnMapa = new MaterialButton(requireContext());
        btnCrearEnMapa.setText(getString(R.string.btn_register_new_point_map));
        btnCrearEnMapa.setTextSize(12);
        btnCrearEnMapa.setBackgroundColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_accent));
        btnCrearEnMapa.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.white));
        btnCrearEnMapa.setCornerRadius(10);
        innerCard.addView(btnCrearEnMapa);

        cardNuevoPunto.addView(innerCard);
        container.addView(cardNuevoPunto);

        // Listener: Crear punto georreferenciado interactivamente en el mapa
        btnCrearEnMapa.setOnClickListener(v -> mostrarDialogoSeleccionarPuntoEnMapa(
                puntosDisponiblesCatalogo,
                puntosRutaSeleccionados,
                layoutPuntosAgregados
        ));

        android.app.Dialog dialog = com.example.ecoruta.util.DialogKeyboardHelper.crearDialogoFormulario(
                requireContext(),
                getString(R.string.dialog_new_route_title),
                scrollView,
                getString(R.string.btn_create_route),
                getString(R.string.btn_cancel),
                true,
                true,
                (dlg, btnCrear) -> {
                    String codigo = edtCodigo.getText().toString().trim().toUpperCase();
                    if (codigo.isEmpty()) {
                        Toast.makeText(requireContext(), getString(R.string.error_must_input_route_code), Toast.LENGTH_SHORT).show();
                        edtCodigo.requestFocus();
                        return;
                    }

                    if (opSelHolder[0] == null) {
                        Toast.makeText(requireContext(), getString(R.string.error_must_select_operator), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    int idOperario = opSelHolder[0].getUsuarioId();

                    if (vehSelHolder[0] == null) {
                        Toast.makeText(requireContext(), getString(R.string.error_must_select_vehicle), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    int idVehiculo = vehSelHolder[0].getId();

                    if (turnosValidosApi.isEmpty()) {
                        Toast.makeText(requireContext(), getString(R.string.error_no_shifts_today), Toast.LENGTH_LONG).show();
                        return;
                    }

                    int posTurno = spTurno.getSelectedItemPosition();
                    if (posTurno < 0 || posTurno >= turnosValidosApi.size()) {
                        Toast.makeText(requireContext(), getString(R.string.error_select_valid_shift), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    final String turno = turnosValidosApi.get(posTurno);

                    // Validar que la fecha seleccionada no sea anterior a hoy
                    Calendar hoyMin = Calendar.getInstance();
                    hoyMin.set(Calendar.HOUR_OF_DAY, 0);
                    hoyMin.set(Calendar.MINUTE, 0);
                    hoyMin.set(Calendar.SECOND, 0);
                    hoyMin.set(Calendar.MILLISECOND, 0);

                    Calendar fechaVerif = (Calendar) calSeleccionada.clone();
                    fechaVerif.set(Calendar.HOUR_OF_DAY, 0);
                    fechaVerif.set(Calendar.MINUTE, 0);
                    fechaVerif.set(Calendar.SECOND, 0);
                    fechaVerif.set(Calendar.MILLISECOND, 0);

                    if (fechaVerif.before(hoyMin)) {
                        Toast.makeText(requireContext(), getString(R.string.error_date_past), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    List<Integer> puntosSeleccionadosIds = new ArrayList<>();
                    for (Map<String, Object> p : puntosRutaSeleccionados) {
                        if (p.get("id") != null) {
                            try {
                                int pid = Double.valueOf(p.get("id").toString()).intValue();
                                puntosSeleccionadosIds.add(pid);
                            } catch (Exception ignored) {}
                        }
                    }

                    if (puntosSeleccionadosIds.isEmpty()) {
                        Toast.makeText(requireContext(), getString(R.string.error_must_select_at_least_one_point), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(requireContext(), edtCodigo);
                    btnCrear.setEnabled(false);
                    btnCrear.setText(getString(R.string.btn_creating));

                    String fechaElegidaStr = fechaRuta[0];
                    CrearRutaRequest request = new CrearRutaRequest(
                            codigo, fechaElegidaStr, turno, idOperario, idVehiculo, puntosSeleccionadosIds
                    );

                    viewModel.crearRuta(request, new RutasViewModel.OnRutaCreadaListener() {
                        @Override
                        public void onSuccess(Ruta ruta) {
                            if (isAdded()) {
                                dlg.dismiss();
                                Toast.makeText(requireContext(), getString(R.string.msg_route_created_with_points, codigo, puntosSeleccionadosIds.size()), Toast.LENGTH_LONG).show();
                                cargarRutas();
                            }
                        }

                        @Override
                        public void onError(String mensaje) {
                            if (isAdded()) {
                                btnCrear.setEnabled(true);
                                btnCrear.setText(getString(R.string.btn_create_route));
                                new AlertDialog.Builder(requireContext())
                                        .setTitle(getString(R.string.error_create_route_title))
                                        .setMessage(mensaje)
                                        .setPositiveButton(getString(R.string.btn_accept), null)
                                        .show();
                            }
                        }
                    });
                }
        );
        dialog.show();
    }

    private void actualizarAdapterSpinnerPuntos(Spinner sp, List<Map<String, Object>> puntos) {
        List<String> items = new ArrayList<>();
        items.add("-- Seleccione un punto para añadir --");
        for (int i = 0; i < puntos.size(); i++) {
            Map<String, Object> p = puntos.get(i);
            String nombre = p.get("nombre") != null ? p.get("nombre").toString() : "Punto " + (i + 1);
            String dir = p.get("direccion") != null ? " (" + p.get("direccion").toString() + ")" : "";
            items.add((i + 1) + ". " + nombre + dir);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, items);
        sp.setAdapter(adapter);
    }

    private void actualizarVistaPuntosRuta(
            LinearLayout container,
            List<Map<String, Object>> puntosRuta,
            List<Map<String, Object>> catalogo
    ) {
        container.removeAllViews();

        if (puntosRuta.isEmpty()) {
            TextView txtVacio = new TextView(requireContext());
            txtVacio.setText(getString(R.string.route_empty_points_list));
            txtVacio.setTextSize(12);
            txtVacio.setPadding(16, 20, 16, 20);
            txtVacio.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
            container.addView(txtVacio);
            return;
        }

        int total = puntosRuta.size();
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (int i = 0; i < total; i++) {
            final int index = i;
            Map<String, Object> p = puntosRuta.get(i);
            View itemView = inflater.inflate(R.layout.item_punto_crear_ruta, container, false);

            TextView txtNumeroOrden = itemView.findViewById(R.id.txtNumeroOrden);
            TextView txtEtiquetaSecuencia = itemView.findViewById(R.id.txtEtiquetaSecuencia);
            TextView txtNombrePunto = itemView.findViewById(R.id.txtNombrePunto);
            TextView txtDireccionPunto = itemView.findViewById(R.id.txtDireccionPunto);
            MaterialButton btnQuitarPunto = itemView.findViewById(R.id.btnQuitarPunto);

            txtNumeroOrden.setText(String.valueOf(i + 1));
            txtEtiquetaSecuencia.setText(PuntoRutaAdapter.obtenerEtiquetaSecuencia(requireContext(), i + 1, total));

            String nombre = p.get("nombre") != null ? p.get("nombre").toString() : getString(R.string.label_stop_number, i + 1);
            String dir = p.get("direccion") != null ? p.get("direccion").toString() : getString(R.string.label_no_address_registered);
            txtNombrePunto.setText(nombre);
            txtDireccionPunto.setText(dir);

            btnQuitarPunto.setOnClickListener(v -> {
                puntosRuta.remove(index);
                actualizarVistaPuntosRuta(container, puntosRuta, catalogo);
                Toast.makeText(requireContext(), getString(R.string.msg_point_removed), Toast.LENGTH_SHORT).show();
            });

            container.addView(itemView);
        }
    }

    private void mostrarDialogoSeleccionarPuntoEnMapa(
            List<Map<String, Object>> catalogo,
            List<Map<String, Object>> puntosRuta,
            LinearLayout layoutPuntos
    ) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_seleccionar_punto_mapa, null);
        MapView mapView = dialogView.findViewById(R.id.mapViewSeleccion);
        TextView txtCoords = dialogView.findViewById(R.id.txtCoordenadasCalculadas);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarMapa);
        MaterialButton btnConfirmar = dialogView.findViewById(R.id.btnConfirmarUbicacion);

        // Centro inicial de cámara (campus USAT), sin punto seleccionado por defecto
        final LatLng centroInicial = new LatLng(-6.763400, -79.865200);
        final double[] coordenadas = new double[2];
        final boolean[] ubicacionSeleccionada = new boolean[]{false};
        final Marker[] markerSeleccion = new Marker[1];
        txtCoords.setText(getString(R.string.dialog_select_point_map_tap));

        AlertDialog dialogMapa = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(false)
                .create();

        mapView.onCreate(null);
        mapView.onResume();

        mapView.getMapAsync(googleMap -> {
            googleMap.clear();
            googleMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
            googleMap.getUiSettings().setZoomControlsEnabled(true);
            googleMap.getUiSettings().setCompassEnabled(true);

            // Pintar puntos existentes en el catálogo como referencia visual (color azul cielo)
            if (catalogo != null) {
                for (Map<String, Object> p : catalogo) {
                    try {
                        double lat = Double.parseDouble(p.get("latitud").toString());
                        double lon = Double.parseDouble(p.get("longitud").toString());
                        String nom = p.get("nombre") != null ? p.get("nombre").toString() : getString(R.string.map_existing_point_title);
                        googleMap.addMarker(new MarkerOptions()
                                .position(new LatLng(lat, lon))
                                .title(nom)
                                .snippet(getString(R.string.map_existing_point_snippet))
                                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));
                    } catch (Exception ignored) {}
                }
            }

            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(centroInicial, 16f));

            // Tocar cualquier punto del mapa calcula y actualiza latitud y longitud
            googleMap.setOnMapClickListener(latLng -> {
                coordenadas[0] = latLng.latitude;
                coordenadas[1] = latLng.longitude;
                ubicacionSeleccionada[0] = true;
                if (markerSeleccion[0] == null) {
                    markerSeleccion[0] = googleMap.addMarker(new MarkerOptions()
                            .position(latLng)
                            .title(getString(R.string.map_new_location_selected))
                            .draggable(true));
                } else {
                    markerSeleccion[0].setPosition(latLng);
                }
                txtCoords.setText(getString(R.string.map_coords_format, latLng.latitude, latLng.longitude));
            });

            // Arrastrar el marcador también actualiza las coordenadas
            googleMap.setOnMarkerDragListener(new GoogleMap.OnMarkerDragListener() {
                @Override public void onMarkerDragStart(@NonNull Marker m) {}
                @Override public void onMarkerDrag(@NonNull Marker m) {}
                @Override
                public void onMarkerDragEnd(@NonNull Marker m) {
                    coordenadas[0] = m.getPosition().latitude;
                    coordenadas[1] = m.getPosition().longitude;
                    ubicacionSeleccionada[0] = true;
                    txtCoords.setText(getString(R.string.map_coords_format, coordenadas[0], coordenadas[1]));
                }
            });
        });

        dialogMapa.setOnDismissListener(d -> {
            mapView.onPause();
            mapView.onDestroy();
        });

        btnCancelar.setOnClickListener(v -> dialogMapa.dismiss());

        btnConfirmar.setOnClickListener(v -> {
            if (!ubicacionSeleccionada[0]) {
                Toast.makeText(requireContext(), "Debe seleccionar una ubicación en el mapa", Toast.LENGTH_SHORT).show();
                return;
            }
            if (catalogo != null) {
                float[] distancia = new float[1];
                for (Map<String, Object> p : catalogo) {
                    try {
                        double lat = Double.parseDouble(p.get("latitud").toString());
                        double lon = Double.parseDouble(p.get("longitud").toString());
                        android.location.Location.distanceBetween(coordenadas[0], coordenadas[1], lat, lon, distancia);
                        if (distancia[0] < 2f) {
                            Toast.makeText(requireContext(), "Ya existe un punto registrado en esa ubicación", Toast.LENGTH_SHORT).show();
                            return;
                        }
                    } catch (Exception ignored) {}
                }
            }
            dialogMapa.dismiss();
            mostrarDialogoFormularioPunto(
                    coordenadas[0],
                    coordenadas[1],
                    catalogo,
                    puntosRuta,
                    layoutPuntos
            );
        });

        dialogMapa.show();
    }

    private void mostrarDialogoFormularioPunto(
            double latitud,
            double longitud,
            List<Map<String, Object>> catalogo,
            List<Map<String, Object>> puntosRuta,
            LinearLayout layoutPuntos
    ) {
        View formView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_formulario_nuevo_punto, null);
        TextView txtGpsConfirmado = formView.findViewById(R.id.txtGpsConfirmado);
        TextInputEditText edtNombrePunto = formView.findViewById(R.id.edtNombrePunto);
        TextInputEditText edtDireccionPunto = formView.findViewById(R.id.edtDireccionPunto);
        TextInputEditText edtCodigoQrPunto = formView.findViewById(R.id.edtCodigoQrPunto);
        TextInputEditText edtRadioPunto = formView.findViewById(R.id.edtRadioPunto);
        MaterialButton btnCancelar = formView.findViewById(R.id.btnCancelarFormularioPunto);
        MaterialButton btnGuardar = formView.findViewById(R.id.btnGuardarPunto);

        txtGpsConfirmado.setText(getString(R.string.map_coords_dot_format, latitud, longitud));

        // Sugerir código QR único consecutivo basado en el máximo existente
        int maxNum = 0;
        if (catalogo != null) {
            java.util.regex.Pattern p = java.util.regex.Pattern.compile("QR_PUNTO_(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE);
            for (Map<String, Object> pto : catalogo) {
                if (pto != null && pto.get("codigo_qr") != null) {
                    String qrVal = String.valueOf(pto.get("codigo_qr")).trim();
                    java.util.regex.Matcher m = p.matcher(qrVal);
                    if (m.find()) {
                        try {
                            int num = Integer.parseInt(m.group(1));
                            if (num > maxNum) maxNum = num;
                        } catch (NumberFormatException ignored) {}
                    }
                }
            }
        }
        int proxNum = Math.max(maxNum + 1, (catalogo != null ? catalogo.size() : 0) + 1);
        edtCodigoQrPunto.setText(String.format(Locale.ROOT, "QR_PUNTO_%03d", proxNum));

        android.app.Dialog dialogForm = com.example.ecoruta.util.DialogKeyboardHelper.envolverEnDialogoTarjeta(
                requireContext(), formView, false
        );

        btnCancelar.setOnClickListener(v -> dialogForm.dismiss());

        btnGuardar.setOnClickListener(v -> {
            String nombre = edtNombrePunto.getText() != null ? edtNombrePunto.getText().toString().trim() : "";
            String direccion = edtDireccionPunto.getText() != null ? edtDireccionPunto.getText().toString().trim() : "";
            String qr = edtCodigoQrPunto.getText() != null ? edtCodigoQrPunto.getText().toString().trim().toUpperCase() : "";
            String radioStr = edtRadioPunto.getText() != null ? edtRadioPunto.getText().toString().trim() : "50";

            if (nombre.isEmpty()) {
                edtNombrePunto.setError(getString(R.string.error_point_name_required));
                edtNombrePunto.requestFocus();
                return;
            }

            if (direccion.isEmpty()) {
                edtDireccionPunto.setError(getString(R.string.error_point_address_required));
                edtDireccionPunto.requestFocus();
                return;
            }

            if (qr.isEmpty()) {
                edtCodigoQrPunto.setError(getString(R.string.error_point_qr_required));
                edtCodigoQrPunto.requestFocus();
                return;
            }

            if (catalogo != null) {
                for (Map<String, Object> pto : catalogo) {
                    if (pto == null) continue;
                    String nomEx = pto.get("nombre") != null ? pto.get("nombre").toString().trim() : "";
                    if (nomEx.equalsIgnoreCase(nombre)) {
                        edtNombrePunto.setError("Ya existe un punto con este nombre");
                        edtNombrePunto.requestFocus();
                        return;
                    }
                    String qrEx = pto.get("codigo_qr") != null ? pto.get("codigo_qr").toString().trim() : "";
                    if (qrEx.equalsIgnoreCase(qr)) {
                        edtCodigoQrPunto.setError("Ya existe un punto con este código QR");
                        edtCodigoQrPunto.requestFocus();
                        return;
                    }
                }
            }

            int radio = 50;
            try {
                radio = Integer.parseInt(radioStr);
                if (radio <= 0) radio = 50;
            } catch (Exception ignored) {
                radio = 50;
            }

            btnGuardar.setEnabled(false);
            Toast.makeText(requireContext(), getString(R.string.point_saving_msg), Toast.LENGTH_SHORT).show();

            CrearPuntoRequest request = new CrearPuntoRequest(qr, nombre, direccion, latitud, longitud, radio);
            RetrofitClient.createService().crearPunto(request).enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                       @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                    if (!isAdded()) return;

                    if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                        Map<String, Object> nuevoPunto = response.body().getData();
                        if (nuevoPunto == null) {
                            nuevoPunto = new java.util.HashMap<>();
                            nuevoPunto.put("codigo_qr", qr);
                            nuevoPunto.put("nombre", nombre);
                            nuevoPunto.put("direccion", direccion);
                            nuevoPunto.put("latitud", latitud);
                            nuevoPunto.put("longitud", longitud);
                            nuevoPunto.put("radio_validacion", 50);
                        }

                        // Agregar al catálogo disponible y (si proviene de Nueva Ruta) a la secuencia en curso
                        if (catalogo != null) {
                            catalogo.add(nuevoPunto);
                        }
                        if (puntosRuta != null && layoutPuntos != null) {
                            puntosRuta.add(nuevoPunto);
                            actualizarVistaPuntosRuta(layoutPuntos, puntosRuta, catalogo);
                        }

                        // Descargar automáticamente el código QR del punto recién creado en Descargas
                        String codigoQrFinal = nuevoPunto.get("codigo_qr") != null
                                ? String.valueOf(nuevoPunto.get("codigo_qr")).trim()
                                : qr;
                        com.example.ecoruta.util.QrUtils.descargarQrEnDescargas(
                                requireContext(),
                                codigoQrFinal,
                                nombre,
                                direccion
                        );

                        String msgExito = (puntosRuta != null && layoutPuntos != null)
                                ? getString(R.string.msg_point_created_and_added, nombre)
                                : getString(R.string.point_saved_success, nombre);
                        Toast.makeText(requireContext(), msgExito, Toast.LENGTH_LONG).show();
                        dialogForm.dismiss();
                    } else {
                        btnGuardar.setEnabled(true);
                        String err = Helper.extraerMensajeError(response, getString(R.string.error_create_point_generic));
                        Toast.makeText(requireContext(), err, Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                    if (isAdded()) {
                        btnGuardar.setEnabled(true);
                        Toast.makeText(requireContext(), Helper.describirErrorRed(t), Toast.LENGTH_LONG).show();
                    }
                }
            });
        });

        dialogForm.show();
    }

    private void actualizarAdapterSpinnerVehiculos(Spinner sp, List<Vehiculo> vehiculos) {
        String[] nombresVeh = new String[vehiculos.size() + 1];
        nombresVeh[0] = "-- " + getString(R.string.dialog_select_vehicle_title) + " --";
        for (int i = 0; i < vehiculos.size(); i++) {
            nombresVeh[i + 1] = vehiculos.get(i).getPlaca() + " (" + vehiculos.get(i).getTipo() + ")";
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, nombresVeh);
        sp.setAdapter(adapter);
    }

    private void mostrarDialogoFormularioVehiculo(
            @Nullable List<Vehiculo> vehiculosCatalogo,
            @Nullable SelectorBuscadorDialog.SelectorTrigger triggerVehiculo,
            @Nullable Vehiculo[] vehSelHolder
    ) {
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
                            if (triggerVehiculo != null) {
                                triggerVehiculo.setValor(nuevoVehiculo.getPlaca() + " · " + nuevoVehiculo.getTipo());
                            }
                            Toast.makeText(requireContext(), getString(R.string.msg_vehicle_registered_selected, placa), Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(requireContext(), getString(R.string.vehicle_registered_success, placa), Toast.LENGTH_LONG).show();
                        }

                        dialogForm.dismiss();
                    } else {
                        btnGuardar.setEnabled(true);
                        String err = Helper.extraerMensajeError(response, getString(R.string.error_register_vehicle_generic));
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

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
