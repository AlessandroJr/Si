package com.example.ecoruta.util;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.ecoruta.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

/**
 * Helper centralizado para que todos los diálogos de formularios y selectores de EcoRuta
 * reaccionen de forma confiable al teclado (IME) y barras del sistema en todas las versiones
 * de Android (API 24-37), incluso al abrir un diálogo encima de otro diálogo.
 */
public class DialogKeyboardHelper {

    public interface OnConfirmarClickListener {
        void onConfirmar(Dialog dialog, MaterialButton btnPositivo);
    }

    /**
     * Crea un Dialog full-screen translúcido con fondo atenuado sobre un rootContenedor existente
     * (por ejemplo, dialog_selector_buscador.xml o dialog_editar_usuario.xml).
     */
    public static Dialog crearDialogoConRoot(
            Context context,
            View rootContenedor,
            boolean cancelable,
            int padHDp,
            int padVTecladoDp,
            int padVNormalDp
    ) {
        Dialog dialog = new Dialog(context, R.style.EcoRutaSelectorDialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(rootContenedor);
        dialog.setCancelable(cancelable);
        dialog.setCanceledOnTouchOutside(cancelable);

        configurarVentanaYTeclado(context, dialog, rootContenedor, cancelable, padHDp, padVTecladoDp, padVNormalDp);
        return dialog;
    }

    /**
     * Envuelve una vista de formulario ya existente (como dialog_formulario_nuevo_vehiculo.xml
     * o dialog_formulario_nuevo_punto.xml) en una tarjeta modal adaptable al teclado.
     */
    public static Dialog envolverEnDialogoTarjeta(Context context, View contenido, boolean cancelable) {
        FrameLayout root = new FrameLayout(context);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setClickable(true);
        root.setFocusable(true);

        MaterialCardView card = crearTarjetaBase(context, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.addView(contenido);
        root.addView(card);

        return crearDialogoConRoot(context, root, cancelable, 16, 12, 24);
    }

    /**
     * Crea un diálogo modal con título fijo, contenido desplazable y botones de acción fijos
     * que nunca quedan tapados por el teclado.
     */
    public static Dialog crearDialogoFormulario(
            Context context,
            String titulo,
            View contenido,
            String textoPositivo,
            String textoNegativo,
            boolean llenarAlto,
            boolean cancelable,
            OnConfirmarClickListener onConfirmar
    ) {
        FrameLayout root = new FrameLayout(context);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setClickable(true);
        root.setFocusable(true);

        int cardHeight = llenarAlto
                ? ViewGroup.LayoutParams.MATCH_PARENT
                : ViewGroup.LayoutParams.WRAP_CONTENT;
        MaterialCardView card = crearTarjetaBase(context, cardHeight);

        LinearLayout wrapper = new LinearLayout(context);
        wrapper.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                cardHeight
        ));
        wrapper.setOrientation(LinearLayout.VERTICAL);

        // Encabezado con título
        if (titulo != null && !titulo.trim().isEmpty()) {
            TextView tvTitulo = new TextView(context);
            tvTitulo.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            ));
            tvTitulo.setText(titulo);
            tvTitulo.setTextSize(18);
            tvTitulo.setTypeface(null, Typeface.BOLD);
            tvTitulo.setTextColor(ContextCompat.getColor(context, R.color.ecoruta_text_primary));
            int pH = dpToPx(context, 20);
            tvTitulo.setPadding(pH, dpToPx(context, 18), pH, dpToPx(context, 10));
            wrapper.addView(tvTitulo);

            View dividerTop = new View(context);
            dividerTop.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dpToPx(context, 1)
            ));
            dividerTop.setBackgroundColor(ContextCompat.getColor(context, R.color.ecoruta_card_border));
            wrapper.addView(dividerTop);
        }

        // Cuerpo desplazable
        if (llenarAlto) {
            LinearLayout.LayoutParams lpBody = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
            );
            contenido.setLayoutParams(lpBody);
            wrapper.addView(contenido);
        } else {
            NestedScrollView nsv = new NestedScrollView(context);
            nsv.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            ));
            nsv.setFillViewport(true);
            nsv.addView(contenido);
            wrapper.addView(nsv);
        }

        // Divisor + Barra de botones
        View dividerBottom = new View(context);
        dividerBottom.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dpToPx(context, 1)
        ));
        dividerBottom.setBackgroundColor(ContextCompat.getColor(context, R.color.ecoruta_card_border));
        wrapper.addView(dividerBottom);

        LinearLayout footer = new LinearLayout(context);
        footer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        footer.setPadding(dpToPx(context, 16), dpToPx(context, 10), dpToPx(context, 16), dpToPx(context, 10));

        Dialog dialog = crearDialogoConRoot(context, root, cancelable, 14, 10, 24);

        if (textoNegativo != null) {
            MaterialButton btnNeg = new MaterialButton(context, null, android.R.attr.borderlessButtonStyle);
            btnNeg.setText(textoNegativo);
            btnNeg.setTextColor(ContextCompat.getColor(context, R.color.ecoruta_text_secondary));
            btnNeg.setAllCaps(false);
            LinearLayout.LayoutParams lpNeg = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lpNeg.setMarginEnd(dpToPx(context, 8));
            btnNeg.setLayoutParams(lpNeg);
            btnNeg.setOnClickListener(v -> {
                ocultarTeclado(context, root);
                dialog.dismiss();
            });
            footer.addView(btnNeg);
        }

        if (textoPositivo != null) {
            MaterialButton btnPos = new MaterialButton(context);
            btnPos.setText(textoPositivo);
            btnPos.setTextColor(ContextCompat.getColor(context, R.color.white));
            btnPos.setBackgroundTintList(ContextCompat.getColorStateList(context, R.color.ecoruta_primary));
            btnPos.setCornerRadius(dpToPx(context, 10));
            btnPos.setAllCaps(false);
            btnPos.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            ));
            btnPos.setOnClickListener(v -> {
                if (onConfirmar != null) {
                    onConfirmar.onConfirmar(dialog, btnPos);
                } else {
                    dialog.dismiss();
                }
            });
            footer.addView(btnPos);
        }

        wrapper.addView(footer);
        card.addView(wrapper);
        root.addView(card);
        return dialog;
    }

    private static MaterialCardView crearTarjetaBase(Context context, int heightParam) {
        MaterialCardView card = new MaterialCardView(context);
        FrameLayout.LayoutParams lpCard = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                heightParam,
                Gravity.CENTER
        );
        card.setLayoutParams(lpCard);
        card.setRadius(dpToPx(context, 16));
        card.setCardElevation(dpToPx(context, 8));
        card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.ecoruta_card_background));
        card.setStrokeColor(ContextCompat.getColor(context, R.color.ecoruta_card_border));
        card.setStrokeWidth(dpToPx(context, 1));
        card.setClickable(true);
        card.setFocusable(true);
        return card;
    }

    public static void configurarVentanaYTeclado(
            Context context,
            Dialog dialog,
            View rootContenedor,
            boolean cancelable,
            int padHDp,
            int padVTecladoDp,
            int padVNormalDp
    ) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowCompat.setDecorFitsSystemWindows(window, false);
            }
        }

        if (cancelable) {
            rootContenedor.setOnClickListener(v -> {
                ocultarTeclado(context, rootContenedor);
                dialog.dismiss();
            });
        }

        final int[] sysLeft = {0};
        final int[] sysTop = {0};
        final int[] sysRight = {0};
        final int[] sysBottom = {0};
        final int[] imeBottom = {0};

        final Runnable aplicarPadding = () -> {
            Window w = dialog.getWindow();
            if (w == null) return;
            View decorView = w.getDecorView();
            int decorHeight = decorView.getHeight();

            int imeFallback = 0;
            int statusBarFallback = 0;
            if (decorHeight > 0) {
                Rect visibleFrame = new Rect();
                decorView.getWindowVisibleDisplayFrame(visibleFrame);
                int[] winLoc = new int[2];
                decorView.getLocationOnScreen(winLoc);
                int decorBottomOnScreen = winLoc[1] + decorHeight;
                int diff = Math.max(0, decorBottomOnScreen - visibleFrame.bottom);
                if (diff > decorHeight * 0.15f) {
                    imeFallback = diff;
                }
                if (sysTop[0] == 0 && winLoc[1] == 0 && visibleFrame.top > 0) {
                    statusBarFallback = visibleFrame.top;
                }
            }

            int topBase = Math.max(sysTop[0], statusBarFallback);
            int imeEfectivo = Math.max(imeBottom[0], imeFallback);
            boolean tecladoVisible = imeEfectivo > 0;

            int padH = dpToPx(context, padHDp);
            int padTop = topBase + dpToPx(context, tecladoVisible ? padVTecladoDp : padVNormalDp);
            int padBottom = Math.max(sysBottom[0], imeEfectivo) + dpToPx(context, tecladoVisible ? padVTecladoDp : padVNormalDp);
            int padLeft = sysLeft[0] + padH;
            int padRight = sysRight[0] + padH;

            if (rootContenedor.getPaddingLeft() != padLeft
                    || rootContenedor.getPaddingTop() != padTop
                    || rootContenedor.getPaddingRight() != padRight
                    || rootContenedor.getPaddingBottom() != padBottom) {
                rootContenedor.setPadding(padLeft, padTop, padRight, padBottom);
            }
        };

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ViewCompat.setOnApplyWindowInsetsListener(rootContenedor, (v, insets) -> {
                Insets sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                sysLeft[0] = sysBars.left;
                sysTop[0] = sysBars.top;
                sysRight[0] = sysBars.right;
                sysBottom[0] = sysBars.bottom;
                imeBottom[0] = ime.bottom;
                aplicarPadding.run();
                return insets;
            });
        }

        final ViewTreeObserver.OnGlobalLayoutListener globalLayoutListener = aplicarPadding::run;

        rootContenedor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
                Window w = dialog.getWindow();
                if (w != null) {
                    w.getDecorView().getViewTreeObserver().addOnGlobalLayoutListener(globalLayoutListener);
                }
                ViewCompat.requestApplyInsets(v);
                v.post(aplicarPadding);
                v.postDelayed(aplicarPadding, 250);
                v.postDelayed(aplicarPadding, 500);
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                Window w = dialog.getWindow();
                if (w != null) {
                    w.getDecorView().getViewTreeObserver().removeOnGlobalLayoutListener(globalLayoutListener);
                }
                ocultarTeclado(context, v);
            }
        });
    }

    public static void ocultarTeclado(Context context, View view) {
        if (context == null || view == null) return;
        InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && view.getWindowToken() != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    public static int dpToPx(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
