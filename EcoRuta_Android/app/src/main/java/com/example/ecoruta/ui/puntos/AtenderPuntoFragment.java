package com.example.ecoruta.ui.puntos;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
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
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.ecoruta.R;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.PuntoRepository;
import com.example.ecoruta.databinding.FragmentAtenderPuntoBinding;
import com.example.ecoruta.util.Helper;
import com.example.ecoruta.util.ImageUtils;
import com.example.ecoruta.util.LocationUtils;
import com.example.ecoruta.util.NetworkUtils;
import com.example.ecoruta.util.QrUtils;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AtenderPuntoFragment extends Fragment {

    private FragmentAtenderPuntoBinding binding;
    private PuntoRepository puntoRepository;
    private FusedLocationProviderClient fusedLocationClient;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private int rutaPuntoId;
    private int idRuta;
    private String nombrePunto;
    private String codigoQrEsperado;
    private double latEsperada;
    private double lonEsperada;
    private int radioPermitido;

    private boolean qrValidado = false;
    private String qrEscaneado = null;

    private boolean gpsValidado = false;
    private Double latActual = null;
    private Double lonActual = null;

    private Uri uriCamaraPendiente = null;
    private String rutaFotoComprimida = null;

    private enum AccionCamaraPendiente { NINGUNA, QR, FOTO }
    private AccionCamaraPendiente accionCamaraPendiente = AccionCamaraPendiente.NINGUNA;

    private final ActivityResultLauncher<Intent> qrLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    String contenido = result.getData().getStringExtra("codigo_qr");
                    if (contenido != null && !contenido.trim().isEmpty()) {
                        procesarCodigoQrEscaneado(contenido.trim());
                    } else {
                        Toast.makeText(requireContext(), getString(R.string.msg_no_qr_read), Toast.LENGTH_SHORT).show();
                    }
                } else {
                    Toast.makeText(requireContext(), getString(R.string.msg_scan_cancelled), Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) {
                    Snackbar.make(binding.getRoot(),
                            getString(R.string.permission_camera_denied),
                            Snackbar.LENGTH_LONG).show();
                    accionCamaraPendiente = AccionCamaraPendiente.NINGUNA;
                    return;
                }
                if (accionCamaraPendiente == AccionCamaraPendiente.QR) {
                    lanzarLectorQr();
                } else if (accionCamaraPendiente == AccionCamaraPendiente.FOTO) {
                    lanzarCamaraFoto();
                }
                accionCamaraPendiente = AccionCamaraPendiente.NINGUNA;
            });

    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    obtenerUbicacionYValidar();
                } else {
                    binding.txtEstadoGps.setText(getString(R.string.msg_location_permission_denied));
                    binding.txtEstadoGps.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
                }
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && uriCamaraPendiente != null) {
                    procesarImagenSeleccionada(uriCamaraPendiente);
                }
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    procesarImagenSeleccionada(uri);
                }
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAtenderPuntoBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        puntoRepository = new PuntoRepository(requireContext());
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        leerArgumentos();
        configurarEventos();
        verificarPermisoUbicacion();
    }

    private void leerArgumentos() {
        Bundle args = getArguments();
        if (args == null) return;

        rutaPuntoId = args.getInt("ruta_punto_id");
        idRuta = args.getInt("id_ruta");
        nombrePunto = args.getString("nombre_punto", "Punto");
        String direccion = args.getString("direccion", "");
        codigoQrEsperado = args.getString("codigo_qr", "");
        latEsperada = args.getDouble("latitud");
        lonEsperada = args.getDouble("longitud");
        radioPermitido = args.getInt("radio_validacion", 50);

        int orden = args.getInt("orden", 1);
        int totalPuntos = args.getInt("total_puntos", 0);
        String etiquetaSecuencia = com.example.ecoruta.adapter.PuntoRutaAdapter.obtenerEtiquetaSecuencia(orden, totalPuntos);

        binding.txtNombrePuntoAtender.setText("[" + etiquetaSecuencia + "] " + nombrePunto);
        binding.txtDireccionAtender.setText(direccion);
        binding.txtQrEsperado.setText(String.format(Locale.getDefault(),
                "QR esperado: %s · Radio permitido: %d m", codigoQrEsperado, radioPermitido));
    }

    private void configurarEventos() {
        binding.btnEscanearQr.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                lanzarLectorQr();
            } else {
                accionCamaraPendiente = AccionCamaraPendiente.QR;
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        binding.btnActualizarGps.setOnClickListener(v -> verificarPermisoUbicacion());

        binding.btnFotoCamara.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                lanzarCamaraFoto();
            } else {
                accionCamaraPendiente = AccionCamaraPendiente.FOTO;
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        binding.btnFotoGaleria.setOnClickListener(v -> galleryLauncher.launch("image/*"));

        binding.btnConfirmarAtencion.setOnClickListener(v -> confirmarAtencion());
    }

    private void lanzarLectorQr() {
        Intent intent = new Intent(requireContext(), EscanearQrActivity.class);
        intent.putExtra("nombre_punto", nombrePunto);
        intent.putExtra("codigo_esperado", codigoQrEsperado);
        qrLauncher.launch(intent);
    }

    private void procesarCodigoQrEscaneado(String leido) {
        String limpio = leido.trim();
        if (limpio.equals(codigoQrEsperado.trim())) {
            qrValidado = true;
            qrEscaneado = limpio;
            binding.txtEstadoQr.setText(getString(R.string.prefix_qr_verified, limpio));
            binding.txtEstadoQr.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_available));
        } else {
            qrValidado = false;
            qrEscaneado = null;
            binding.txtEstadoQr.setText(getString(R.string.prefix_qr_incorrect, limpio));
            binding.txtEstadoQr.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
        }
        actualizarEstadoBotonConfirmar();
    }

    private void verificarPermisoUbicacion() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            obtenerUbicacionYValidar();
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    @SuppressLint("MissingPermission")
    private void obtenerUbicacionYValidar() {
        binding.txtEstadoGps.setText(getString(R.string.msg_getting_gps));
        binding.txtEstadoGps.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_progress));

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (!isAdded() || binding == null) return;
                    if (location != null) {
                        validarDistancia(location.getLatitude(), location.getLongitude());
                    } else {
                        fusedLocationClient.getLastLocation().addOnSuccessListener(last -> {
                            if (!isAdded() || binding == null) return;
                            if (last != null) {
                                validarDistancia(last.getLatitude(), last.getLongitude());
                            } else {
                                gpsValidado = false;
                                binding.txtEstadoGps.setText(getString(R.string.msg_gps_signal_error));
                                binding.txtEstadoGps.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
                                actualizarEstadoBotonConfirmar();
                            }
                        });
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded() || binding == null) return;
                    gpsValidado = false;
                    binding.txtEstadoGps.setText(getString(R.string.msg_error_getting_gps, e.getMessage()));
                    binding.txtEstadoGps.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
                    actualizarEstadoBotonConfirmar();
                });
    }

    private void validarDistancia(double lat, double lon) {
        latActual = lat;
        lonActual = lon;
        double distancia = LocationUtils.calcularDistanciaMetros(lat, lon, latEsperada, lonEsperada);

        if (distancia <= radioPermitido) {
            gpsValidado = true;
            binding.txtEstadoGps.setText(getString(R.string.gps_status_valid)
                    + String.format(Locale.getDefault(), " (%.1f m / %d m)", distancia, radioPermitido));
            binding.txtEstadoGps.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_available));
        } else {
            gpsValidado = false;
            binding.txtEstadoGps.setText(getString(R.string.gps_status_out_of_range)
                    + String.format(Locale.getDefault(), " (%.1f m / %d m)", distancia, radioPermitido));
            binding.txtEstadoGps.setTextColor(ContextCompat.getColor(requireContext(), R.color.ecoruta_danger));
        }
        actualizarEstadoBotonConfirmar();
    }

    private void lanzarCamaraFoto() {
        try {
            File archivo = ImageUtils.crearArchivoTemporalCamara(requireContext());
            uriCamaraPendiente = FileProvider.getUriForFile(
                    requireContext(),
                    requireContext().getPackageName() + ".fileprovider",
                    archivo
            );
            takePictureLauncher.launch(uriCamaraPendiente);
        } catch (Exception e) {
            Toast.makeText(requireContext(), getString(R.string.msg_camera_open_error, e.getMessage()), Toast.LENGTH_SHORT).show();
        }
    }

    private void procesarImagenSeleccionada(Uri sourceUri) {
        binding.txtInfoFotoAtencion.setVisibility(View.VISIBLE);
        binding.txtInfoFotoAtencion.setText(getString(R.string.msg_compressing_image));

        executor.execute(() -> {
            try {
                File comprimida = ImageUtils.comprimirYGuardarEvidencia(requireContext(), sourceUri);
                rutaFotoComprimida = comprimida.getAbsolutePath();
                long kb = comprimida.length() / 1024;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (binding == null) return;
                        binding.imgPreviewAtencion.setVisibility(View.VISIBLE);
                        binding.imgPreviewAtencion.setImageBitmap(BitmapFactory.decodeFile(rutaFotoComprimida));
                        binding.txtInfoFotoAtencion.setText(getString(R.string.msg_evidence_ready, String.valueOf(kb)));
                    });
                }
            } catch (Exception e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (binding == null) return;
                        binding.txtInfoFotoAtencion.setText(getString(R.string.msg_image_process_error, e.getMessage()));
                    });
                }
            }
        });
    }

    private void actualizarEstadoBotonConfirmar() {
        binding.btnConfirmarAtencion.setEnabled(qrValidado && gpsValidado);
    }

    private void confirmarAtencion() {
        if (!qrValidado || !gpsValidado || latActual == null || lonActual == null) {
            Toast.makeText(requireContext(), getString(R.string.msg_validate_qr_and_gps), Toast.LENGTH_SHORT).show();
            return;
        }

        String observacion = binding.txtObservacionAtencion.getText() != null
                ? binding.txtObservacionAtencion.getText().toString().trim()
                : "";
        String operationId = UUID.randomUUID().toString();

        setProcesando(true);

        if (!NetworkUtils.hayConexionInternet(requireContext())) {
            guardarPendienteOffline(operationId, observacion);
            return;
        }

        puntoRepository.atenderOnline(
                rutaPuntoId,
                qrEscaneado,
                latActual,
                lonActual,
                observacion,
                operationId,
                rutaFotoComprimida,
                new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                            puntoRepository.marcarAtendidoLocal(rutaPuntoId, observacion);
                            setProcesando(false);
                            Toast.makeText(requireContext(), getString(R.string.confirm_attend_success), Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(requireView()).popBackStack();
                        } else if (response.code() >= 500) {
                            guardarPendienteOffline(operationId, observacion);
                        } else {
                            setProcesando(false);
                            Helper.mostrarAlertaError(requireContext(), getString(R.string.title_atender_punto),
                                    Helper.extraerMensajeError(response, "Error"));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        guardarPendienteOffline(operationId, observacion);
                    }
                }
        );
    }

    private void guardarPendienteOffline(String operationId, String observacion) {
        puntoRepository.guardarAtencionOffline(
                operationId,
                rutaPuntoId,
                idRuta,
                nombrePunto,
                qrEscaneado,
                latActual,
                lonActual,
                observacion,
                rutaFotoComprimida,
                () -> {
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            if (!isAdded() || binding == null) return;
                            setProcesando(false);
                            Toast.makeText(requireContext(),
                                    "Sin conexión: atención guardada en Room para sincronización automática",
                                    Toast.LENGTH_LONG).show();
                            Navigation.findNavController(requireView()).popBackStack();
                        });
                    }
                }
        );
    }

    private void setProcesando(boolean proc) {
        binding.progressConfirmarAtencion.setVisibility(proc ? View.VISIBLE : View.GONE);
        binding.btnConfirmarAtencion.setEnabled(!proc && qrValidado && gpsValidado);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
