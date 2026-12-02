package com.example.ecoruta.ui.incidencias;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.IncidenciaRepository;
import com.example.ecoruta.R;
import com.example.ecoruta.databinding.FragmentReportarIncidenciaBinding;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.util.ImageUtils;
import com.example.ecoruta.util.NetworkUtils;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ReportarIncidenciaFragment extends Fragment {

    private static final String[] TIPOS_INCIDENCIA = {
            "Acceso bloqueado",
            "Contenedor dañado",
            "Vehículo",
            "Otro"
    };

    private FragmentReportarIncidenciaBinding binding;
    private IncidenciaRepository incidenciaRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private int rutaPuntoId;
    private int idRuta;
    private String nombrePunto;
    private Uri uriCamaraTemp = null;
    private String rutaFotoComprimida = null;

    private final ActivityResultLauncher<String> cameraPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) abrirCamara();
                else Snackbar.make(binding.getRoot(), getString(R.string.permission_camera_denied), Snackbar.LENGTH_LONG).show();
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && uriCamaraTemp != null) procesarImagen(uriCamaraTemp);
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) procesarImagen(uri);
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentReportarIncidenciaBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        incidenciaRepository = new IncidenciaRepository(requireContext());
        Bundle args = getArguments();
        if (args != null) {
            rutaPuntoId = args.getInt("ruta_punto_id");
            idRuta = args.getInt("id_ruta");
            nombrePunto = args.getString("nombre_punto", getString(R.string.title_point_info));
            binding.txtTituloPuntoIncidencia.setText(getString(R.string.prefix_incidence_in, nombrePunto));
        }

        String[] tiposUi = new String[]{
                getString(R.string.type_access_blocked),
                getString(R.string.type_container_damaged),
                getString(R.string.type_waste_not_available),
                getString(R.string.type_excess_waste),
                getString(R.string.type_vehicle_issue),
                getString(R.string.type_other)
        };
        binding.spTipoIncidencia.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, tiposUi));

        binding.btnIncCamara.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                abrirCamara();
            } else {
                cameraPermLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        binding.btnIncGaleria.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        binding.btnEnviarIncidencia.setOnClickListener(v -> enviarIncidencia());
    }

    private void abrirCamara() {
        try {
            File f = ImageUtils.crearArchivoTemporalCamara(requireContext());
            uriCamaraTemp = FileProvider.getUriForFile(
                    requireContext(),
                    requireContext().getPackageName() + ".fileprovider",
                    f
            );
            takePictureLauncher.launch(uriCamaraTemp);
        } catch (Exception e) {
            Toast.makeText(requireContext(), getString(R.string.msg_camera_open_error, e.getMessage()), Toast.LENGTH_SHORT).show();
        }
    }

    private void procesarImagen(Uri uri) {
        binding.txtInfoFotoInc.setVisibility(View.VISIBLE);
        binding.txtInfoFotoInc.setText(getString(R.string.msg_compressing_photo));

        executor.execute(() -> {
            try {
                File comprimida = ImageUtils.comprimirYGuardarEvidencia(requireContext(), uri);
                rutaFotoComprimida = comprimida.getAbsolutePath();
                long kb = comprimida.length() / 1024;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (binding == null) return;
                        binding.imgPreviewInc.setVisibility(View.VISIBLE);
                        binding.imgPreviewInc.setImageBitmap(BitmapFactory.decodeFile(rutaFotoComprimida));
                        binding.txtInfoFotoInc.setText(getString(R.string.msg_image_optimized, String.valueOf(kb)));
                    });
                }
            } catch (Exception e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (binding == null) return;
                        binding.txtInfoFotoInc.setText(getString(R.string.msg_image_process_error, e.getMessage()));
                    });
                }
            }
        });
    }

    private void enviarIncidencia() {
        String tipo = TIPOS_INCIDENCIA[binding.spTipoIncidencia.getSelectedItemPosition()];
        String descripcion = binding.txtDescripcionIncidencia.getText() != null
                ? binding.txtDescripcionIncidencia.getText().toString().trim()
                : "";

        if (descripcion.isEmpty()) {
            binding.txtDescripcionIncidencia.setError(getString(R.string.hint_incidence_description));
            binding.txtDescripcionIncidencia.requestFocus();
            return;
        }

        if (rutaFotoComprimida == null || rutaFotoComprimida.trim().isEmpty() || !new File(rutaFotoComprimida).exists()) {
            Snackbar.make(binding.getRoot(), getString(R.string.msg_photo_required_incidence), Snackbar.LENGTH_LONG).show();
            return;
        }

        String operationId = UUID.randomUUID().toString();
        setCargando(true);

        if (!NetworkUtils.hayConexionInternet(requireContext())) {
            guardarOffline(operationId, tipo, descripcion);
            return;
        }

        incidenciaRepository.registrarIncidenciaOnline(
                rutaPuntoId,
                tipo,
                descripcion,
                operationId,
                rutaFotoComprimida,
                new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                            incidenciaRepository.marcarPuntoConIncidenciaLocal(rutaPuntoId, descripcion);
                            setCargando(false);
                            Toast.makeText(requireContext(), getString(R.string.incidence_registered_success), Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(requireView()).popBackStack();
                        } else if (response.code() >= 500) {
                            guardarOffline(operationId, tipo, descripcion);
                        } else {
                            setCargando(false);
                            Helper.mostrarAlertaError(requireContext(), getString(R.string.btn_incidencia),
                                    Helper.extraerMensajeError(response, "Error"));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        guardarOffline(operationId, tipo, descripcion);
                    }
                }
        );
    }

    private void guardarOffline(String operationId, String tipo, String descripcion) {
        incidenciaRepository.guardarIncidenciaOffline(
                operationId,
                rutaPuntoId,
                idRuta,
                nombrePunto,
                tipo,
                descripcion,
                rutaFotoComprimida,
                () -> {
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            if (!isAdded() || binding == null) return;
                            setCargando(false);
                            Toast.makeText(requireContext(),
                                    "Sin conexión: incidencia y evidencia guardadas en Room para sincronización",
                                    Toast.LENGTH_LONG).show();
                            Navigation.findNavController(requireView()).popBackStack();
                        });
                    }
                }
        );
    }

    private void setCargando(boolean cargando) {
        binding.progressEnviarInc.setVisibility(cargando ? View.VISIBLE : View.GONE);
        binding.btnEnviarIncidencia.setEnabled(!cargando);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
