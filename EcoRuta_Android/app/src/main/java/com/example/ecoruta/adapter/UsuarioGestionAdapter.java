package com.example.ecoruta.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ecoruta.R;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.databinding.ItemUsuarioGestionBinding;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class UsuarioGestionAdapter extends RecyclerView.Adapter<UsuarioGestionAdapter.UsuarioViewHolder> {

    public interface OnUsuarioActionListener {
        // Interfaz conservada para compatibilidad
    }

    private final List<Usuario> listaOriginal = new ArrayList<>();
    private final List<Usuario> listaFiltrada = new ArrayList<>();
    private final OnUsuarioActionListener listener;
    private final LruCache<Integer, Bitmap> cacheFotos = new LruCache<>(60);
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private String ultimoQuery = "";
    private String ultimoRol = "Todos";
    private String ultimoEstado = "Todos";

    public UsuarioGestionAdapter() {
        this(null);
    }

    public UsuarioGestionAdapter(OnUsuarioActionListener listener) {
        this.listener = listener;
    }

    public void setUsuarios(List<Usuario> usuarios) {
        this.listaOriginal.clear();
        if (usuarios != null) {
            this.listaOriginal.addAll(usuarios);
        }
        aplicarFiltrosInternos();
    }

    public void filtrar(String query, String filtroRol, String filtroEstado) {
        this.ultimoQuery = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        this.ultimoRol = filtroRol != null ? filtroRol.trim() : "Todos";
        this.ultimoEstado = filtroEstado != null ? filtroEstado.trim() : "Todos";
        aplicarFiltrosInternos();
    }

    private void aplicarFiltrosInternos() {
        listaFiltrada.clear();
        for (Usuario u : listaOriginal) {
            // Filtro por Rol
            if (!"Todos".equalsIgnoreCase(ultimoRol) && !ultimoRol.isEmpty()) {
                if (!ultimoRol.equalsIgnoreCase(u.getRol())) {
                    continue;
                }
            }

            // Filtro por Estado
            if ("Activos".equalsIgnoreCase(ultimoEstado) && !u.isActivo()) {
                continue;
            }
            if ("Inactivos".equalsIgnoreCase(ultimoEstado) && u.isActivo()) {
                continue;
            }

            // Filtro por Texto de Búsqueda (nombre o correo)
            if (!ultimoQuery.isEmpty()) {
                String nom = u.getNombre().toLowerCase(Locale.ROOT);
                String cor = u.getCorreo().toLowerCase(Locale.ROOT);
                if (!nom.contains(ultimoQuery) && !cor.contains(ultimoQuery)) {
                    continue;
                }
            }

            listaFiltrada.add(u);
        }
        notifyDataSetChanged();
    }

    public void invalidarFotoCache(int usuarioId) {
        cacheFotos.remove(usuarioId);
        notifyDataSetChanged();
    }

    public void actualizarUsuario(int usuarioId, Usuario usuarioActualizado) {
        for (int i = 0; i < listaOriginal.size(); i++) {
            if (listaOriginal.get(i).getUsuarioId() == usuarioId) {
                listaOriginal.set(i, usuarioActualizado);
                break;
            }
        }
        aplicarFiltrosInternos();
    }

    public int getTotalUsuarios() {
        return listaOriginal.size();
    }

    public int getActivosCount() {
        int c = 0;
        for (Usuario u : listaOriginal) {
            if (u.isActivo()) c++;
        }
        return c;
    }

    public int getInactivosCount() {
        int c = 0;
        for (Usuario u : listaOriginal) {
            if (!u.isActivo()) c++;
        }
        return c;
    }

    @NonNull
    @Override
    public UsuarioViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemUsuarioGestionBinding binding = ItemUsuarioGestionBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        );
        return new UsuarioViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull UsuarioViewHolder holder, int position) {
        holder.bind(listaFiltrada.get(position));
    }

    @Override
    public int getItemCount() {
        return listaFiltrada.size();
    }

    class UsuarioViewHolder extends RecyclerView.ViewHolder {
        private final ItemUsuarioGestionBinding binding;

        public UsuarioViewHolder(ItemUsuarioGestionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Usuario usuario) {
            Context context = itemView.getContext();
            binding.txtNombreUsuario.setText(usuario.getNombre());
            binding.txtCorreoUsuario.setText(usuario.getCorreo());

            String fecha = usuario.getFechaRegistro();
            if (fecha != null && !fecha.isEmpty()) {
                binding.txtFechaRegistro.setText(context.getString(R.string.prefix_registered_date, fecha));
                binding.txtFechaRegistro.setVisibility(ViewGroup.VISIBLE);
            } else {
                binding.txtFechaRegistro.setVisibility(ViewGroup.GONE);
            }

            // Chip de Rol
            String rol = usuario.getRol();
            binding.chipRolUsuario.setText(com.example.ecoruta.util.Helper.traducirRol(context, rol).toUpperCase(Locale.ROOT));
            if ("Supervisor".equalsIgnoreCase(rol)) {
                binding.chipRolUsuario.setTextColor(ContextCompat.getColor(context, R.color.ecoruta_primary_dark));
                binding.chipRolUsuario.setChipBackgroundColor(ColorStateList.valueOf(Color.parseColor("#E8F5E9")));
            } else if ("Operario".equalsIgnoreCase(rol)) {
                binding.chipRolUsuario.setTextColor(Color.parseColor("#00695C"));
                binding.chipRolUsuario.setChipBackgroundColor(ColorStateList.valueOf(Color.parseColor("#E0F2F1")));
            } else if ("Fiscalizador".equalsIgnoreCase(rol)) {
                binding.chipRolUsuario.setTextColor(Color.parseColor("#B78103"));
                binding.chipRolUsuario.setChipBackgroundColor(ColorStateList.valueOf(Color.parseColor("#FFF8E1")));
            } else {
                binding.chipRolUsuario.setTextColor(ContextCompat.getColor(context, R.color.ecoruta_text_secondary));
                binding.chipRolUsuario.setChipBackgroundColor(ColorStateList.valueOf(Color.parseColor("#EEEEEE")));
            }

            // Chip de Estado (Activo / Inactivo) - Solo Lectura (Supervisor no puede dar de baja)
            boolean activo = usuario.isActivo();
            binding.chipEstadoUsuario.setText(activo ? context.getString(R.string.label_estado_activo).toUpperCase(Locale.ROOT) : context.getString(R.string.label_estado_inactivo).toUpperCase(Locale.ROOT));
            if (activo) {
                binding.chipEstadoUsuario.setTextColor(ContextCompat.getColor(context, R.color.ecoruta_primary_dark));
                binding.chipEstadoUsuario.setChipBackgroundColor(ColorStateList.valueOf(Color.parseColor("#E8F5E9")));
            } else {
                binding.chipEstadoUsuario.setTextColor(ContextCompat.getColor(context, R.color.ecoruta_danger));
                binding.chipEstadoUsuario.setChipBackgroundColor(ColorStateList.valueOf(Color.parseColor("#FFEBEE")));
            }

            // Carga de Foto de Perfil (visualización)
            cargarFotoPerfil(usuario);
        }

        private void cargarFotoPerfil(Usuario usuario) {
            int userId = usuario.getUsuarioId();
            binding.imgFotoUsuario.setTag(userId);

            // Asignar avatar por defecto según rol
            int defaultAvatar = R.drawable.ic_avatar_default;
            String rol = usuario.getRol();
            if ("Operario".equalsIgnoreCase(rol)) {
                defaultAvatar = R.drawable.ic_avatar_operario;
            } else if ("Supervisor".equalsIgnoreCase(rol)) {
                defaultAvatar = R.drawable.ic_avatar_supervisor;
            } else if ("Fiscalizador".equalsIgnoreCase(rol)) {
                defaultAvatar = R.drawable.ic_avatar_fiscalizador;
            }
            binding.imgFotoUsuario.setImageResource(defaultAvatar);

            // Verificar si está en caché en memoria
            Bitmap cached = cacheFotos.get(userId);
            if (cached != null) {
                binding.imgFotoUsuario.setImageBitmap(cached);
                return;
            }

            // Descarga remota asíncrona
            RetrofitClient.createService().obtenerFotoUsuario(userId).enqueue(new Callback<ResponseBody>() {
                @Override
                public void onResponse(@NonNull Call<ResponseBody> call, @NonNull Response<ResponseBody> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        executor.execute(() -> {
                            try {
                                InputStream stream = response.body().byteStream();
                                Bitmap bitmap = BitmapFactory.decodeStream(stream);
                                if (bitmap != null) {
                                    cacheFotos.put(userId, bitmap);
                                    mainHandler.post(() -> {
                                        Object currentTag = binding.imgFotoUsuario.getTag();
                                        if (currentTag instanceof Integer && (Integer) currentTag == userId) {
                                            binding.imgFotoUsuario.setImageBitmap(bitmap);
                                        }
                                    });
                                }
                            } catch (Exception ignored) {}
                        });
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                    // Mantiene el avatar por defecto asignado previamente
                }
            });
        }
    }
}
