package com.example.ecoruta.ui.incidencias;

import androidx.appcompat.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.ecoruta.R;
import com.example.ecoruta.adapter.IncidenciaAdapter;
import com.example.ecoruta.data.model.Incidencia;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.IncidenciaRepository;
import com.example.ecoruta.databinding.FragmentIncidenciasHistorialBinding;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.Helper;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class IncidenciasHistorialFragment extends Fragment {

    private FragmentIncidenciasHistorialBinding binding;
    private IncidenciaRepository incidenciaRepository;
    private IncidenciaAdapter incidenciaAdapter;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private int rutaId;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentIncidenciasHistorialBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        incidenciaRepository = new IncidenciaRepository(requireContext());
        SessionManager session = new SessionManager(requireContext());

        Bundle args = getArguments();
        rutaId = args != null ? args.getInt("ruta_id", 0) : 0;
        String codigo = args != null ? args.getString("codigo_ruta", "") : "";
        if (rutaId <= 0) {
            binding.txtTituloIncHist.setText(getString(R.string.title_my_incidences));
        } else {
            String rutaLabel = codigo.isEmpty() ? (getString(R.string.label_route_short) + " #" + rutaId) : codigo;
            binding.txtTituloIncHist.setText(getString(R.string.incidences_header_route, rutaLabel));
        }

        boolean puedeGestionar = "Supervisor".equalsIgnoreCase(session.getRol())
                || "Fiscalizador".equalsIgnoreCase(session.getRol());

        incidenciaAdapter = new IncidenciaAdapter(puedeGestionar, new IncidenciaAdapter.OnIncidenciaActionListener() {
            @Override
            public void onVerEvidencia(String rutaArchivo) {
                mostrarFotoProtegida(rutaArchivo);
            }

            @Override
            public void onGestionarEstado(Incidencia incidencia) {
                mostrarDialogoCambiarEstado(incidencia);
            }
        });

        binding.rvIncHist.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvIncHist.setAdapter(incidenciaAdapter);

        cargarDatos();
    }

    private void cargarDatos() {
        binding.progressIncHist.setVisibility(View.VISIBLE);
        binding.txtVacioIncHist.setVisibility(View.GONE);
        binding.rvIncHist.setVisibility(View.GONE);

        Callback<ApiResponse<List<Incidencia>>> callback = new Callback<ApiResponse<List<Incidencia>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<Incidencia>>> call,
                                   @NonNull Response<ApiResponse<List<Incidencia>>> response) {
                if (!isAdded() || binding == null) return;
                binding.progressIncHist.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    List<Incidencia> lista = response.body().getData();
                    if (lista == null || lista.isEmpty()) {
                        binding.txtVacioIncHist.setText(rutaId <= 0
                                ? getString(R.string.empty_my_incidences)
                                : getString(R.string.empty_incidences));
                        binding.txtVacioIncHist.setVisibility(View.VISIBLE);
                    } else {
                        if (rutaId > 0) {
                            incidenciaRepository.guardarIncidenciaEnCache(rutaId, lista);
                        }
                        incidenciaAdapter.actualizarLista(lista);
                        binding.rvIncHist.setVisibility(View.VISIBLE);
                    }
                } else {
                    binding.txtVacioIncHist.setText(Helper.extraerMensajeError(response, getString(R.string.error_loading_incidences)));
                    binding.txtVacioIncHist.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<Incidencia>>> call, @NonNull Throwable t) {
                if (!isAdded() || binding == null) return;
                binding.progressIncHist.setVisibility(View.GONE);
                binding.txtVacioIncHist.setText(Helper.describirErrorRed(t));
                binding.txtVacioIncHist.setVisibility(View.VISIBLE);
            }
        };

        if (rutaId <= 0) {
            incidenciaRepository.obtenerMisIncidencias(callback);
        } else {
            incidenciaRepository.obtenerIncidenciasRuta(rutaId, callback);
        }
    }

    private void mostrarFotoProtegida(String rutaArchivo) {
        if (rutaArchivo == null || rutaArchivo.isEmpty()) return;
        String filename = rutaArchivo.contains("/")
                ? rutaArchivo.substring(rutaArchivo.lastIndexOf('/') + 1)
                : rutaArchivo;

        incidenciaRepository.descargarEvidencia(filename, new Callback<ResponseBody>() {
            @Override
            public void onResponse(@NonNull Call<ResponseBody> call, @NonNull Response<ResponseBody> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null) {
                    executor.execute(() -> {
                        try {
                            InputStream is = response.body().byteStream();
                            Bitmap bmp = BitmapFactory.decodeStream(is);
                            if (getActivity() != null && bmp != null) {
                                getActivity().runOnUiThread(() -> {
                                    ImageView iv = new ImageView(requireContext());
                                    iv.setImageBitmap(bmp);
                                    iv.setAdjustViewBounds(true);
                                    iv.setPadding(16, 16, 16, 16);
                                    new AlertDialog.Builder(requireContext())
                                            .setTitle(getString(R.string.dialog_title_evidence))
                                            .setView(iv)
                                            .setPositiveButton(getString(R.string.btn_close), null)
                                            .show();
                                });
                            }
                        } catch (Exception ignored) {}
                    });
                } else {
                    Toast.makeText(requireContext(), getString(R.string.msg_download_evidence_error), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                if (isAdded()) {
                    Toast.makeText(requireContext(), Helper.describirErrorRed(t), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void mostrarDialogoCambiarEstado(Incidencia inc) {
        String[] estadosApi = {"Revisada", "Resuelta", "Registrada"};
        String[] estadosUi = {
                getString(R.string.chip_status_in_review),
                getString(R.string.chip_status_resolved),
                getString(R.string.chip_status_registered)
        };

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        Spinner sp = new Spinner(requireContext());
        sp.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, estadosUi));
        if ("Resuelta".equalsIgnoreCase(inc.getEstado())) {
            sp.setSelection(1);
        } else if ("Revisada".equalsIgnoreCase(inc.getEstado())) {
            sp.setSelection(0);
        }

        EditText txtObs = new EditText(requireContext());
        txtObs.setHint(getString(R.string.hint_observation));
        if (inc.getObservacionRevision() != null && !inc.getObservacionRevision().trim().isEmpty()) {
            txtObs.setText(inc.getObservacionRevision().trim());
        }
        txtObs.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_text_primary));
        txtObs.setHintTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.ecoruta_text_secondary));

        layout.addView(sp);
        layout.addView(txtObs);

        com.example.ecoruta.util.DialogKeyboardHelper.crearDialogoFormulario(
                requireContext(),
                getString(R.string.dialog_update_incidence_title, inc.getIncidenciaId()),
                layout,
                getString(R.string.btn_save),
                getString(R.string.btn_cancel),
                false,
                true,
                (dlg, btnPos) -> {
                    int idx = sp.getSelectedItemPosition();
                    String estadoSel = estadosApi[idx];
                    String estadoLabel = estadosUi[idx];
                    String obs = txtObs.getText().toString().trim();
                    com.example.ecoruta.util.DialogKeyboardHelper.ocultarTeclado(requireContext(), txtObs);
                    dlg.dismiss();
                    incidenciaRepository.actualizarEstadoIncidencia(
                            inc.getIncidenciaId(),
                            estadoSel,
                            obs,
                            new Callback<ApiResponse<Map<String, Object>>>() {
                                @Override
                                public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                                       @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                                    if (!isAdded()) return;
                                    if (response.isSuccessful()) {
                                        Toast.makeText(requireContext(), getString(R.string.msg_incidence_updated_to, estadoLabel), Toast.LENGTH_SHORT).show();
                                        cargarDatos();
                                    } else {
                                        Toast.makeText(requireContext(),
                                                Helper.extraerMensajeError(response, "Error"),
                                                Toast.LENGTH_SHORT).show();
                                    }
                                }

                                @Override
                                public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                                    if (isAdded()) {
                                        Toast.makeText(requireContext(), Helper.describirErrorRed(t), Toast.LENGTH_SHORT).show();
                                    }
                                }
                            }
                    );
                }
        ).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
