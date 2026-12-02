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
import com.example.ecoruta.data.model.PuntoRuta;
import com.example.ecoruta.databinding.ItemPuntoRutaBinding;
import com.example.ecoruta.util.LocationUtils;

import java.util.ArrayList;
import java.util.List;

public class PuntoRutaAdapter extends RecyclerView.Adapter<PuntoRutaAdapter.PuntoViewHolder> {

    public interface OnPuntoActionListener {
        void onComoLlegar(PuntoRuta punto);
        void onAtender(PuntoRuta punto);
        void onIncidencia(PuntoRuta punto);
        void onVerEvidencia(PuntoRuta punto);
    }

    private List<PuntoRuta> puntos = new ArrayList<>();
    private final OnPuntoActionListener listener;
    private final boolean esOperario;
    private boolean rutaFinalizada = false;
    private String estadoRuta = "Programada";
    private Double latActual = null;
    private Double lonActual = null;

    public PuntoRutaAdapter(boolean esOperario, OnPuntoActionListener listener) {
        this.esOperario = esOperario;
        this.listener = listener;
    }

    public void setEstadoRuta(String estadoRuta) {
        this.estadoRuta = estadoRuta != null ? estadoRuta : "Programada";
        this.rutaFinalizada = "Finalizada".equalsIgnoreCase(this.estadoRuta) || "Observada".equalsIgnoreCase(this.estadoRuta);
        notifyDataSetChanged();
    }

    public void setRutaFinalizada(boolean finalizada) {
        this.rutaFinalizada = finalizada;
        notifyDataSetChanged();
    }

    public static String obtenerEtiquetaSecuencia(Context ctx, int orden, int total) {
        if (ctx == null) {
            return obtenerEtiquetaSecuencia(orden, total);
        }
        if (orden <= 1) {
            return ctx.getString(R.string.seq_start);
        }
        if (total > 1 && orden == total) {
            return ctx.getString(R.string.seq_end, orden);
        }
        return ctx.getString(R.string.seq_stop, orden);
    }

    public static String obtenerEtiquetaSecuencia(int orden, int total) {
        if (orden <= 1) {
            return "1° · Inicio";
        }
        if (total > 1 && orden == total) {
            return orden + "° · Fin de Ruta";
        }
        switch (orden) {
            case 2: return "2° · Segundo";
            case 3: return "3° · Tercero";
            case 4: return "4° · Cuarto";
            case 5: return "5° · Quinto";
            case 6: return "6° · Sexto";
            case 7: return "7° · Séptimo";
            case 8: return "8° · Octavo";
            case 9: return "9° · Noveno";
            case 10: return "10° · Décimo";
            default: return orden + "° · Parada";
        }
    }

    public void actualizarLista(List<PuntoRuta> nuevaLista) {
        this.puntos = nuevaLista != null ? nuevaLista : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void actualizarUbicacionActual(Double lat, Double lon) {
        this.latActual = lat;
        this.lonActual = lon;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PuntoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPuntoRutaBinding binding = ItemPuntoRutaBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new PuntoViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull PuntoViewHolder holder, int position) {
        holder.bind(puntos.get(position));
    }

    @Override
    public int getItemCount() {
        return puntos.size();
    }

    class PuntoViewHolder extends RecyclerView.ViewHolder {
        private final ItemPuntoRutaBinding binding;

        public PuntoViewHolder(ItemPuntoRutaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(PuntoRuta punto) {
            Context ctx = binding.getRoot().getContext();
            String seq = obtenerEtiquetaSecuencia(ctx, punto.getOrden(), puntos.size());
            binding.txtOrden.setText(String.valueOf(punto.getOrden()));
            binding.txtSecuencia.setText(seq);
            binding.txtNombrePunto.setText("[" + seq + "] " + punto.getNombrePunto());
            binding.txtDireccionPunto.setText(punto.getDireccion());

            String distanciaStr = "—";
            if (latActual != null && lonActual != null) {
                double metros = LocationUtils.calcularDistanciaMetros(
                        latActual, lonActual, punto.getLatitud(), punto.getLongitud()
                );
                distanciaStr = LocationUtils.formatearDistancia(metros);
            }
            if (esOperario) {
                binding.txtDistanciaPunto.setText(ctx.getString(R.string.prefix_distance, distanciaStr));
                binding.btnVerQr.setVisibility(View.GONE);
                binding.btnVerQr.setOnClickListener(null);
            } else {
                binding.txtDistanciaPunto.setText(ctx.getString(R.string.prefix_qr, punto.getCodigoQr())
                        + " · " + ctx.getString(R.string.prefix_distance, distanciaStr));
                binding.btnVerQr.setVisibility(View.VISIBLE);
                binding.btnVerQr.setOnClickListener(v ->
                        com.example.ecoruta.util.QrUtils.mostrarDialogoQr(ctx, punto.getNombrePunto(), punto.getDireccion(), punto.getCodigoQr()));
            }
            binding.txtDistanciaPunto.setOnClickListener(null);
            binding.txtDistanciaPunto.setClickable(false);

            String estado = punto.getEstado() != null ? punto.getEstado() : "Pendiente";
            binding.chipEstadoPunto.setText(com.example.ecoruta.util.Helper.traducirEstadoPunto(ctx, estado));
            aplicarEstilo(ctx, estado);

            boolean pendiente = "Pendiente".equalsIgnoreCase(estado);
            boolean atendido = "Atendido".equalsIgnoreCase(estado);
            boolean esProgramada = "Programada".equalsIgnoreCase(estadoRuta);
            boolean accionesHabilitadas = !rutaFinalizada;

            // Validación visual de secuencia de recolección
            boolean tienePuntosPreviosPendientes = false;
            PuntoRuta previoPendiente = null;
            if (pendiente) {
                for (PuntoRuta p : puntos) {
                    if (p.getOrden() < punto.getOrden() && "Pendiente".equalsIgnoreCase(p.getEstado())) {
                        tienePuntosPreviosPendientes = true;
                        previoPendiente = p;
                        break;
                    }
                }
            }

            if (esOperario && pendiente && accionesHabilitadas) {
                binding.btnAtenderPunto.setVisibility(View.VISIBLE);
                binding.btnIncidenciaPunto.setVisibility(View.VISIBLE);

                if (esProgramada) {
                    // Recorrido aún no inicia: tanto atender como reportar incidencia quedan inhabilitados
                    binding.btnAtenderPunto.setEnabled(false);
                    binding.btnAtenderPunto.setAlpha(0.40f);
                    binding.btnAtenderPunto.setText(ctx.getString(R.string.status_start_to_attend));
                    binding.btnAtenderPunto.setIcon(null);
                    binding.btnAtenderPunto.setBackgroundTintList(ColorStateList.valueOf(
                            ContextCompat.getColor(ctx, R.color.ecoruta_card_border)
                    ));
                    binding.btnAtenderPunto.setTextColor(
                            ContextCompat.getColor(ctx, R.color.ecoruta_text_secondary)
                    );

                    binding.btnIncidenciaPunto.setEnabled(false);
                    binding.btnIncidenciaPunto.setAlpha(0.40f);
                    binding.btnIncidenciaPunto.setText(ctx.getString(R.string.status_unstarted));
                    binding.btnIncidenciaPunto.setIcon(null);
                    binding.btnIncidenciaPunto.setStrokeColor(ColorStateList.valueOf(
                            ContextCompat.getColor(ctx, R.color.ecoruta_card_border)
                    ));
                    binding.btnIncidenciaPunto.setTextColor(
                            ContextCompat.getColor(ctx, R.color.ecoruta_text_secondary)
                    );
                } else {
                    // Recorrido en curso: botones habilitados según secuencia
                    binding.btnIncidenciaPunto.setEnabled(true);
                    binding.btnIncidenciaPunto.setAlpha(1.0f);
                    binding.btnIncidenciaPunto.setText(ctx.getString(R.string.btn_incidencia));
                    binding.btnIncidenciaPunto.setIconResource(R.drawable.ic_warning);
                    binding.btnIncidenciaPunto.setIconTint(ColorStateList.valueOf(
                            ContextCompat.getColor(ctx, R.color.ecoruta_danger)
                    ));
                    binding.btnIncidenciaPunto.setStrokeColor(ColorStateList.valueOf(
                            ContextCompat.getColor(ctx, R.color.ecoruta_danger)
                    ));
                    binding.btnIncidenciaPunto.setTextColor(
                            ContextCompat.getColor(ctx, R.color.ecoruta_danger)
                    );

                    if (tienePuntosPreviosPendientes && previoPendiente != null) {
                        binding.btnAtenderPunto.setEnabled(true);
                        binding.btnAtenderPunto.setAlpha(1.0f);
                        binding.btnAtenderPunto.setText(ctx.getString(R.string.status_previous_stop_pending, previoPendiente.getOrden()));
                        binding.btnAtenderPunto.setBackgroundTintList(ColorStateList.valueOf(
                                ContextCompat.getColor(ctx, R.color.ecoruta_pending_bg_yellow)
                        ));
                        binding.btnAtenderPunto.setTextColor(
                                ContextCompat.getColor(ctx, R.color.ecoruta_pending_yellow_text)
                        );
                        binding.btnAtenderPunto.setIcon(null);
                    } else {
                        binding.btnAtenderPunto.setEnabled(true);
                        binding.btnAtenderPunto.setAlpha(1.0f);
                        binding.btnAtenderPunto.setText(ctx.getString(R.string.btn_scan_and_attend));
                        binding.btnAtenderPunto.setBackgroundTintList(ColorStateList.valueOf(
                                ContextCompat.getColor(ctx, R.color.ecoruta_primary)
                        ));
                        binding.btnAtenderPunto.setTextColor(ContextCompat.getColor(ctx, R.color.white));
                        binding.btnAtenderPunto.setIconResource(R.drawable.ic_qr);
                        binding.btnAtenderPunto.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.white)));
                    }
                }
            } else {
                binding.btnAtenderPunto.setVisibility(View.GONE);
                binding.btnIncidenciaPunto.setVisibility(View.GONE);
            }

            binding.btnVerEvidencia.setVisibility(atendido ? View.VISIBLE : View.GONE);

            binding.btnComoLlegar.setOnClickListener(v -> listener.onComoLlegar(punto));
            binding.btnAtenderPunto.setOnClickListener(v -> listener.onAtender(punto));
            binding.btnIncidenciaPunto.setOnClickListener(v -> listener.onIncidencia(punto));
            binding.btnVerEvidencia.setOnClickListener(v -> listener.onVerEvidencia(punto));
        }

        private void aplicarEstilo(Context ctx, String estado) {
            int textColor;
            int bgColor;
            if ("Atendido".equalsIgnoreCase(estado)) {
                textColor = ContextCompat.getColor(ctx, R.color.ecoruta_available);
                bgColor = ContextCompat.getColor(ctx, R.color.ecoruta_available_bg);
            } else if ("Con Incidencia".equalsIgnoreCase(estado)) {
                textColor = ContextCompat.getColor(ctx, R.color.ecoruta_danger);
                bgColor = ContextCompat.getColor(ctx, R.color.ecoruta_danger_bg);
            } else {
                textColor = ContextCompat.getColor(ctx, R.color.ecoruta_pending_yellow_text);
                bgColor = ContextCompat.getColor(ctx, R.color.ecoruta_pending_bg_yellow);
            }
            binding.chipEstadoPunto.setTextColor(textColor);
            binding.chipEstadoPunto.setChipBackgroundColor(ColorStateList.valueOf(bgColor));
        }
    }
}
