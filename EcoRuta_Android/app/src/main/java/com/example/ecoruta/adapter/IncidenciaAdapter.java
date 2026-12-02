package com.example.ecoruta.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ecoruta.R;
import com.example.ecoruta.data.model.Incidencia;
import com.example.ecoruta.databinding.ItemIncidenciaBinding;

import java.util.ArrayList;
import java.util.List;

public class IncidenciaAdapter extends RecyclerView.Adapter<IncidenciaAdapter.IncidenciaViewHolder> {

    public interface OnIncidenciaActionListener {
        void onVerEvidencia(String rutaArchivo);
        void onGestionarEstado(Incidencia incidencia);
    }

    private List<Incidencia> lista = new ArrayList<>();
    private final boolean puedeGestionar;
    private final OnIncidenciaActionListener listener;

    public IncidenciaAdapter(boolean puedeGestionar, OnIncidenciaActionListener listener) {
        this.puedeGestionar = puedeGestionar;
        this.listener = listener;
    }

    public void actualizarLista(List<Incidencia> nueva) {
        this.lista = nueva != null ? nueva : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public IncidenciaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemIncidenciaBinding binding = ItemIncidenciaBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new IncidenciaViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull IncidenciaViewHolder holder, int position) {
        holder.bind(lista.get(position));
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    class IncidenciaViewHolder extends RecyclerView.ViewHolder {
        private final ItemIncidenciaBinding binding;

        public IncidenciaViewHolder(ItemIncidenciaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Incidencia inc) {
            Context ctx = binding.getRoot().getContext();
            binding.txtTipoIncidencia.setText(com.example.ecoruta.util.Helper.traducirTipoIncidencia(ctx, inc.getTipo()));
            String rutaPrefijo = (inc.getCodigoRuta() != null && !inc.getCodigoRuta().trim().isEmpty())
                    ? (inc.getCodigoRuta().trim() + " · ")
                    : "";
            binding.txtMetaIncidencia.setText(
                    rutaPrefijo
                            + (inc.getNombrePunto() != null ? inc.getNombrePunto() : ctx.getString(R.string.title_point_info))
                            + " · " + inc.getNombreUsuario()
                            + " · " + inc.getFechaRegistro()
            );
            binding.txtDescripcionInc.setText(inc.getDescripcion());

            if (inc.getObservacionRevision() != null && !inc.getObservacionRevision().isEmpty()) {
                binding.txtObservacionRevision.setVisibility(View.VISIBLE);
                binding.txtObservacionRevision.setText(ctx.getString(R.string.prefix_control_observation, inc.getObservacionRevision()));
            } else {
                binding.txtObservacionRevision.setVisibility(View.GONE);
            }

            String estado = inc.getEstado() != null ? inc.getEstado() : "Registrada";
            int defaultStrokeWidthPx = (int) (1.0f * ctx.getResources().getDisplayMetrics().density + 0.5f);
            binding.cardIncidencia.setStrokeColor(ContextCompat.getColor(ctx, R.color.ecoruta_card_border));
            binding.cardIncidencia.setStrokeWidth(defaultStrokeWidthPx);

            int chipTextColor;
            int chipBgColor;
            String textoChip;

            if ("Resuelta".equalsIgnoreCase(estado)) {
                textoChip = ctx.getString(R.string.chip_status_resolved);
                chipTextColor = ContextCompat.getColor(ctx, R.color.ecoruta_available);
                chipBgColor = ContextCompat.getColor(ctx, R.color.ecoruta_available_bg);
            } else if ("Revisada".equalsIgnoreCase(estado)) {
                textoChip = ctx.getString(R.string.chip_status_in_review);
                chipTextColor = ContextCompat.getColor(ctx, R.color.ecoruta_progress);
                chipBgColor = ContextCompat.getColor(ctx, R.color.ecoruta_progress_bg);
            } else {
                textoChip = ctx.getString(R.string.chip_status_registered);
                chipTextColor = ContextCompat.getColor(ctx, R.color.ecoruta_danger);
                chipBgColor = ContextCompat.getColor(ctx, R.color.ecoruta_danger_bg);
            }

            binding.chipEstadoInc.setText(textoChip);
            binding.chipEstadoInc.setTextColor(chipTextColor);
            binding.chipEstadoInc.setChipBackgroundColor(ColorStateList.valueOf(chipBgColor));
            binding.chipEstadoInc.setChipStrokeColor(ColorStateList.valueOf(chipTextColor));
            binding.chipEstadoInc.setChipStrokeWidth(1.0f);

            boolean tieneEvidencia = inc.getEvidencias() != null && !inc.getEvidencias().isEmpty();
            binding.btnVerEvidencia.setVisibility(tieneEvidencia ? View.VISIBLE : View.GONE);
            if (tieneEvidencia) {
                String archivo = inc.getEvidencias().get(0).getRutaArchivo();
                binding.btnVerEvidencia.setOnClickListener(v -> listener.onVerEvidencia(archivo));
            }

            binding.btnGestionarInc.setVisibility(puedeGestionar ? View.VISIBLE : View.GONE);
            binding.btnGestionarInc.setOnClickListener(v -> listener.onGestionarEstado(inc));
        }
    }
}
