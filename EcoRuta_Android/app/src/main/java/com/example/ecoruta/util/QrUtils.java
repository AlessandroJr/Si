package com.example.ecoruta.util;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.ecoruta.R;
import com.google.android.material.button.MaterialButton;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Locale;

public class QrUtils {

    /**
     * Genera un mapa de bits (Bitmap) del código QR a partir de un texto o identificador,
     * utilizando QRCodeWriter y BitMatrix según la metodología enseñada en clase.
     */
    public static Bitmap generarQr(String contenido, int ancho, int alto) {
        if (contenido == null || contenido.trim().isEmpty()) {
            return null;
        }

        QRCodeWriter qrCodeWriter = new QRCodeWriter();
        try {
            BitMatrix bitMatrix = qrCodeWriter.encode(contenido.trim(), BarcodeFormat.QR_CODE, ancho, alto);
            int width = bitMatrix.getWidth();
            int height = bitMatrix.getHeight();
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);

            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    bitmap.setPixel(x, y, bitMatrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return bitmap;
        } catch (WriterException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static Bitmap generarQr(String contenido) {
        return generarQr(contenido, 500, 500);
    }

    /**
     * Genera una tarjeta imprimible PNG con el código QR, código textual y datos del punto.
     */
    public static Bitmap generarTarjetaQr(String codigoQr, String titulo, String descripcion) {
        Bitmap qr = generarQr(codigoQr, 600, 600);
        if (qr == null) return null;

        int padding = 40;
        int footerHeight = 140;
        int width = qr.getWidth() + padding * 2;
        int height = qr.getHeight() + padding + footerHeight;

        Bitmap card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(card);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(qr, padding, padding, null);

        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setColor(Color.parseColor("#CBD5E1"));
        linePaint.setStrokeWidth(2f);
        float lineY = padding + qr.getHeight() + 12f;
        canvas.drawLine(32f, lineY, width - 32f, lineY, linePaint);

        Paint codePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        codePaint.setColor(Color.parseColor("#1B5E20"));
        codePaint.setTextSize(34f);
        codePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        codePaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(codigoQr.trim().toUpperCase(Locale.ROOT), width / 2f, lineY + 42f, codePaint);

        if (titulo != null && !titulo.trim().isEmpty()) {
            Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            titlePaint.setColor(Color.parseColor("#1C2826"));
            titlePaint.setTextSize(26f);
            titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            titlePaint.setTextAlign(Paint.Align.CENTER);
            String t = titulo.trim();
            if (t.length() > 38) t = t.substring(0, 35) + "...";
            canvas.drawText(t, width / 2f, lineY + 80f, titlePaint);
        }

        if (descripcion != null && !descripcion.trim().isEmpty()) {
            Paint descPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            descPaint.setColor(Color.parseColor("#455A64"));
            descPaint.setTextSize(20f);
            descPaint.setTextAlign(Paint.Align.CENTER);
            String d = descripcion.trim();
            if (d.length() > 48) d = d.substring(0, 45) + "...";
            canvas.drawText(d, width / 2f, lineY + 112f, descPaint);
        }

        return card;
    }

    /**
     * Descarga automáticamente la imagen PNG del código QR en la carpeta de Descargas del dispositivo.
     */
    public static boolean descargarQrEnDescargas(Context context, String codigoQr, String titulo, String descripcion) {
        if (context == null || codigoQr == null || codigoQr.trim().isEmpty()) {
            return false;
        }

        Bitmap tarjeta = generarTarjetaQr(codigoQr, titulo, descripcion);
        if (tarjeta == null) {
            Toast.makeText(context, context.getString(R.string.msg_qr_download_error), Toast.LENGTH_SHORT).show();
            return false;
        }

        String safeCodigo = codigoQr.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "_");
        String fileName = safeCodigo + ".png";

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentResolver resolver = context.getContentResolver();
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "image/png");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                values.put(MediaStore.Downloads.IS_PENDING, 1);

                Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    Toast.makeText(context, context.getString(R.string.msg_qr_download_error), Toast.LENGTH_SHORT).show();
                    return false;
                }

                try (OutputStream out = resolver.openOutputStream(uri)) {
                    if (out == null || !tarjeta.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        resolver.delete(uri, null, null);
                        Toast.makeText(context, context.getString(R.string.msg_qr_download_error), Toast.LENGTH_SHORT).show();
                        return false;
                    }
                }

                values.clear();
                values.put(MediaStore.Downloads.IS_PENDING, 0);
                resolver.update(uri, values, null, null);
                Toast.makeText(context, context.getString(R.string.msg_qr_downloaded, fileName), Toast.LENGTH_LONG).show();
                return true;
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null || (!dir.exists() && !dir.mkdirs()) || !dir.canWrite()) {
                    dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                }
                if (dir == null) {
                    Toast.makeText(context, context.getString(R.string.msg_qr_download_error), Toast.LENGTH_SHORT).show();
                    return false;
                }
                if (!dir.exists()) {
                    dir.mkdirs();
                }

                File archivo = new File(dir, fileName);
                try (FileOutputStream fos = new FileOutputStream(archivo)) {
                    tarjeta.compress(Bitmap.CompressFormat.PNG, 100, fos);
                }
                MediaScannerConnection.scanFile(context, new String[]{archivo.getAbsolutePath()}, new String[]{"image/png"}, null);
                Toast.makeText(context, context.getString(R.string.msg_qr_downloaded, fileName), Toast.LENGTH_LONG).show();
                return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(context, context.getString(R.string.msg_qr_download_error), Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    /**
     * Muestra el diálogo modal con el código QR generado en pantalla y la opción para descargarlo.
     */
    public static void mostrarDialogoQr(Context context, String titulo, String descripcion, String codigoQr) {
        if (context == null || codigoQr == null) return;

        Bitmap qrBitmap = generarQr(codigoQr);
        if (qrBitmap == null) {
            Toast.makeText(context, context.getString(R.string.error_qr_generate), Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_qr_punto, null);
        TextView txtTitulo = dialogView.findViewById(R.id.txtTituloQr);
        TextView txtDescripcion = dialogView.findViewById(R.id.txtDescripcionQr);
        ImageView imgQr = dialogView.findViewById(R.id.imgQr);
        TextView txtCodigo = dialogView.findViewById(R.id.txtCodigoQr);
        MaterialButton btnDescargarQr = dialogView.findViewById(R.id.btnDescargarQr);

        if (titulo != null) txtTitulo.setText(titulo);
        if (descripcion != null) txtDescripcion.setText(descripcion);
        imgQr.setImageBitmap(qrBitmap);
        txtCodigo.setText(codigoQr);

        if (btnDescargarQr != null) {
            btnDescargarQr.setOnClickListener(v -> descargarQrEnDescargas(context, codigoQr, titulo, descripcion));
        }

        new AlertDialog.Builder(context)
                .setView(dialogView)
                .setPositiveButton(context.getString(R.string.btn_close), null)
                .show();
    }
}
