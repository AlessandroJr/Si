package com.example.ecoruta.ui.perfil;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.content.res.Configuration;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.fragment.app.Fragment;

import com.example.ecoruta.LoginActivity;
import com.example.ecoruta.R;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.RutaRepository;
import com.example.ecoruta.databinding.FragmentPerfilBinding;
import com.example.ecoruta.sharedpreferences.SessionManager;

import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PerfilFragment extends Fragment {

    private FragmentPerfilBinding binding;
    private SessionManager sessionManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean fotoRemotaCargada = false;
    private boolean actualizandoSwitchTema = false;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentPerfilBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        sessionManager = new SessionManager(requireContext());
        mostrarDatosLocales();
        mostrarFotoPerfil();
        cargarPerfilRemoto();

        binding.btnCerrarSesion.setOnClickListener(v -> cerrarSesion());

        // Configuración interactiva de Modo Oscuro (sincronizado con el sistema y sin restauración de estado obsoleto)
        sincronizarSwitchModoOscuro();
        binding.switchModoOscuro.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (actualizandoSwitchTema || !isAdded()) return;
            boolean activoActual = com.example.ecoruta.util.ThemeHelper.esModoOscuroActivo(requireContext());
            if (isChecked == activoActual) return;
            com.example.ecoruta.util.ThemeHelper.cambiarModoOscuroManual(requireContext(), isChecked);
        });

        // Configuración interactiva de Idioma (Español, English, Português)
        configurarSelectorIdioma();
    }

    @Override
    public void onResume() {
        super.onResume();
        sincronizarSwitchModoOscuro();
    }

    private void sincronizarSwitchModoOscuro() {
        if (binding == null || !isAdded()) return;
        boolean modoOscuroActivo = com.example.ecoruta.util.ThemeHelper.esModoOscuroActivo(requireContext());
        actualizandoSwitchTema = true;
        binding.switchModoOscuro.setChecked(modoOscuroActivo);
        actualizandoSwitchTema = false;
    }

    private void configurarSelectorIdioma() {
        if (binding == null) return;
        String idiomaPreferido = sessionManager != null ? sessionManager.getIdiomaPreferido() : "";
        if ("native".equalsIgnoreCase(idiomaPreferido)) {
            binding.chipIdiomaNativo.setChecked(true);
        } else {
            String idiomaActual = AppCompatDelegate.getApplicationLocales().toLanguageTags();
            if (idiomaActual == null || idiomaActual.isEmpty()) {
                java.util.Locale current = java.util.Locale.getDefault();
                idiomaActual = current != null ? current.getLanguage() : "es";
            }

            if (idiomaActual.startsWith("en")) {
                binding.chipIdiomaEn.setChecked(true);
            } else if (idiomaActual.startsWith("pt")) {
                binding.chipIdiomaPt.setChecked(true);
            } else {
                binding.chipIdiomaEs.setChecked(true);
            }
        }

        binding.chipGroupIdioma.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            String nuevoTag = "es";
            if (id == R.id.chipIdiomaEn) {
                nuevoTag = "en";
                if (sessionManager != null) sessionManager.setIdiomaPreferido("en");
            } else if (id == R.id.chipIdiomaPt) {
                nuevoTag = "pt";
                if (sessionManager != null) sessionManager.setIdiomaPreferido("pt");
            } else if (id == R.id.chipIdiomaEs) {
                nuevoTag = "es";
                if (sessionManager != null) sessionManager.setIdiomaPreferido("es");
            } else if (id == R.id.chipIdiomaNativo) {
                if (sessionManager != null) sessionManager.setIdiomaPreferido("native");
                java.util.Locale systemLocale = com.example.ecoruta.util.Helper.obtenerLocaleNativoSistema(requireContext());
                String sysLang = systemLocale != null ? systemLocale.getLanguage().toLowerCase(java.util.Locale.ROOT) : "es";
                if (sysLang.startsWith("en")) {
                    nuevoTag = "en";
                } else if (sysLang.startsWith("pt")) {
                    nuevoTag = "pt";
                } else {
                    nuevoTag = "es";
                }
                String nombreIdioma = nuevoTag.equals("en") ? "English" : nuevoTag.equals("pt") ? "Português" : "Español";
                Toast.makeText(requireContext(), getString(R.string.profile_native_lang_detected, nombreIdioma), Toast.LENGTH_SHORT).show();

                if (sysLang.startsWith("en") || sysLang.startsWith("pt") || sysLang.startsWith("es")) {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList());
                    return;
                }
            }
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(nuevoTag));
        });
    }

    private void mostrarDatosLocales() {
        String nombre = sessionManager.getNombre();
        binding.txtNombreCompleto.setText(nombre != null && !nombre.isEmpty() ? nombre : getString(R.string.profile_full_name_default));
        binding.chipPerfilRol.setText(com.example.ecoruta.util.Helper.traducirRol(requireContext(), sessionManager.getRol()));
        binding.txtEmail.setText(sessionManager.getCorreo());
        binding.txtEstado.setText(getString(R.string.state_active));

        if (nombre != null && !nombre.isEmpty()) {
            String[] partes = nombre.split(" ", 2);
            binding.txtNombres.setText(partes[0]);
            binding.txtApellidos.setText(partes.length > 1 ? partes[1] : "");
        }

        asignarAvatarPorRol(sessionManager.getRol());
    }

    private void asignarAvatarPorRol(String rol) {
        if (binding == null) return;
        int avatarResId = R.drawable.ic_avatar_default;
        if ("Operario".equalsIgnoreCase(rol)) {
            avatarResId = R.drawable.ic_avatar_operario;
        } else if ("Supervisor".equalsIgnoreCase(rol)) {
            avatarResId = R.drawable.ic_avatar_supervisor;
        } else if ("Fiscalizador".equalsIgnoreCase(rol)) {
            avatarResId = R.drawable.ic_avatar_fiscalizador;
        }
        binding.imgPerfil.setImageResource(avatarResId);
    }

    private void mostrarFotoPerfil() {
        RetrofitClient.createService().obtenerFotoPerfil().enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(@NonNull Call<ResponseBody> call, @NonNull Response<ResponseBody> response) {
                if (!isAdded() || binding == null) return;
                if (response.isSuccessful() && response.body() != null) {
                    executor.execute(() -> {
                        try {
                            InputStream inputStream = response.body().byteStream();
                            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
                            if (getActivity() != null && bitmap != null) {
                                getActivity().runOnUiThread(() -> {
                                    if (isAdded() && binding != null) {
                                        fotoRemotaCargada = true;
                                        binding.imgPerfil.setImageBitmap(bitmap);
                                    }
                                });
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    });
                } else {
                    if (!fotoRemotaCargada) {
                        asignarAvatarPorRol(sessionManager.getRol());
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                if (!fotoRemotaCargada) {
                    asignarAvatarPorRol(sessionManager.getRol());
                }
            }
        });
    }

    private void cargarPerfilRemoto() {
        RetrofitClient.createService().obtenerPerfil().enqueue(new Callback<ApiResponse<Usuario>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Usuario>> call,
                                   @NonNull Response<ApiResponse<Usuario>> response) {
                if (!isAdded() || binding == null) return;
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    Usuario u = response.body().getData();
                    binding.txtNombreCompleto.setText(u.getNombre());
                    binding.chipPerfilRol.setText(com.example.ecoruta.util.Helper.traducirRol(requireContext(), u.getRol()));
                    binding.txtEmail.setText(u.getCorreo());
                    binding.txtNombres.setText(u.getNombres());
                    binding.txtApellidos.setText(u.getApellidos());
                    boolean esActivo = u.getEstado() == null || u.getEstado().equalsIgnoreCase("ACTIVO") || u.getEstado().equalsIgnoreCase("A");
                    binding.txtEstado.setText(esActivo ? getString(R.string.state_active) : getString(R.string.state_inactive));

                    if (!fotoRemotaCargada) {
                        asignarAvatarPorRol(u.getRol());
                    }

                    String fecha = u.getFechaRegistro();
                    binding.txtFechaRegistro.setText(fecha != null && !fecha.isEmpty() ? fecha : "-");
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Usuario>> call, @NonNull Throwable t) {
                // Mantiene los datos locales si no hay red
            }
        });
    }

    private void cerrarSesion() {
        binding.btnCerrarSesion.setEnabled(false);

        RetrofitClient.createService().logout().enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                completarCierreLocal();
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                completarCierreLocal();
            }
        });
    }

    private void completarCierreLocal() {
        if (!isAdded()) return;
        new RutaRepository(requireContext()).limpiarCacheTotal();
        RetrofitClient.API_TOKEN = null;
        sessionManager.cerrarSesion();
        Toast.makeText(requireContext(), getString(R.string.msg_logout_success), Toast.LENGTH_SHORT).show();

        Intent intent = new Intent(requireContext(), LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
