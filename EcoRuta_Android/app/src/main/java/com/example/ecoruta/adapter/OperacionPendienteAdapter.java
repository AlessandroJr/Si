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
import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.databinding.ItemOperacionPendienteBinding;

import java.util.ArrayList;
import java.util.List;

public class OperacionPendienteAdapter extends RecyclerView.Adapter<OperacionPendienteAdapter.OpViewHolder> {

    private List<OperacionPendienteEntity> lista = new ArrayList<>();

    public void actualizarLista(List<OperacionPendienteEntity> nueva) {
        this.lista = nueva != null ? nueva : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OpViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemOperacionPendienteBinding binding = ItemOperacionPendienteBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new OpViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull OpViewHolder holder, int position) {
        holder.bind(lista.get(position));
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class OpViewHolder extends RecyclerView.ViewHolder {
        private final ItemOperacionPendienteBinding binding;

        public OpViewHolder(ItemOperacionPendienteBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(OperacionPendienteEntity op) {
            Context ctx = binding.getRoot().getContext();
            boolean esAtencion = OperacionPendienteEntity.TIPO_ATENDER_PUNTO.equals(op.getTipoOperacion());
            boolean esInicioRuta = OperacionPendienteEntity.TIPO_INICIAR_RUTA.equals(op.getTipoOperacion());
            boolean esFinRuta = OperacionPendienteEntity.TIPO_FINALIZAR_RUTA.equals(op.getTipoOperacion());
            if (esFinRuta) {
                binding.txtTipoOp.setText(ctx.getString(R.string.title_finalizar_ruta_op, (op.getNombrePunto() != null ? op.getNombrePunto() : "#" + op.getIdRuta())));
            } else if (esInicioRuta) {
                binding.txtTipoOp.setText(ctx.getString(R.string.title_iniciar_ruta_op, (op.getNombrePunto() != null ? op.getNombrePunto() : "#" + op.getIdRuta())));
            } else if (esAtencion) {
                binding.txtTipoOp.setText(ctx.getString(R.string.title_atender_punto) + " · " + (op.getNombrePunto() != null ? op.getNombrePunto() : "#" + op.getRutaPuntoId()));
            } else {
                binding.txtTipoOp.setText(ctx.getString(R.string.btn_incidencia) + " (" + com.example.ecoruta.util.Helper.traducirTipoIncidencia(ctx, op.getTipoIncidencia()) + ") · " + (op.getNombrePunto() != null ? op.getNombrePunto() : ""));
            }

            binding.txtDetalleOp.setText(ctx.getString(R.string.prefix_created, op.getFechaCreacion()) + " · #" + op.getIntentos());

            String estado = op.getEstadoSync() != null ? op.getEstadoSync() : OperacionPendienteEntity.SYNC_PENDIENTE;
            if (OperacionPendienteEntity.SYNC_SINCRONIZADO.equals(estado)) {
                binding.chipEstadoSync.setText(ctx.getString(R.string.sync_status_synced));
                binding.chipEstadoSync.setTextColor(ContextCompat.getColor(ctx, R.color.ecoruta_available));
                binding.chipEstadoSync.setChipBackgroundColor(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.ecoruta_available_bg)));
            } else if (OperacionPendienteEntity.SYNC_ERROR.equals(estado)) {
                binding.chipEstadoSync.setText(ctx.getString(R.string.sync_status_failed));
                binding.chipEstadoSync.setTextColor(ContextCompat.getColor(ctx, R.color.ecoruta_danger));
                binding.chipEstadoSync.setChipBackgroundColor(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.ecoruta_danger_bg)));
            } else {
                binding.chipEstadoSync.setText(ctx.getString(R.string.sync_status_pending));
                binding.chipEstadoSync.setTextColor(ContextCompat.getColor(ctx, R.color.ecoruta_progress));
                binding.chipEstadoSync.setChipBackgroundColor(
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.ecoruta_progress_bg)));
            }

            if (op.getUltimoError() != null && !op.getUltimoError().isEmpty()) {
                binding.txtErrorOp.setVisibility(View.VISIBLE);
                binding.txtErrorOp.setText(ctx.getString(R.string.prefix_detail, op.getUltimoError()));
            } else {
                binding.txtErrorOp.setVisibility(View.GONE);
            }
        }
    }
}
