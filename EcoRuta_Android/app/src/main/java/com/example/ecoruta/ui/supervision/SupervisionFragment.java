package com.example.ecoruta.ui.supervision;

import android.app.DatePickerDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.ecoruta.R;
import com.example.ecoruta.data.model.ResumenSupervision;
import com.example.ecoruta.databinding.FragmentSupervisionBinding;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.Helper;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class SupervisionFragment extends Fragment {

    private FragmentSupervisionBinding binding;
    private SupervisionViewModel viewModel;
    private String fechaSeleccionada;

    private List<ResumenSupervision.IncidenciaReciente> todasIncidencias = new ArrayList<>();
    private String filtroTexto = "";
    private String filtroEstado = "Todos";
    private String filtroTipo = "Todos los tipos";

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSupervisionBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        fechaSeleccionada = Helper.fechaActualIso();
        binding.txtFechaResumen.setText(getString(R.string.prefix_summary_date, fechaSeleccionada));

        viewModel = new ViewModelProvider(this).get(SupervisionViewModel.class);
        viewModel.getLoading().observe(getViewLifecycleOwner(), cargando -> {
            binding.progressSupervision.setVisibility(Boolean.TRUE.equals(cargando) ? View.VISIBLE : View.GONE);
        });

        viewModel.getError().observe(getViewLifecycleOwner(), err -> {
            if (err != null) {
                binding.txtErrorSupervision.setVisibility(View.VISIBLE);
                binding.txtErrorSupervision.setText(err);
            } else {
                binding.txtErrorSupervision.setVisibility(View.GONE);
            }
        });

        viewModel.getResumen().observe(getViewLifecycleOwner(), this::mostrarResumen);

        binding.btnCambiarFechaSup.setOnClickListener(v -> abrirSelectorFecha());

        configurarBuscadorYFiltros();

        viewModel.cargarResumen(fechaSeleccionada);
    }

    private void configurarBuscadorYFiltros() {
        binding.etBuscarHistorial.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filtroTexto = s != null ? s.toString().trim().toLowerCase(Locale.getDefault()) : "";
                aplicarFiltrosYRenderizarHistorial();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.etBuscarHistorial.setOnEditorActionListener((v, actionId, event) -> {
            boolean esEnter = event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || esEnter) {
                aplicarFiltrosYRenderizarHistorial();
                com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(requireContext(), binding.etBuscarHistorial);
                binding.etBuscarHistorial.clearFocus();
                return true;
            }
            return false;
        });

        binding.chipGroupFiltroEstado.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipEstadoRegistrada) {
                filtroEstado = "Registrada";
            } else if (id == R.id.chipEstadoRevisada) {
                filtroEstado = "Revisada";
            } else if (id == R.id.chipEstadoResuelta) {
                filtroEstado = "Resuelta";
            } else {
                filtroEstado = "Todos";
            }
            aplicarFiltrosYRenderizarHistorial();
        });

        binding.chipGroupFiltroTipo.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipTipoAcceso) {
                filtroTipo = "Acceso bloqueado";
            } else if (id == R.id.chipTipoContenedor) {
                filtroTipo = "Contenedor dañado";
            } else if (id == R.id.chipTipoVehiculo) {
                filtroTipo = "Vehículo";
            } else if (id == R.id.chipTipoOtro) {
                filtroTipo = "Otro";
            } else {
                filtroTipo = "Todos los tipos";
            }
            aplicarFiltrosYRenderizarHistorial();
        });
    }

    private void abrirSelectorFecha() {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    fechaSeleccionada = String.format(Locale.getDefault(), "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    binding.txtFechaResumen.setText(getString(R.string.prefix_summary_date, fechaSeleccionada));
                    viewModel.cargarResumen(fechaSeleccionada);
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void mostrarResumen(ResumenSupervision res) {
        if (res == null || binding == null) return;

        if (res.getRutas() != null) {
            binding.txtKpiRutasTotal.setText(getString(R.string.supervision_kpi_routes_format, res.getRutas().totalRutas));
            binding.txtKpiRutasDesglose.setText(getString(R.string.supervision_kpi_routes_breakdown,
                    res.getRutas().rutasProgramadas,
                    res.getRutas().rutasEnCurso,
                    res.getRutas().rutasFinalizadas,
                    res.getRutas().rutasObservadas));
        }

        if (res.getPuntos() != null) {
            binding.txtKpiAvance.setText(String.format(Locale.getDefault(), "%.1f%%", res.getPuntos().porcentajeAvanceGlobal));
            binding.txtKpiPuntosDesglose.setText(getString(R.string.supervision_kpi_points_breakdown,
                    res.getPuntos().puntosAtendidos,
                    res.getPuntos().puntosPendientes,
                    res.getPuntos().puntosConIncidencia));
        }

        if (res.getIncidencias() != null) {
            binding.txtKpiIncidenciasTotal.setText(getString(R.string.supervision_kpi_incidences_format, res.getIncidencias().totalIncidencias));
            binding.txtKpiIncidenciasDesglose.setText(getString(R.string.supervision_kpi_incidences_breakdown,
                    res.getIncidencias().incidenciasRegistradas,
                    res.getIncidencias().incidenciasRevisadas,
                    res.getIncidencias().incidenciasResueltas));
        }

        this.todasIncidencias = res.getIncidenciasRecientes() != null
                ? new ArrayList<>(res.getIncidenciasRecientes())
                : new ArrayList<>();

        // 1. Incidencias recientes (TOPE MÁXIMO DE 3)
        binding.layoutIncidenciasRecientes.removeAllViews();
        int topeRecientes = Math.min(3, todasIncidencias.size());
        if (topeRecientes == 0) {
            TextView tv = new TextView(requireContext());
            tv.setText(getString(R.string.no_recent_incidences));
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
            binding.layoutIncidenciasRecientes.addView(tv);
        } else {
            for (int i = 0; i < topeRecientes; i++) {
                ResumenSupervision.IncidenciaReciente inc = todasIncidencias.get(i);
                View card = crearTarjetaIncidencia(inc);
                binding.layoutIncidenciasRecientes.addView(card);
            }
        }

        // 2. Historial de incidencias con búsqueda y filtros
        aplicarFiltrosYRenderizarHistorial();
    }

    private void aplicarFiltrosYRenderizarHistorial() {
        if (binding == null || getContext() == null) return;
        binding.layoutHistorialIncidencias.removeAllViews();

        List<ResumenSupervision.IncidenciaReciente> filtradas = new ArrayList<>();
        for (ResumenSupervision.IncidenciaReciente inc : todasIncidencias) {
            // Filtro por Estado
            if (!"Todos".equalsIgnoreCase(filtroEstado)) {
                if (inc.estado == null || !inc.estado.equalsIgnoreCase(filtroEstado)) {
                    continue;
                }
            }
            // Filtro por Tipo
            if (!"Todos los tipos".equalsIgnoreCase(filtroTipo)) {
                if (inc.tipo == null || !inc.tipo.equalsIgnoreCase(filtroTipo)) {
                    continue;
                }
            }
            // Búsqueda por texto (punto, ruta, operario, descripción, tipo)
            if (!filtroTexto.isEmpty()) {
                String punto = inc.nombrePunto != null ? inc.nombrePunto.toLowerCase(Locale.getDefault()) : "";
                String ruta = inc.codigoRuta != null ? inc.codigoRuta.toLowerCase(Locale.getDefault()) : "";
                String operario = inc.nombreOperario != null ? inc.nombreOperario.toLowerCase(Locale.getDefault()) : "";
                String desc = inc.descripcion != null ? inc.descripcion.toLowerCase(Locale.getDefault()) : "";
                String tipo = inc.tipo != null ? inc.tipo.toLowerCase(Locale.getDefault()) : "";

                if (!punto.contains(filtroTexto)
                        && !ruta.contains(filtroTexto)
                        && !operario.contains(filtroTexto)
                        && !desc.contains(filtroTexto)
                        && !tipo.contains(filtroTexto)) {
                    continue;
                }
            }
            filtradas.add(inc);
        }

        binding.txtTituloHistorialIncidencias.setText(getString(R.string.supervision_incidences_history_title) + " (" + filtradas.size() + ")");

        if (filtradas.isEmpty()) {
            binding.txtSinResultadosHistorial.setVisibility(View.VISIBLE);
        } else {
            binding.txtSinResultadosHistorial.setVisibility(View.GONE);
            for (ResumenSupervision.IncidenciaReciente inc : filtradas) {
                View card = crearTarjetaIncidencia(inc);
                binding.layoutHistorialIncidencias.addView(card);
            }
        }
    }

    private View crearTarjetaIncidencia(ResumenSupervision.IncidenciaReciente inc) {
        MaterialCardView card = new MaterialCardView(requireContext());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, 12);
        card.setLayoutParams(params);
        card.setRadius(16f);
        card.setStrokeWidth(2);
        card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_card_border));
        card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_card_background));

        LinearLayout inner = new LinearLayout(requireContext());
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(24, 20, 24, 20);

        // Fila superior: Tipo + Badge Estado
        LinearLayout filaHeader = new LinearLayout(requireContext());
        filaHeader.setOrientation(LinearLayout.HORIZONTAL);
        filaHeader.setGravity(Gravity.CENTER_VERTICAL);

        TextView tTipo = new TextView(requireContext());
        tTipo.setText(inc.tipo != null ? Helper.traducirTipoIncidencia(requireContext(), inc.tipo) : getString(R.string.btn_incidencia));
        tTipo.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
        tTipo.setTextSize(15f);
        tTipo.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams pTipo = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tTipo.setLayoutParams(pTipo);

        TextView badgeEstado = new TextView(requireContext());
        String estado = inc.estado != null ? inc.estado : "Registrada";
        badgeEstado.setText(" " + Helper.traducirEstadoIncidencia(requireContext(), estado) + " ");
        badgeEstado.setTextSize(11f);
        badgeEstado.setTypeface(null, Typeface.BOLD);
        badgeEstado.setPadding(16, 4, 16, 4);

        int colorTextoBadge;
        int colorBgBadge;
        if ("Resuelta".equalsIgnoreCase(estado)) {
            colorTextoBadge = ContextCompat.getColor(requireContext(), R.color.ecoruta_available);
            colorBgBadge = ContextCompat.getColor(requireContext(), R.color.ecoruta_available_bg);
        } else if ("Revisada".equalsIgnoreCase(estado)) {
            colorTextoBadge = ContextCompat.getColor(requireContext(), R.color.ecoruta_progress);
            colorBgBadge = ContextCompat.getColor(requireContext(), R.color.ecoruta_progress_bg);
        } else {
            colorTextoBadge = ContextCompat.getColor(requireContext(), R.color.ecoruta_danger);
            colorBgBadge = ContextCompat.getColor(requireContext(), R.color.ecoruta_danger_bg);
        }
        badgeEstado.setTextColor(colorTextoBadge);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorBgBadge);
        gd.setCornerRadius(14f);
        badgeEstado.setBackground(gd);

        filaHeader.addView(tTipo);
        filaHeader.addView(badgeEstado);

        // Subtítulo con metadata (Ruta · Parada · Operario · Fecha)
        TextView tMeta = new TextView(requireContext());
        String fecha = inc.fechaRegistro != null ? inc.fechaRegistro : "";
        tMeta.setText((inc.codigoRuta != null ? inc.codigoRuta : getString(R.string.label_route_short))
                + " · " + (inc.nombrePunto != null ? inc.nombrePunto : getString(R.string.label_stop_short))
                + " (" + (inc.nombreOperario != null ? inc.nombreOperario : getString(R.string.role_operator)) + ")"
                + (fecha.isEmpty() ? "" : " · " + fecha));
        tMeta.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));
        tMeta.setTextSize(12f);
        tMeta.setPadding(0, 6, 0, 4);

        // Descripción de la incidencia
        TextView tDesc = new TextView(requireContext());
        tDesc.setText(inc.descripcion != null ? inc.descripcion : getString(R.string.label_no_extra_desc));
        tDesc.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
        tDesc.setTextSize(13f);

        inner.addView(filaHeader);
        inner.addView(tMeta);
        inner.addView(tDesc);
        card.addView(inner);

        card.setOnClickListener(v -> {
            Bundle b = new Bundle();
            b.putInt("ruta_id", inc.idRuta);
            Navigation.findNavController(requireView())
                    .navigate(R.id.action_supervisionFragment_to_detalleRutaFragment, b);
        });

        return card;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
