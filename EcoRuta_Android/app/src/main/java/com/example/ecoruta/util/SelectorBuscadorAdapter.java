package com.example.ecoruta.util;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ecoruta.R;

import java.util.ArrayList;
import java.util.List;

public class SelectorBuscadorAdapter extends RecyclerView.Adapter<SelectorBuscadorAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(OpcionSelector opcion);
    }

    private final List<OpcionSelector> listaCompleta;
    private final List<OpcionSelector> listaFiltrada;
    private final OnItemClickListener listener;

    public SelectorBuscadorAdapter(List<OpcionSelector> opciones, OnItemClickListener listener) {
        this.listaCompleta = new ArrayList<>(opciones != null ? opciones : new ArrayList<>());
        this.listaFiltrada = new ArrayList<>(this.listaCompleta);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_selector_opcion, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        OpcionSelector item = listaFiltrada.get(position);
        if (item.getIcono() != null && !item.getIcono().trim().isEmpty()) {
            holder.txtIcono.setText(item.getIcono());
            if (holder.layoutIcono != null) holder.layoutIcono.setVisibility(View.VISIBLE);
        } else {
            if (holder.layoutIcono != null) holder.layoutIcono.setVisibility(View.GONE);
        }
        holder.txtTitulo.setText(item.getTitulo());
        holder.txtSubtitulo.setText(item.getSubtitulo());

        if (item.getBadge() != null && !item.getBadge().trim().isEmpty()) {
            holder.txtBadge.setText(item.getBadge());
            holder.txtBadge.setVisibility(View.VISIBLE);
            Context ctx = holder.itemView.getContext();
            if (item.getBadgeTextColorRes() != null && item.getBadgeBgColorRes() != null) {
                int textColor = ContextCompat.getColor(ctx, item.getBadgeTextColorRes());
                int bgColor = ContextCompat.getColor(ctx, item.getBadgeBgColorRes());
                float radiusPx = 12f * ctx.getResources().getDisplayMetrics().density;
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(bgColor);
                bg.setCornerRadius(radiusPx);
                holder.txtBadge.setBackground(bg);
                holder.txtBadge.setTextColor(textColor);
            } else {
                holder.txtBadge.setBackgroundResource(R.drawable.bg_badge_orden);
                holder.txtBadge.setTextColor(ContextCompat.getColor(ctx, R.color.white));
            }
        } else {
            holder.txtBadge.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return listaFiltrada.size();
    }

    public int filtrar(String query) {
        listaFiltrada.clear();
        if (query == null || query.trim().isEmpty()) {
            listaFiltrada.addAll(listaCompleta);
        } else {
            for (OpcionSelector op : listaCompleta) {
                if (op.coincideCon(query)) {
                    listaFiltrada.add(op);
                }
            }
        }
        notifyDataSetChanged();
        return listaFiltrada.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final View layoutIcono;
        final TextView txtIcono;
        final TextView txtTitulo;
        final TextView txtSubtitulo;
        final TextView txtBadge;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutIcono = itemView.findViewById(R.id.layoutIconoOpcion);
            txtIcono = itemView.findViewById(R.id.txtIconoOpcion);
            txtTitulo = itemView.findViewById(R.id.txtTituloOpcion);
            txtSubtitulo = itemView.findViewById(R.id.txtSubtituloOpcion);
            txtBadge = itemView.findViewById(R.id.txtBadgeOpcion);
        }
    }
}
