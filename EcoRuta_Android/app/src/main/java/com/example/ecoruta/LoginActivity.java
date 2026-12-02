package com.example.ecoruta;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.api.ApiService;
import com.example.ecoruta.data.remote.dto.request.FcmTokenRequest;
import com.example.ecoruta.data.remote.dto.request.LoginRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.databinding.ActivityLoginBinding;
import com.example.ecoruta.sharedpreferences.FirebaseTokenManager;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.Helper;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "EcoRutaLogin";
    private ActivityLoginBinding binding;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        com.example.ecoruta.util.ThemeHelper.aplicarTema(this);
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        sessionManager = new SessionManager(this);

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            boolean imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            int bottomInset = imeVisible ? 0 : systemBars.bottom;
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, bottomInset);
            return insets;
        });

        binding.btnIniciarSesion.setOnClickListener(v -> validarLogin());

        if (getIntent().getBooleanExtra("cuenta_inactiva", false)) {
            mostrarErrorSnackbar(getString(R.string.msg_cuenta_inactiva_bloqueada));
        } else if (getIntent().getBooleanExtra("sesion_expirada", false)) {
            mostrarErrorSnackbar(getString(R.string.msg_session_expired));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.example.ecoruta.util.ThemeHelper.aplicarTema(this);
    }

    private void validarLogin() {
        String correo = binding.txtCorreo.getText() != null ? binding.txtCorreo.getText().toString().trim() : "";
        String password = binding.txtContrasena.getText() != null ? binding.txtContrasena.getText().toString() : "";

        if (correo.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            binding.txtCorreo.setError(getString(R.string.error_invalid_email));
            binding.txtCorreo.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            binding.txtContrasena.setError(getString(R.string.error_password_required));
            binding.txtContrasena.requestFocus();
            return;
        }

        RetrofitClient.setBaseUrl(SessionManager.DEFAULT_API_URL);

        mostrarCargando(true);

        obtenerTokenFcmYLogin(correo, password);
    }

    private void obtenerTokenFcmYLogin(String correo, String password) {
        String tokenCache = FirebaseTokenManager.getFirebaseToken(this);
        try {
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                String tokenFinal = tokenCache;
                if (task.isSuccessful() && task.getResult() != null && !task.getResult().isEmpty()) {
                    tokenFinal = task.getResult();
                    FirebaseTokenManager.setFirebaseToken(this, tokenFinal, android.os.Build.MODEL);
                }
                ejecutarLlamadaLogin(correo, password, tokenFinal);
            });
        } catch (Exception ex) {
            ejecutarLlamadaLogin(correo, password, tokenCache);
        }
    }

    private void ejecutarLlamadaLogin(String correo, String password, String fcmToken) {
        ApiService apiService = RetrofitClient.createService();
        apiService.login(new LoginRequest(correo, password, fcmToken)).enqueue(new Callback<ApiResponse<Usuario>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Usuario>> call,
                                   @NonNull Response<ApiResponse<Usuario>> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isStatus()) {
                    Usuario usuario = response.body().getData();
                    if (usuario == null || usuario.getToken() == null) {
                        mostrarCargando(false);
                        mostrarErrorSnackbar("Respuesta de autenticación incompleta");
                        return;
                    }

                    if (usuario.getRol() != null && usuario.getRol().equalsIgnoreCase("Administrador")) {
                        mostrarCargando(false);
                        new androidx.appcompat.app.AlertDialog.Builder(LoginActivity.this)
                                .setTitle(getString(R.string.dialog_admin_web_title))
                                .setMessage(getString(R.string.dialog_admin_web_msg))
                                .setPositiveButton(getString(R.string.btn_understood), null)
                                .show();
                        return;
                    }

                    RetrofitClient.API_TOKEN = usuario.getToken();
                    RetrofitClient.resetearEstadoSesionExpirada();
                    sessionManager.guardarSesion(usuario);
                    if (fcmToken != null && !fcmToken.isEmpty()) {
                        FirebaseTokenManager.setFirebaseToken(LoginActivity.this, fcmToken, android.os.Build.MODEL);
                    }

                    Toast.makeText(LoginActivity.this,
                            "Bienvenido, " + usuario.getNombre() + " (" + usuario.getRol() + ")",
                            Toast.LENGTH_SHORT).show();
                    abrirMenuPrincipal();
                } else {
                    mostrarCargando(false);
                    mostrarErrorSnackbar(Helper.extraerMensajeError(response, "Credenciales incorrectas"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Usuario>> call, @NonNull Throwable t) {
                mostrarCargando(false);
                mostrarErrorSnackbar(Helper.describirErrorRed(t));
            }
        });
    }



    private void mostrarCargando(boolean cargando) {
        binding.progressbar.setVisibility(cargando ? View.VISIBLE : View.GONE);
        binding.loginLayout.setVisibility(cargando ? View.GONE : View.VISIBLE);
    }

    private void mostrarErrorSnackbar(String mensaje) {
        Snackbar snackbar = Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG);
        snackbar.setBackgroundTint(ContextCompat.getColor(this, R.color.red_600));
        snackbar.setTextColor(ContextCompat.getColor(this, R.color.white));
        snackbar.show();
    }

    private void abrirMenuPrincipal() {
        Intent intent = new Intent(LoginActivity.this, MenuActivity.class);
        startActivity(intent);
        finish();
    }
}
