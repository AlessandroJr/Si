package com.example.ecoruta.ui.usuarios;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.ecoruta.R;
import com.example.ecoruta.adapter.UsuarioGestionAdapter;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.dto.request.CrearUsuarioRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.databinding.DialogCrearUsuarioBinding;
import com.example.ecoruta.databinding.FragmentGestionUsuariosBinding;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.util.NetworkUtils;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class GestionUsuariosFragment extends Fragment implements UsuarioGestionAdapter.OnUsuarioActionListener {

    private FragmentGestionUsuariosBinding binding;
    private SessionManager sessionManager;
    private UsuarioGestionAdapter adapter;

    private static final String[] ROLES_DISPONIBLES = new String[]{"Operario", "Fiscalizador", "Supervisor"};

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentGestionUsuariosBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        sessionManager = new SessionManager(requireContext());

        // Verificación estricta de rol: exclusivo para Supervisor
        if (!"Supervisor".equalsIgnoreCase(sessionManager.getRol())) {
            Toast.makeText(requireContext(), getString(R.string.msg_supervisor_only_access), Toast.LENGTH_LONG).show();
            Navigation.findNavController(view).popBackStack();
            return;
        }

        configurarRecyclerView();
        configurarFiltros();
        configurarSwipeRefresh();

        binding.fabNuevoUsuario.setOnClickListener(v -> mostrarDialogoCrearUsuario());

        cargarUsuarios();
    }

    private void configurarRecyclerView() {
        adapter = new UsuarioGestionAdapter(this);
        binding.rvUsuarios.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvUsuarios.setAdapter(adapter);

        binding.rvUsuarios.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull androidx.recyclerview.widget.RecyclerView recyclerView, int dx, int dy) {
                if (dy > 0 && binding.fabNuevoUsuario.isExtended()) {
                    binding.fabNuevoUsuario.shrink();
                } else if (dy < 0 && !binding.fabNuevoUsuario.isExtended()) {
                    binding.fabNuevoUsuario.extend();
                }
            }
        });
    }

    private void configurarFiltros() {
        // Búsqueda en tiempo real por texto
        binding.etBuscarUsuario.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                aplicarFiltros();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.etBuscarUsuario.setOnEditorActionListener((v, actionId, event) -> {
            boolean esEnter = event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || esEnter) {
                aplicarFiltros();
                com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(requireContext(), binding.etBuscarUsuario);
                binding.etBuscarUsuario.clearFocus();
                return true;
            }
            return false;
        });

        // Filtro por Rol
        binding.chipGroupRol.setOnCheckedStateChangeListener((group, checkedIds) -> aplicarFiltros());

        // Filtro por Estado
        binding.chipGroupEstado.setOnCheckedStateChangeListener((group, checkedIds) -> aplicarFiltros());
    }

    private void aplicarFiltros() {
        String query = binding.etBuscarUsuario.getText() != null
                ? binding.etBuscarUsuario.getText().toString().trim()
                : "";

        String rol = "Todos";
        int rolId = binding.chipGroupRol.getCheckedChipId();
        if (rolId == R.id.chipRolOperarios) {
            rol = "Operario";
        } else if (rolId == R.id.chipRolSupervisores) {
            rol = "Supervisor";
        } else if (rolId == R.id.chipRolFiscalizadores) {
            rol = "Fiscalizador";
        }

        String estado = "Todos";
        int estadoId = binding.chipGroupEstado.getCheckedChipId();
        if (estadoId == R.id.chipEstadoActivos) {
            estado = "Activos";
        } else if (estadoId == R.id.chipEstadoInactivos) {
            estado = "Inactivos";
        }

        adapter.filtrar(query, rol, estado);
        actualizarResumen();
    }

    private void configurarSwipeRefresh() {
        binding.swipeRefreshUsuarios.setColorSchemeResources(R.color.ecoruta_primary, R.color.ecoruta_primary_dark);
        binding.swipeRefreshUsuarios.setOnRefreshListener(this::cargarUsuarios);
    }

    private void cargarUsuarios() {
        if (!NetworkUtils.hayConexionInternet(requireContext())) {
            binding.swipeRefreshUsuarios.setRefreshing(false);
            mostrarErrorSnackbar("Sin conexión a internet para sincronizar usuarios");
            return;
        }

        binding.progressBarUsuarios.setVisibility(View.VISIBLE);

        RetrofitClient.createService().listarTodosUsuarios(null, null)
                .enqueue(new Callback<ApiResponse<List<Usuario>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<Usuario>>> call,
                                           @NonNull Response<ApiResponse<List<Usuario>>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.progressBarUsuarios.setVisibility(View.GONE);
                        binding.swipeRefreshUsuarios.setRefreshing(false);

                        if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                            List<Usuario> lista = response.body().getData();
                            adapter.setUsuarios(lista != null ? lista : new ArrayList<>());
                            aplicarFiltros();
                        } else {
                            mostrarErrorSnackbar(Helper.extraerMensajeError(response, "Error al cargar usuarios"));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<Usuario>>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        binding.progressBarUsuarios.setVisibility(View.GONE);
                        binding.swipeRefreshUsuarios.setRefreshing(false);
                        mostrarErrorSnackbar(Helper.describirErrorRed(t));
                    }
                });
    }

    private void actualizarResumen() {
        if (binding == null) return;
        int totalOriginal = adapter.getTotalUsuarios();
        int activosOriginal = adapter.getActivosCount();
        int inactivosOriginal = adapter.getInactivosCount();
        int mostrados = adapter.getItemCount();

        String resumen = String.format("%d usuario(s) registrados (%d activos, %d inactivos)",
                totalOriginal, activosOriginal, inactivosOriginal);
        if (mostrados != totalOriginal) {
            resumen += String.format(" · Mostrando %d filtrado(s)", mostrados);
        }
        binding.txtResumenUsuarios.setText(resumen);

        binding.layoutSinUsuarios.setVisibility(mostrados == 0 ? View.VISIBLE : View.GONE);
    }

    private String mapearRolApiDesdeTexto(String rolTexto) {
        if (rolTexto == null) return "Operario";
        if (rolTexto.equalsIgnoreCase(getString(R.string.role_supervisor)) || rolTexto.equalsIgnoreCase("Supervisor")) {
            return "Supervisor";
        }
        if (rolTexto.equalsIgnoreCase(getString(R.string.role_inspector)) || rolTexto.equalsIgnoreCase("Fiscalizador")) {
            return "Fiscalizador";
        }
        return "Operario";
    }

    private Dialog crearDialogoAdaptableTeclado(Context context, View rootView) {
        return com.example.ecoruta.util.DialogKeyboardHelper.crearDialogoConRoot(
                context, rootView, true, 20, 12, 24
        );
    }

    private void ocultarTeclado(Context context, View view) {
        com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(context, view);
    }

    private void mostrarDialogoCrearUsuario() {
        Context context = requireContext();
        DialogCrearUsuarioBinding dialogBinding = DialogCrearUsuarioBinding.inflate(getLayoutInflater());

        String[] rolesUi = new String[]{
                getString(R.string.role_operator),
                getString(R.string.role_supervisor),
                getString(R.string.role_inspector)
        };
        ArrayAdapter<String> rolAdapter = new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, rolesUi);
        dialogBinding.actvNuevoRol.setAdapter(rolAdapter);
        dialogBinding.actvNuevoRol.setText(getString(R.string.role_operator), false);
        dialogBinding.actvNuevoRol.setOnClickListener(v -> ocultarTeclado(context, v));

        Dialog dialog = crearDialogoAdaptableTeclado(context, dialogBinding.getRoot());

        dialogBinding.btnCancelarCrearUsuario.setOnClickListener(v -> dialog.dismiss());
        dialogBinding.btnGuardarCrearUsuario.setOnClickListener(v -> {
            String nombre = dialogBinding.etNuevoNombre.getText() != null
                    ? dialogBinding.etNuevoNombre.getText().toString().trim() : "";
            String correo = dialogBinding.etNuevoCorreo.getText() != null
                    ? dialogBinding.etNuevoCorreo.getText().toString().trim() : "";
            String password = dialogBinding.etNuevoPassword.getText() != null
                    ? dialogBinding.etNuevoPassword.getText().toString().trim() : "";
            String rolTexto = dialogBinding.actvNuevoRol.getText() != null
                    ? dialogBinding.actvNuevoRol.getText().toString().trim() : "";
            String rol = mapearRolApiDesdeTexto(rolTexto);

            if (nombre.isEmpty()) {
                Toast.makeText(context, getString(R.string.error_name_required), Toast.LENGTH_SHORT).show();
                return;
            }
            if (correo.isEmpty() || !correo.contains("@")) {
                Toast.makeText(context, getString(R.string.error_valid_email_required), Toast.LENGTH_SHORT).show();
                return;
            }
            if (password.length() < 6) {
                Toast.makeText(context, getString(R.string.error_password_min_length), Toast.LENGTH_SHORT).show();
                return;
            }

            ocultarTeclado(context, dialogBinding.getRoot());
            dialog.dismiss();
            ejecutarCrearUsuario(new CrearUsuarioRequest(nombre, correo, password, rol));
        });

        dialog.show();
    }

    private void ejecutarCrearUsuario(CrearUsuarioRequest request) {
        binding.progressBarUsuarios.setVisibility(View.VISIBLE);
        RetrofitClient.createService().crearUsuario(request)
                .enqueue(new Callback<ApiResponse<Usuario>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Usuario>> call,
                                           @NonNull Response<ApiResponse<Usuario>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.progressBarUsuarios.setVisibility(View.GONE);

                        if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                            Toast.makeText(requireContext(), getString(R.string.msg_usuario_creado_exito), Toast.LENGTH_SHORT).show();
                            cargarUsuarios();
                        } else {
                            mostrarErrorSnackbar(Helper.extraerMensajeError(response, "Error al crear usuario"));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Usuario>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        binding.progressBarUsuarios.setVisibility(View.GONE);
                        mostrarErrorSnackbar(Helper.describirErrorRed(t));
                    }
                });
    }

    private void mostrarErrorSnackbar(String mensaje) {
        if (binding == null) return;
        Snackbar snackbar = Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG);
        snackbar.setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
        snackbar.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
        snackbar.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
