package com.example.ecoruta.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ecoruta.R;
import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.databinding.ItemRutaBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RutaAdapter extends RecyclerView.Adapter<RutaAdapter.RutaViewHolder> {

    private List<Ruta> listaRutas = new ArrayList<>();
    private final OnRutaClickListener listener;

    public interface OnRutaClickListener {
        void onRutaClick(Ruta ruta);
    }

    public RutaAdapter(OnRutaClickListener listener) {
        this.listener = listener;
    }

    public void actualizarLista(List<Ruta> rutas) {
        this.listaRutas = rutas != null ? rutas : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RutaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRutaBinding binding = ItemRutaBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new RutaViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RutaViewHolder holder, int position) {
        holder.bind(listaRutas.get(position));
    }

    @Override
    public int getItemCount() {
        return listaRutas.size();
    }

    class RutaViewHolder extends RecyclerView.ViewHolder {
        private final ItemRutaBinding binding;

        public RutaViewHolder(ItemRutaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Ruta ruta) {
            Context ctx = binding.getRoot().getContext();
            binding.txtCodigo.setText(ruta.getCodigo());
            binding.txtFechaTurno.setText(ruta.getFecha() + " · " + com.example.ecoruta.util.Helper.traducirTurno(ctx, ruta.getTurno()));
            binding.txtOperario.setText(ctx.getString(R.string.prefix_operator, ruta.getNombreOperario()));
            binding.txtVehiculo.setText(ctx.getString(R.string.prefix_vehicle, ruta.getPlacaVehiculo()
                    + (ruta.getTipoVehiculo() != null ? " (" + ruta.getTipoVehiculo() + ")" : "")));

            int porcentaje = Math.round(ruta.getPorcentajeAvance());
            binding.txtPorcentaje.setText(String.format(Locale.getDefault(), "%d%%", porcentaje));
            binding.progressRuta.setProgress(porcentaje);
            binding.chipPuntos.setText(ruta.getPuntosAtendidos() + "/" + ruta.getTotalPuntos());

            String estado = ruta.getEstado() != null ? ruta.getEstado() : "Programada";
            binding.chipEstado.setText(com.example.ecoruta.util.Helper.traducirEstadoRuta(ctx, estado));
            aplicarEstiloEstado(ctx, estado);

            binding.getRoot().setOnClickListener(v -> listener.onRutaClick(ruta));
        }

        private void aplicarEstiloEstado(Context ctx, String estado) {
            int textColor;
            int bgColor;
            switch (estado) {
                case "En curso":
                    textColor = ContextCompat.getColor(ctx, R.color.ecoruta_progress);
                    bgColor = ContextCompat.getColor(ctx, R.color.ecoruta_progress_bg);
                    break;
                case "Finalizada":
                    textColor = ContextCompat.getColor(ctx, R.color.ecoruta_available);
                    bgColor = ContextCompat.getColor(ctx, R.color.ecoruta_available_bg);
                    break;
                case "Observada":
                    textColor = ContextCompat.getColor(ctx, R.color.ecoruta_danger);
                    bgColor = ContextCompat.getColor(ctx, R.color.ecoruta_danger_bg);
                    break;
                default:
                    textColor = ContextCompat.getColor(ctx, R.color.ecoruta_pending);
                    bgColor = ContextCompat.getColor(ctx, R.color.ecoruta_pending_bg);
                    break;
            }
            binding.chipEstado.setTextColor(textColor);
            binding.chipEstado.setChipBackgroundColor(ColorStateList.valueOf(bgColor));
        }
    }
}
