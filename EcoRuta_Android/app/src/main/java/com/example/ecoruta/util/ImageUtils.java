package com.example.ecoruta.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

public class ImageUtils {

    private static final int MAX_DIMENSION = 1024;
    private static final int JPEG_QUALITY = 80;

    /**
     * Crea un archivo temporal destino para capturar fotografías desde cámara vía FileProvider.
     */
    public static File crearArchivoTemporalCamara(Context context) throws IOException {
        File dir = new File(context.getFilesDir(), "evidencias");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return new File(dir, "cam_" + UUID.randomUUID().toString().substring(0, 8) + ".jpg");
    }

    /**
     * Toma cualquier Uri de cámara o galería, corrige orientación EXIF, escala a máximo 1024px,
     * comprime en JPEG y almacena una copia privada persistente dentro de filesDir/evidencias/
     * para garantizar disponibilidad tanto online como offline (WorkManager).
     */
    public static File comprimirYGuardarEvidencia(Context context, Uri sourceUri) throws IOException {
        if (sourceUri == null) return null;

        BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
        boundsOpts.inJustDecodeBounds = true;
        try (InputStream is = context.getContentResolver().openInputStream(sourceUri)) {
            if (is == null) throw new IOException("No se pudo abrir la imagen seleccionada");
            BitmapFactory.decodeStream(is, null, boundsOpts);
        }

        int inSampleSize = calcularInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_DIMENSION, MAX_DIMENSION);
        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = inSampleSize;

        Bitmap bitmap;
        try (InputStream is = context.getContentResolver().openInputStream(sourceUri)) {
            if (is == null) throw new IOException("No se pudo leer la imagen seleccionada");
            bitmap = BitmapFactory.decodeStream(is, null, decodeOpts);
        }

        if (bitmap == null) {
            throw new IOException("Formato de imagen inválido o no soportado");
        }

        bitmap = corregirOrientacion(context, sourceUri, bitmap);
        bitmap = escalarProporcionalmente(bitmap, MAX_DIMENSION);

        File dir = new File(context.getFilesDir(), "evidencias");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File destino = new File(dir, "ev_" + UUID.randomUUID().toString().substring(0, 10) + ".jpg");

        try (FileOutputStream fos = new FileOutputStream(destino)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos);
            fos.flush();
        } finally {
            bitmap.recycle();
        }

        return destino;
    }

    public static MultipartBody.Part crearMultipartFoto(String fieldName, String rutaArchivoLocal) {
        if (rutaArchivoLocal == null || rutaArchivoLocal.isEmpty()) return null;
        File file = new File(rutaArchivoLocal);
        if (!file.exists()) return null;

        RequestBody body = RequestBody.create(file, MediaType.parse("image/jpeg"));
        return MultipartBody.Part.createFormData(fieldName, file.getName(), body);
    }

    public static RequestBody crearTextoRequestBody(String valor) {
        return RequestBody.create(valor != null ? valor : "", MediaType.parse("text/plain"));
    }

    private static int calcularInSampleSize(int width, int height, int reqWidth, int reqHeight) {
        int inSampleSize = 1;
        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private static Bitmap escalarProporcionalmente(Bitmap src, int maxDim) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= maxDim && h <= maxDim) return src;

        float ratio = Math.min((float) maxDim / w, (float) maxDim / h);
        int newW = Math.round(w * ratio);
        int newH = Math.round(h * ratio);
        Bitmap scaled = Bitmap.createScaledBitmap(src, newW, newH, true);
        if (scaled != src) {
            src.recycle();
        }
        return scaled;
    }

    private static Bitmap corregirOrientacion(Context context, Uri uri, Bitmap bitmap) {
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) return bitmap;
            ExifInterface exif = new ExifInterface(is);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
            );
            int grados = 0;
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) grados = 90;
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) grados = 180;
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) grados = 270;

            if (grados == 0) return bitmap;

            Matrix matrix = new Matrix();
            matrix.postRotate(grados);
            Bitmap rotado = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (rotado != bitmap) bitmap.recycle();
            return rotado;
        } catch (Exception ignored) {
            return bitmap;
        }
    }
}
