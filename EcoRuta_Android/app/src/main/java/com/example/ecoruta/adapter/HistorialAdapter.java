package com.example.ecoruta.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ecoruta.data.model.HistorialRuta;
import com.example.ecoruta.databinding.ItemHistorialBinding;

import java.util.ArrayList;
import java.util.List;

public class HistorialAdapter extends RecyclerView.Adapter<HistorialAdapter.HistorialViewHolder> {

    private List<HistorialRuta> lista = new ArrayList<>();

    public void actualizarLista(List<HistorialRuta> nueva) {
        this.lista = nueva != null ? nueva : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistorialViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemHistorialBinding binding = ItemHistorialBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new HistorialViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull HistorialViewHolder holder, int position) {
        holder.bind(lista.get(position));
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class HistorialViewHolder extends RecyclerView.ViewHolder {
        private final ItemHistorialBinding binding;

        public HistorialViewHolder(ItemHistorialBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(HistorialRuta h) {
            String anterior = h.getEstadoAnterior() != null ? h.getEstadoAnterior() : "—";
            binding.txtCambioEstado.setText(anterior + " → " + h.getEstadoNuevo());
            binding.txtUsuarioFecha.setText(
                    h.getUsuarioNombre() + " (" + h.getUsuarioRol() + ") · " + h.getFechaRegistro());
            binding.txtComentarioHistorial.setText(h.getComentario() != null ? h.getComentario() : "");
        }
    }
}
