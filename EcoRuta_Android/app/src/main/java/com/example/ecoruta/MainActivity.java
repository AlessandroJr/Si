package com.example.ecoruta;

import android.animation.Animator;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.ecoruta.databinding.ActivityMainBinding;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.sharedpreferences.SplashStorage;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        com.example.ecoruta.util.ThemeHelper.aplicarTema(this);
        super.onCreate(savedInstanceState);

        // Si la app se abrió al tocar una notificación FCM en segundo plano y hay sesión activa, abrir directo
        if (getIntent() != null && (getIntent().hasExtra("id_ruta")
                || getIntent().hasExtra(com.example.ecoruta.fcm.Config.EXTRA_DEEP_LINK_TIPO)
                || getIntent().hasExtra("tipo"))) {
            SessionManager sm = new SessionManager(this);
            if (sm.existeSesion()) {
                irMenu();
                return;
            }
        }

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Configurar la animación con Lottie (idéntico al proyecto guía CampusGO)
        binding.lottieAnimationView.setAnimation("animacion_ecoruta.json");
        binding.lottieAnimationView.playAnimation();
        binding.btnComenzar.setVisibility(View.INVISIBLE);

        // Configurar listener para que al finalizar la animación determine el destino
        binding.lottieAnimationView.addAnimatorListener(new Animator.AnimatorListener() {
            @Override
            public void onAnimationStart(@NonNull Animator animator) {}

            @Override
            public void onAnimationEnd(@NonNull Animator animator) {
                if (isFinishing() || isDestroyed()) return;

                SessionManager sessionManager = new SessionManager(MainActivity.this);
                if (sessionManager.existeSesion()) {
                    irMenu();
                    return;
                }

                // Validar si es primer ingreso
                if (!SplashStorage.consultarIngreso(MainActivity.this)) {
                    binding.btnComenzar.setVisibility(View.VISIBLE);
                    mostrarAnimacion();
                } else {
                    irLogin();
                }
            }

            @Override
            public void onAnimationCancel(@NonNull Animator animator) {}

            @Override
            public void onAnimationRepeat(@NonNull Animator animator) {}
        });

        binding.btnComenzar.setOnClickListener(v -> {
            SplashStorage.registrarIngreso(MainActivity.this);
            irLogin();
        });
    }

    private void mostrarAnimacion() {
        // Estado inicial del botón: transparente y desplazado hacia abajo
        binding.btnComenzar.setAlpha(0f);
        binding.btnComenzar.setTranslationY(80f);

        // Animación de entrada suave
        binding.btnComenzar.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(700)
                .start();
    }

    private void irMenu() {
        Intent intent = new Intent(MainActivity.this, MenuActivity.class);
        // Reenviar extras de Deep Link si el launcher recibió payload FCM en segundo plano
        if (getIntent() != null && getIntent().getExtras() != null) {
            intent.putExtras(getIntent().getExtras());
        }
        startActivity(intent);
        finish();
    }

    private void irLogin() {
        Intent intent = new Intent(MainActivity.this, LoginActivity.class);
        startActivity(intent);
        finish();
    }
}
