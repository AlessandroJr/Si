package com.example.ecoruta.ui.puntos;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;

import com.example.ecoruta.R;
import com.example.ecoruta.databinding.ActivityEscanearQrBinding;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EscanearQrActivity extends AppCompatActivity {

    private ActivityEscanearQrBinding binding;
    private ExecutorService cameraExecutor;
    private BarcodeScanner barcodeScanner;
    private ToneGenerator toneGenerator;

    // Evita que el mismo QR sea procesado repetidas veces mientras permanece delante de la cámara
    private boolean qrProcesado = false;

    // =====================================================
    // ON CREATE
    // =====================================================
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityEscanearQrBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        String nombrePunto = getIntent().getStringExtra("nombre_punto");
        if (nombrePunto != null && !nombrePunto.trim().isEmpty()) {
            binding.txtInstruccionEscaner.setText(getString(R.string.scanner_focus_point, nombrePunto));
        }

        configurarScanner();
        configurarEventos();
        verificarPermisoCamara();
    }

    // =====================================================
    // CONFIGURAR ML KIT Y TONE GENERATOR
    // =====================================================
    private void configurarScanner() {
        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build();

        barcodeScanner = BarcodeScanning.getClient(options);
        cameraExecutor = Executors.newSingleThreadExecutor();
        try {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
        } catch (Exception e) {
            toneGenerator = null;
        }
    }

    // =====================================================
    // EVENTOS
    // =====================================================
    private void configurarEventos() {
        binding.btnCancelar.setOnClickListener(v -> finish());
    }

    // =====================================================
    // PERMISO CÁMARA
    // =====================================================
    private final ActivityResultLauncher<String> requestCameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (granted) {
                    iniciarCamara();
                } else {
                    Toast.makeText(this, getString(R.string.scanner_permission_required), Toast.LENGTH_LONG).show();
                    finish();
                }
            }
    );

    private void verificarPermisoCamara() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            iniciarCamara();
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA);
        }
    }

    // =====================================================
    // INICIAR CAMERAX
    // =====================================================
    private void iniciarCamara() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                configurarCasosUso(cameraProvider);
            } catch (Exception e) {
                Toast.makeText(this, getString(R.string.scanner_error_init, e.getMessage()), Toast.LENGTH_LONG).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    // =====================================================
    // CONFIGURAR CASOS DE USO DE CAMERAX
    // =====================================================
    private void configurarCasosUso(ProcessCameraProvider cameraProvider) {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(binding.previewView.getSurfaceProvider());

        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();

        imageAnalysis.setAnalyzer(cameraExecutor, this::analizarImagen);
        CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

        try {
            cameraProvider.unbindAll();
            cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.scanner_error_bind, e.getMessage()), Toast.LENGTH_SHORT).show();
        }
    }

    // =====================================================
    // ANALIZAR IMAGEN CON GOOGLE ML KIT
    // =====================================================
    @SuppressLint("UnsafeOptInUsageError")
    private void analizarImagen(@NonNull ImageProxy imageProxy) {
        if (qrProcesado || imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }

        InputImage image = InputImage.fromMediaImage(
                imageProxy.getImage(),
                imageProxy.getImageInfo().getRotationDegrees()
        );

        barcodeScanner.process(image)
                .addOnSuccessListener(barcodes -> {
                    if (qrProcesado) return;

                    for (Barcode barcode : barcodes) {
                        String valor = barcode.getRawValue();
                        if (valor != null && !valor.trim().isEmpty()) {
                            procesarQr(valor.trim());
                            break;
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    // Ignorado para no saturar registros
                })
                .addOnCompleteListener(task -> imageProxy.close());
    }

    // =====================================================
    // PROCESAR QR LEÍDO
    // =====================================================
    private void procesarQr(String contenidoQr) {
        if (contenidoQr == null || contenidoQr.trim().isEmpty()) {
            return;
        }

        qrProcesado = true;
        reproducirSonido();

        runOnUiThread(() -> {
            Intent resultIntent = new Intent();
            resultIntent.putExtra("codigo_qr", contenidoQr.trim());
            setResult(RESULT_OK, resultIntent);
            finish();
        });
    }

    private void reproducirSonido() {
        if (toneGenerator != null) {
            try {
                toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 150);
            } catch (Exception ignored) {}
        }
    }

    // =====================================================
    // ON DESTROY
    // =====================================================
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (barcodeScanner != null) {
            barcodeScanner.close();
        }
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
        binding = null;
    }
}
