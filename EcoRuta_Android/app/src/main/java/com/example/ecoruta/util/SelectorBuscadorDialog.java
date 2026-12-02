package com.example.ecoruta.util;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.card.MaterialCardView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ecoruta.R;
import com.google.android.material.button.MaterialButton;

import java.util.List;

public class SelectorBuscadorDialog {

    public interface OnOpcionSeleccionadaListener {
        void onSeleccionada(OpcionSelector opcion);
    }

    public static void mostrar(
            Context context,
            String titulo,
            String subtitulo,
            String hintBusqueda,
            List<OpcionSelector> opciones,
            OnOpcionSeleccionadaListener listener
    ) {
        if (context == null) return;

        LayoutInflater inflater = LayoutInflater.from(context);
        View dialogView = inflater.inflate(R.layout.dialog_selector_buscador, null);

        View rootContenedor = dialogView.findViewById(R.id.rootContenedorSelector);
        TextView txtTitulo = dialogView.findViewById(R.id.txtTituloSelector);
        TextView txtSubtitulo = dialogView.findViewById(R.id.txtSubtituloSelector);
        TextView txtContador = dialogView.findViewById(R.id.txtContadorSelector);
        EditText txtBuscar = dialogView.findViewById(R.id.txtBuscarSelector);
        ImageButton btnLimpiar = dialogView.findViewById(R.id.btnLimpiarBusquedaSelector);
        ImageButton btnCerrar = dialogView.findViewById(R.id.btnCerrarSelector);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarSelector);
        RecyclerView rvOpciones = dialogView.findViewById(R.id.rvOpcionesSelector);
        LinearLayout layoutVacio = dialogView.findViewById(R.id.layoutVacioSelector);

        if (titulo != null) txtTitulo.setText(titulo);
        if (subtitulo != null) txtSubtitulo.setText(subtitulo);
        if (hintBusqueda != null) txtBuscar.setHint(hintBusqueda);

        int totalOriginal = opciones != null ? opciones.size() : 0;
        txtContador.setText(context.getString(R.string.selector_showing_all, totalOriginal));

        rvOpciones.setLayoutManager(new LinearLayoutManager(context));
        rvOpciones.setHasFixedSize(false);

        Dialog dialog = DialogKeyboardHelper.crearDialogoConRoot(
                context,
                rootContenedor != null ? rootContenedor : dialogView,
                true,
                16,
                12,
                36
        );

        SelectorBuscadorAdapter adapter = new SelectorBuscadorAdapter(opciones, opcion -> {
            DialogKeyboardHelper.ocultarTeclado(context, txtBuscar);
            dialog.dismiss();
            if (listener != null) {
                listener.onSeleccionada(opcion);
            }
        });
        rvOpciones.setAdapter(adapter);

        txtBuscar.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s != null ? s.toString() : "";
                btnLimpiar.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);

                int visibles = adapter.filtrar(query);
                if (visibles == 0) {
                    layoutVacio.setVisibility(View.VISIBLE);
                    rvOpciones.setVisibility(View.GONE);
                    txtContador.setText(context.getString(R.string.selector_matches_count, 0, totalOriginal));
                } else {
                    layoutVacio.setVisibility(View.GONE);
                    rvOpciones.setVisibility(View.VISIBLE);
                    txtContador.setText(context.getString(R.string.selector_matches_count, visibles, totalOriginal));
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        txtBuscar.setOnEditorActionListener((v, actionId, event) -> {
            boolean esEnter = event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE || esEnter) {
                DialogKeyboardHelper.ocultarTeclado(context, txtBuscar);
                txtBuscar.clearFocus();
                return true;
            }
            return false;
        });

        btnLimpiar.setOnClickListener(v -> txtBuscar.setText(""));

        btnCerrar.setOnClickListener(v -> dialog.dismiss());
        btnCancelar.setOnClickListener(v -> dialog.dismiss());

        dialog.setOnDismissListener(d -> DialogKeyboardHelper.ocultarTeclado(context, txtBuscar));

        dialog.setOnShowListener(d -> {
            txtBuscar.requestFocus();
            txtBuscar.postDelayed(() -> {
                InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(txtBuscar, InputMethodManager.SHOW_IMPLICIT);
                }
            }, 150);
        });

        dialog.show();
    }

    public static class SelectorTrigger {
        private final MaterialCardView cardView;
        private final TextView txtIcono;
        private final TextView txtEtiqueta;
        private final TextView txtValor;

        public SelectorTrigger(MaterialCardView cardView, TextView txtIcono, TextView txtEtiqueta, TextView txtValor) {
            this.cardView = cardView;
            this.txtIcono = txtIcono;
            this.txtEtiqueta = txtEtiqueta;
            this.txtValor = txtValor;
        }

        public MaterialCardView getView() {
            return cardView;
        }

        public void setValor(String texto) {
            txtValor.setText(texto);
            txtValor.setTextColor(ContextCompat.getColor(cardView.getContext(), R.color.ecoruta_text_primary));
        }

        public void setPlaceholder(String placeholder) {
            txtValor.setText(placeholder);
            txtValor.setTextColor(ContextCompat.getColor(cardView.getContext(), R.color.ecoruta_text_secondary));
        }

        public void setIcono(String icono) {
            txtIcono.setText(icono);
        }
    }

    public static SelectorTrigger crearTrigger(
            Context context,
            String icono,
            String etiqueta,
            String placeholder,
            View.OnClickListener onClickListener
    ) {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.ecoruta_card_background));
        card.setStrokeColor(ContextCompat.getColor(context, R.color.ecoruta_card_border));
        card.setStrokeWidth(2);
        card.setRadius(24);
        card.setCardElevation(0);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.topMargin = 8;
        lp.bottomMargin = 8;
        card.setLayoutParams(lp);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(24, 16, 20, 16);

        TextView tvIcon = new TextView(context);
        boolean hasIcon = icono != null && !icono.trim().isEmpty();
        if (hasIcon) {
            tvIcon.setText(icono);
            tvIcon.setTextSize(18);
            row.addView(tvIcon);
        }

        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpCol = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        lpCol.setMarginStart(hasIcon ? 16 : 4);
        lpCol.setMarginEnd(12);
        col.setLayoutParams(lpCol);

        TextView tvLabel = new TextView(context);
        tvLabel.setText(etiqueta != null ? etiqueta.toUpperCase() : "");
        tvLabel.setTextSize(11);
        tvLabel.setTextColor(ContextCompat.getColor(context, R.color.ecoruta_text_secondary));
        tvLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        col.addView(tvLabel);

        TextView tvValue = new TextView(context);
        tvValue.setText(placeholder != null ? placeholder : context.getString(R.string.selector_tap_to_search));
        tvValue.setTextSize(14);
        tvValue.setTextColor(ContextCompat.getColor(context, R.color.ecoruta_text_secondary));
        tvValue.setTypeface(null, android.graphics.Typeface.BOLD);
        tvValue.setPadding(0, 2, 0, 0);
        col.addView(tvValue);

        row.addView(col);

        ImageView ivSearch = new ImageView(context);
        ivSearch.setImageResource(R.drawable.buscar);
        ivSearch.setColorFilter(ContextCompat.getColor(context, R.color.ecoruta_primary));
        LinearLayout.LayoutParams lpIcon = new LinearLayout.LayoutParams(36, 36);
        ivSearch.setLayoutParams(lpIcon);
        row.addView(ivSearch);

        card.addView(row);
        card.setOnClickListener(onClickListener);

        return new SelectorTrigger(card, tvIcon, tvLabel, tvValue);
    }
}
