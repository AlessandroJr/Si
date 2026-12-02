package com.example.ecoruta;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.example.ecoruta.data.local.database.EcoRutaDatabase;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.databinding.ActivityMenuBinding;
import com.example.ecoruta.fcm.Config;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.NetworkUtils;
import com.example.ecoruta.worker.SyncScheduler;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MenuActivity extends AppCompatActivity {

    private static final int REQUEST_NOTIFICATION_PERMISSION = 101;

    private ActivityMenuBinding binding;
    private NavController navController;
    private SessionManager sessionManager;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private int pendientesActuales = 0;
    private boolean fcmSincronizadoEnSesion = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        com.example.ecoruta.util.ThemeHelper.aplicarTema(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMenuBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        RetrofitClient.init(this);
        sessionManager = new SessionManager(this);

        if (!sessionManager.existeSesion()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        configurarInsets();
        configurarBarrasSistema();
        setSupportActionBar(binding.toolbar);
        configurarNavegacionPorRol();
        configurarBannerOfflineYSync();
        checkNotificationPermission();
        sincronizarTokenFcm();

        procesarDeepLink(getIntent());
    }

    private void sincronizarTokenFcm() {
        if (sessionManager == null || !sessionManager.existeSesion() || !NetworkUtils.hayConexionInternet(this)) {
            return;
        }
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken()
                    .addOnCompleteListener(task -> {
                        if (!task.isSuccessful() || task.getResult() == null || task.getResult().isEmpty()) {
                            android.util.Log.e("MenuActivity", "Error obteniendo token FCM", task.getException());
                            return;
                        }
                        String fcmToken = task.getResult();
                        com.example.ecoruta.sharedpreferences.FirebaseTokenManager.setFirebaseToken(
                                getApplicationContext(), fcmToken, Build.MODEL
                        );
                        RetrofitClient.createService()
                                .registrarFcmToken(new com.example.ecoruta.data.remote.dto.request.FcmTokenRequest(fcmToken))
                                .enqueue(new Callback<ApiResponse<java.util.Map<String, Object>>>() {
                                    @Override
                                    public void onResponse(@NonNull Call<ApiResponse<java.util.Map<String, Object>>> call,
                                                           @NonNull Response<ApiResponse<java.util.Map<String, Object>>> response) {
                                        if (response.isSuccessful()) {
                                            fcmSincronizadoEnSesion = true;
                                        }
                                        android.util.Log.d("MenuActivity", "Token FCM sincronizado: HTTP " + response.code());
                                    }

                                    @Override
                                    public void onFailure(@NonNull Call<ApiResponse<java.util.Map<String, Object>>> call,
                                                          @NonNull Throwable t) {
                                        android.util.Log.w("MenuActivity", "Error sincronizando token FCM: " + t.getMessage());
                                    }
                                });
                    });
        } catch (IllegalStateException ex) {
            android.util.Log.w("MenuActivity", "Firebase no inicializado: " + ex.getMessage());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.example.ecoruta.util.ThemeHelper.aplicarTema(this);
        verificarEstadoCuenta();
        if (!fcmSincronizadoEnSesion) {
            sincronizarTokenFcm();
        }
    }

    private void verificarEstadoCuenta() {
        if (sessionManager == null || !sessionManager.existeSesion() || !NetworkUtils.hayConexionInternet(this)) {
            return;
        }

        RetrofitClient.createService().obtenerPerfil().enqueue(new Callback<ApiResponse<Usuario>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Usuario>> call,
                                   @NonNull Response<ApiResponse<Usuario>> response) {
                if (response.code() == 403 || (response.body() != null && !response.body().isStatus())) {
                    cerrarPorCuentaInactiva();
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    Usuario u = response.body().getData();
                    if (!u.isActivo() || "INACTIVO".equalsIgnoreCase(u.getEstado())) {
                        cerrarPorCuentaInactiva();
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Usuario>> call, @NonNull Throwable t) {
                // Modo offline: continuar con sesión local si no hay red
            }
        });
    }

    private void cerrarPorCuentaInactiva() {
        if (sessionManager != null) {
            sessionManager.cerrarSesion();
        }
        RetrofitClient.API_TOKEN = null;
        Intent intent = new Intent(MenuActivity.this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        intent.putExtra("cuenta_inactiva", true);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        procesarDeepLink(intent);
    }

    private void configurarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });
    }

    private void configurarBarrasSistema() {
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        boolean esModoOscuro = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        controller.setAppearanceLightStatusBars(!esModoOscuro);
        controller.setAppearanceLightNavigationBars(!esModoOscuro);
    }

    private void configurarNavegacionPorRol() {
        NavHostFragment navHostFragment = (NavHostFragment)
                getSupportFragmentManager().findFragmentById(R.id.navHostFragment);
        if (navHostFragment == null) return;

        navController = navHostFragment.getNavController();

        String rol = sessionManager != null && sessionManager.getRol() != null ? sessionManager.getRol().trim() : "";
        Menu bottomMenu = binding.bottomNavigationView.getMenu();
        boolean esOperario = "Operario".equalsIgnoreCase(rol) || rol.toLowerCase().contains("opera");
        boolean esFiscalizador = "Fiscalizador".equalsIgnoreCase(rol) || rol.toLowerCase().contains("fiscal");
        boolean esSupervisor = !esOperario && !esFiscalizador;

        // El menú inferior se adapta dinámicamente al rol autenticado (Módulo 1)
        MenuItem itemSync = bottomMenu.findItem(R.id.sincronizacionFragment);
        MenuItem itemSupervision = bottomMenu.findItem(R.id.supervisionFragment);
        MenuItem itemUsuarios = bottomMenu.findItem(R.id.gestionUsuariosFragment);
        if (itemSync != null) itemSync.setVisible(esOperario);
        if (itemSupervision != null) itemSupervision.setVisible(!esOperario);
        if (itemUsuarios != null) itemUsuarios.setVisible(esSupervisor);

        NavigationUI.setupWithNavController(binding.bottomNavigationView, navController);

        binding.bottomNavigationView.setOnItemSelectedListener(item -> {
            navegarATabPrincipal(item.getItemId());
            return true;
        });

        binding.bottomNavigationView.setOnItemReselectedListener(item -> {
            navegarATabPrincipal(item.getItemId());
        });

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            int id = destination.getId();
            int menuIdToCheck = id;
            if (binding.bottomNavigationView.getMenu().findItem(id) == null) {
                // Destino secundario (ej. DetalleRutaFragment, IncidenciasHistorialFragment):
                // sincronizar la pestaña inferior con la sección padre real en la pila de navegación.
                if (estaEnBackStack(controller, R.id.supervisionFragment)) {
                    menuIdToCheck = R.id.supervisionFragment;
                } else if (estaEnBackStack(controller, R.id.gestionUsuariosFragment)) {
                    menuIdToCheck = R.id.gestionUsuariosFragment;
                } else if (estaEnBackStack(controller, R.id.perfilFragment)) {
                    menuIdToCheck = R.id.perfilFragment;
                } else if (estaEnBackStack(controller, R.id.sincronizacionFragment)) {
                    menuIdToCheck = R.id.sincronizacionFragment;
                } else if (estaEnBackStack(controller, R.id.mapaRutaFragment)) {
                    menuIdToCheck = R.id.mapaRutaFragment;
                } else {
                    menuIdToCheck = R.id.rutasFragment;
                }
            }
            MenuItem currentItem = binding.bottomNavigationView.getMenu().findItem(menuIdToCheck);
            if (currentItem != null && !currentItem.isChecked()) {
                currentItem.setChecked(true);
            }

            boolean esDestinoPrincipal = (id == R.id.rutasFragment
                    || id == R.id.supervisionFragment
                    || id == R.id.sincronizacionFragment
                    || id == R.id.mapaRutaFragment
                    || id == R.id.gestionUsuariosFragment
                    || id == R.id.perfilFragment);

            if (esDestinoPrincipal) {
                binding.toolbar.setNavigationIcon(null);
            } else {
                binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
                binding.toolbar.setNavigationIconTint(ContextCompat.getColor(this, R.color.ecoruta_primary_dark));
                binding.toolbar.setNavigationContentDescription("Regresar");
                binding.toolbar.setNavigationOnClickListener(v -> navController.navigateUp());
            }

            if (id == R.id.rutasFragment) {
                binding.toolbar.setTitle(esOperario ? getString(R.string.title_mis_rutas) : getString(R.string.title_gestion_rutas));
            } else if (id == R.id.detalleRutaFragment) {
                binding.toolbar.setTitle(getString(R.string.title_detalle_ruta));
            } else if (id == R.id.atenderPuntoFragment) {
                binding.toolbar.setTitle(getString(R.string.title_atender_punto));
            } else if (id == R.id.reportarIncidenciaFragment) {
                binding.toolbar.setTitle(getString(R.string.title_reportar_incidencia));
            } else if (id == R.id.incidenciasHistorialFragment) {
                binding.toolbar.setTitle(getString(R.string.title_incidencias_historial));
            } else if (id == R.id.mapaRutaFragment) {
                binding.toolbar.setTitle(getString(R.string.title_mapa_recoleccion));
            } else if (id == R.id.supervisionFragment) {
                binding.toolbar.setTitle(getString(R.string.title_panel_supervision));
            } else if (id == R.id.sincronizacionFragment) {
                binding.toolbar.setTitle(getString(R.string.title_cola_sync));
            } else if (id == R.id.perfilFragment) {
                binding.toolbar.setTitle(getString(R.string.title_perfil));
            } else if (id == R.id.gestionUsuariosFragment) {
                binding.toolbar.setTitle(getString(R.string.title_gestion_usuarios));
            }
            invalidateOptionsMenu();
            binding.toolbar.post(() -> {
                if (binding.toolbar.getOverflowIcon() != null) {
                    binding.toolbar.getOverflowIcon().setTint(ContextCompat.getColor(this, R.color.ecoruta_primary_dark));
                }
            });
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        return (navController != null && navController.navigateUp()) || super.onSupportNavigateUp();
    }

    public void navegarAMapaRuta(int rutaId) {
        if (navController == null) return;
        Bundle bundle = new Bundle();
        bundle.putInt("ruta_id", rutaId);
        // Mantener DetalleRutaFragment en el backstack para que al retroceder vuelva al detalle de la ruta iniciada
        NavOptions navOptions = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .build();
        navController.navigate(R.id.mapaRutaFragment, bundle, navOptions);
        if (binding != null && binding.bottomNavigationView != null) {
            MenuItem mapaItem = binding.bottomNavigationView.getMenu().findItem(R.id.mapaRutaFragment);
            if (mapaItem != null) {
                mapaItem.setChecked(true);
            }
        }
    }

    public void navegarARutas() {
        if (navController == null) return;
        if (!navController.popBackStack(R.id.rutasFragment, false)) {
            navController.navigate(R.id.rutasFragment, null,
                    new NavOptions.Builder().setLaunchSingleTop(true).build());
        }
        if (binding != null && binding.bottomNavigationView != null) {
            MenuItem rutasItem = binding.bottomNavigationView.getMenu().findItem(R.id.rutasFragment);
            if (rutasItem != null) {
                rutasItem.setChecked(true);
            }
        }
    }

    private void configurarBannerOfflineYSync() {
        EcoRutaDatabase.getInstance(this)
                .operacionPendienteDao()
                .contarPendientesLive()
                .observe(this, count -> {
                    pendientesActuales = count != null ? count : 0;
                    actualizarBanner();
                });

        binding.btnBannerSyncAhora.setOnClickListener(v -> {
            if (NetworkUtils.hayConexionInternet(this)) {
                SyncScheduler.programarSincronizacion(this);
            }
        });

        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    runOnUiThread(() -> {
                        actualizarBanner();
                        if (pendientesActuales > 0) {
                            SyncScheduler.programarSincronizacion(MenuActivity.this);
                        }
                    });
                }

                @Override
                public void onLost(@NonNull Network network) {
                    runOnUiThread(MenuActivity.this::actualizarBanner);
                }
            };
            connectivityManager.registerNetworkCallback(new NetworkRequest.Builder().build(), networkCallback);
        }
        actualizarBanner();
    }

    private void actualizarBanner() {
        boolean hayRed = NetworkUtils.hayConexionInternet(this);
        if (!hayRed && pendientesActuales > 0) {
            binding.bannerOfflineSync.setVisibility(View.VISIBLE);
            binding.txtBannerSync.setText(getString(R.string.banner_offline_pending, pendientesActuales));
            binding.btnBannerSyncAhora.setVisibility(View.GONE);
        } else if (!hayRed) {
            binding.bannerOfflineSync.setVisibility(View.VISIBLE);
            binding.txtBannerSync.setText(getString(R.string.banner_offline_cache));
            binding.btnBannerSyncAhora.setVisibility(View.GONE);
        } else if (pendientesActuales > 0) {
            binding.bannerOfflineSync.setVisibility(View.VISIBLE);
            binding.txtBannerSync.setText(getString(R.string.banner_online_recovered, pendientesActuales));
            binding.btnBannerSyncAhora.setVisibility(View.VISIBLE);
        } else {
            binding.bannerOfflineSync.setVisibility(View.GONE);
        }
    }

    /**
     * Reto R4: Navegación Deep Link al abrir una notificación FCM (primer o segundo plano).
     */
    private void procesarDeepLink(Intent intent) {
        if (intent == null || navController == null) return;

        String tipo = intent.getStringExtra(Config.EXTRA_DEEP_LINK_TIPO);
        if (tipo == null && intent.hasExtra("tipo")) {
            tipo = intent.getStringExtra("tipo");
        }
        if ("CUENTA_DESACTIVADA".equals(tipo)) {
            cerrarPorCuentaInactiva();
            return;
        }

        int idRuta = intent.getIntExtra(Config.EXTRA_ID_RUTA, 0);
        if (idRuta <= 0 && intent.hasExtra("id_ruta")) {
            try {
                idRuta = Integer.parseInt(String.valueOf(intent.getStringExtra("id_ruta")));
            } catch (Exception ignored) {}
        }

        if (idRuta > 0) {
            Bundle args = new Bundle();
            args.putInt("ruta_id", idRuta);
            if (tipo != null) args.putString("deep_link_tipo", tipo);

            NavOptions.Builder navBuilder = new NavOptions.Builder().setLaunchSingleTop(true);
            if (navController.getCurrentDestination() != null
                    && navController.getCurrentDestination().getId() == R.id.detalleRutaFragment) {
                navBuilder.setPopUpTo(R.id.detalleRutaFragment, true);
            }
            navController.navigate(R.id.detalleRutaFragment, args, navBuilder.build());

            intent.removeExtra(Config.EXTRA_ID_RUTA);
            intent.removeExtra("id_ruta");
            intent.removeExtra(Config.EXTRA_DEEP_LINK_TIPO);
            intent.removeExtra("tipo");
        } else if ("ESTADO_OPERARIO".equals(tipo) && sessionManager != null && "Supervisor".equalsIgnoreCase(sessionManager.getRol())) {
            navController.navigate(R.id.gestionUsuariosFragment);
            intent.removeExtra(Config.EXTRA_DEEP_LINK_TIPO);
            intent.removeExtra("tipo");
        }
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQUEST_NOTIFICATION_PERMISSION
                );
            }
        }
    }

    private void navegarATabPrincipal(int targetDestinationId) {
        if (navController == null) return;
        if (navController.getCurrentDestination() != null
                && navController.getCurrentDestination().getId() == targetDestinationId) {
            return;
        }

        // 1. Intentar hacer pop hasta el destino si ya existe en la pila de navegación
        boolean popped = false;
        try {
            popped = navController.popBackStack(targetDestinationId, false);
        } catch (Exception ignored) {
            popped = false;
        }

        // 2. Si no estaba en la pila, navegar asegurando popUpTo a rutasFragment (inicio)
        if (!popped) {
            NavOptions navOptions = new NavOptions.Builder()
                    .setPopUpTo(R.id.rutasFragment, false)
                    .setLaunchSingleTop(true)
                    .build();
            try {
                navController.navigate(targetDestinationId, null, navOptions);
            } catch (Exception e) {
                try {
                    navController.navigate(targetDestinationId);
                } catch (Exception ex) {
                    android.util.Log.e("MenuActivity", "Error al navegar a " + targetDestinationId, ex);
                }
            }
        }
    }

    private boolean estaEnBackStack(NavController controller, int destinationId) {
        if (controller == null) return false;
        try {
            controller.getBackStackEntry(destinationId);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @Override
    protected void onDestroy() {
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {}
        }
        super.onDestroy();
    }
}
