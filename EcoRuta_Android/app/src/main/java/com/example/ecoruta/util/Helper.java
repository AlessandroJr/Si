package com.example.ecoruta.util;

import androidx.appcompat.app.AlertDialog;
import android.content.Context;

import com.example.ecoruta.R;
import com.example.ecoruta.data.model.Ruta;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

import retrofit2.Response;

public class Helper {

    public static void mostrarAlertaError(Context context, String titulo, String mensaje) {
        if (context == null) return;
        new AlertDialog.Builder(context)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setPositiveButton(context.getString(R.string.btn_accept), null)
                .show();
    }

    public static String traducirRol(Context ctx, String rol) {
        if (ctx == null || rol == null) return rol != null ? rol : "";
        String r = rol.trim().toLowerCase(Locale.ROOT);
        if (r.contains("superv")) return ctx.getString(R.string.role_supervisor);
        if (r.contains("operar")) return ctx.getString(R.string.role_operator);
        if (r.contains("fiscal")) return ctx.getString(R.string.role_inspector);
        return rol;
    }

    public static String traducirEstadoRuta(Context ctx, String estado) {
        if (ctx == null || estado == null) return estado != null ? estado : "";
        String e = estado.trim().toLowerCase(Locale.ROOT);
        if (e.contains("program")) return ctx.getString(R.string.filter_programada);
        if (e.contains("curso")) return ctx.getString(R.string.filter_en_curso);
        if (e.contains("final")) return ctx.getString(R.string.filter_finalizada);
        if (e.contains("observ")) return ctx.getString(R.string.filter_observada);
        return estado;
    }

    public static String traducirTurno(Context ctx, String turno) {
        if (ctx == null || turno == null) return turno != null ? turno : "";
        String t = turno.trim().toLowerCase(Locale.ROOT);
        if (t.contains("mañ") || t.contains("man")) return ctx.getString(R.string.shift_morning);
        if (t.contains("tard")) return ctx.getString(R.string.shift_afternoon);
        if (t.contains("noch")) return ctx.getString(R.string.shift_night);
        return turno;
    }

    public static String traducirEstadoIncidencia(Context ctx, String estado) {
        if (ctx == null || estado == null) return estado != null ? estado : "";
        String e = estado.trim().toLowerCase(Locale.ROOT);
        if (e.contains("resuel")) return ctx.getString(R.string.chip_status_resolved);
        if (e.contains("revis")) return ctx.getString(R.string.chip_status_in_review);
        if (e.contains("regis")) return ctx.getString(R.string.chip_status_registered);
        return estado;
    }

    public static String traducirTipoIncidencia(Context ctx, String tipo) {
        if (ctx == null || tipo == null) return tipo != null ? tipo : "";
        String t = tipo.trim().toLowerCase(Locale.ROOT);
        if (t.contains("acceso")) return ctx.getString(R.string.type_access_blocked);
        if (t.contains("contenedor")) return ctx.getString(R.string.type_container_damaged);
        if (t.contains("no dispon")) return ctx.getString(R.string.type_waste_not_available);
        if (t.contains("exceso")) return ctx.getString(R.string.type_excess_waste);
        if (t.contains("vehíc") || t.contains("vehic") || t.contains("mecán") || t.contains("mecan")) return ctx.getString(R.string.type_vehicle_issue);
        if (t.equals("otro")) return ctx.getString(R.string.type_other);
        return tipo;
    }

    public static String traducirEstadoPunto(Context ctx, String estado) {
        if (ctx == null || estado == null) return estado != null ? estado : "";
        String e = estado.trim().toLowerCase(Locale.ROOT);
        if (e.contains("atend")) return ctx.getString(R.string.status_attended);
        if (e.contains("incid")) return ctx.getString(R.string.btn_incidencia);
        if (e.contains("pend")) return ctx.getString(R.string.sync_status_pending);
        return estado;
    }

    public static String extraerMensajeError(Response<?> response, String fallback) {
        if (response == null) return fallback;

        try {
            if (response.errorBody() != null) {
                String raw = response.errorBody().string();
                JsonObject json = new Gson().fromJson(raw, JsonObject.class);
                if (json != null && json.has("message") && !json.get("message").isJsonNull()) {
                    return json.get("message").getAsString();
                }
            }
        } catch (Exception ignored) {
        }

        switch (response.code()) {
            case 400: return "Solicitud inválida. Verifique los datos ingresados.";
            case 401: return "Sesión expirada o credenciales incorrectas.";
            case 403: return "No tiene permisos para realizar esta acción.";
            case 404: return "Recurso no encontrado en el servidor.";
            case 409: return "Conflicto de estado: operación no permitida actualmente.";
            case 429: return "Demasiados intentos. Espere un momento.";
            case 500: return "Error interno en el servidor.";
            default:  return fallback + " (HTTP " + response.code() + ")";
        }
    }

    public static String describirErrorRed(Throwable t) {
        if (t instanceof SocketTimeoutException) {
            return "Tiempo de espera agotado al conectar con el servidor.";
        }
        if (t instanceof UnknownHostException) {
            return "No se pudo resolver la dirección del servidor.";
        }
        return "Sin conexión con el servidor.";
    }

    public static String fechaHoraActual() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
    }

    public static String fechaActualIso() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
    }

    public static Date parsearFecha(String fechaStr) {
        if (fechaStr == null || fechaStr.trim().isEmpty()) return null;
        String limpia = fechaStr.trim().split("[ T]")[0];
        String[] formatos = new String[]{
                "dd-MM-yyyy", "yyyy-MM-dd",
                "dd/MM/yyyy", "yyyy/MM/dd",
                "dd.MM.yyyy", "yyyy.MM.dd"
        };
        for (String fmt : formatos) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(fmt, Locale.ROOT);
                sdf.setLenient(false);
                Date d = sdf.parse(limpia);
                if (d != null) return d;
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    public static boolean esFechaVigente(String fechaStr) {
        if (fechaStr == null || fechaStr.trim().isEmpty()) return true;
        Date d = parsearFecha(fechaStr);
        if (d == null) return true;

        Calendar calHoy = Calendar.getInstance();
        calHoy.set(Calendar.HOUR_OF_DAY, 0);
        calHoy.set(Calendar.MINUTE, 0);
        calHoy.set(Calendar.SECOND, 0);
        calHoy.set(Calendar.MILLISECOND, 0);

        Calendar calRuta = Calendar.getInstance();
        calRuta.setTime(d);
        calRuta.set(Calendar.HOUR_OF_DAY, 0);
        calRuta.set(Calendar.MINUTE, 0);
        calRuta.set(Calendar.SECOND, 0);
        calRuta.set(Calendar.MILLISECOND, 0);

        return !calRuta.before(calHoy);
    }

    public static boolean esFechaPasada(String fechaStr) {
        if (fechaStr == null || fechaStr.trim().isEmpty()) return false;
        Date d = parsearFecha(fechaStr);
        if (d == null) return false;

        Calendar calHoy = Calendar.getInstance();
        calHoy.set(Calendar.HOUR_OF_DAY, 0);
        calHoy.set(Calendar.MINUTE, 0);
        calHoy.set(Calendar.SECOND, 0);
        calHoy.set(Calendar.MILLISECOND, 0);

        Calendar calRuta = Calendar.getInstance();
        calRuta.setTime(d);
        calRuta.set(Calendar.HOUR_OF_DAY, 0);
        calRuta.set(Calendar.MINUTE, 0);
        calRuta.set(Calendar.SECOND, 0);
        calRuta.set(Calendar.MILLISECOND, 0);

        return calRuta.before(calHoy);
    }

    /**
     * Comprueba si la fecha de una ruta corresponde al día de hoy.
     */
    public static boolean esFechaHoy(String fechaStr) {
        if (fechaStr == null || fechaStr.trim().isEmpty()) return false;
        Date d = parsearFecha(fechaStr);
        if (d == null) return false;

        Calendar calHoy = Calendar.getInstance();
        Calendar calRuta = Calendar.getInstance();
        calRuta.setTime(d);

        return calHoy.get(Calendar.YEAR) == calRuta.get(Calendar.YEAR)
                && calHoy.get(Calendar.MONTH) == calRuta.get(Calendar.MONTH)
                && calHoy.get(Calendar.DAY_OF_MONTH) == calRuta.get(Calendar.DAY_OF_MONTH);
    }

    /**
     * Obtiene el Locale nativo del sistema del dispositivo (ignorando cualquier
     * cambio de idioma a nivel de aplicación realizado mediante AppCompatDelegate).
     */
    public static java.util.Locale obtenerLocaleNativoSistema(Context context) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && context != null) {
            try {
                android.app.LocaleManager lm = context.getSystemService(android.app.LocaleManager.class);
                if (lm != null) {
                    android.os.LocaleList sysLocales = lm.getSystemLocales();
                    if (sysLocales != null && !sysLocales.isEmpty()) {
                        return sysLocales.get(0);
                    }
                }
            } catch (Throwable ignored) {}
        }

        try {
            android.content.res.Configuration sysConfig = android.content.res.Resources.getSystem().getConfiguration();
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                android.os.LocaleList locales = sysConfig.getLocales();
                if (locales != null && !locales.isEmpty()) {
                    return locales.get(0);
                }
            } else {
                return sysConfig.locale;
            }
        } catch (Throwable ignored) {}

        return java.util.Locale.getDefault();
    }

    /**
     * Valida si una ruta está vigente y pendiente de realizarse:
     * - Debe estar en estado "Programada" o "En curso" (descarta Finalizadas y Observadas).
     * - No puede corresponder a fechas pasadas (ayer o días anteriores).
     * - Si está programada para hoy, su turno no debe haber expirado aún.
     */
    public static boolean esRutaVigentePorRealizar(Ruta r) {
        if (r == null) return false;
        String estado = r.getEstado() != null ? r.getEstado().trim() : "";
        if (!"Programada".equalsIgnoreCase(estado) && !"En curso".equalsIgnoreCase(estado)) {
            return false;
        }

        String fechaStr = r.getFecha();
        if (fechaStr == null || fechaStr.trim().isEmpty()) return false;
        Date d = parsearFecha(fechaStr);
        if (d == null) return false;

        Calendar calHoy = Calendar.getInstance();
        int anioHoy = calHoy.get(Calendar.YEAR);
        int mesHoy = calHoy.get(Calendar.MONTH);
        int diaHoy = calHoy.get(Calendar.DAY_OF_MONTH);

        Calendar calRuta = Calendar.getInstance();
        calRuta.setTime(d);
        int anioRuta = calRuta.get(Calendar.YEAR);
        int mesRuta = calRuta.get(Calendar.MONTH);
        int diaRuta = calRuta.get(Calendar.DAY_OF_MONTH);

        // Descartar fechas anteriores a hoy (ayer, antes de ayer...)
        if (anioRuta < anioHoy
                || (anioRuta == anioHoy && mesRuta < mesHoy)
                || (anioRuta == anioHoy && mesRuta == mesHoy && diaRuta < diaHoy)) {
            return false;
        }

        // Si es fecha futura (a partir de mañana) y está Programada -> vigente por realizar
        if (anioRuta > anioHoy
                || (anioRuta == anioHoy && mesRuta > mesHoy)
                || (anioRuta == anioHoy && mesRuta == mesHoy && diaRuta > diaHoy)) {
            return true;
        }

        // Si la fecha es exactamente HOY:
        // Si ya está "En curso", se está ejecutando hoy y queda por terminar
        if ("En curso".equalsIgnoreCase(estado)) {
            return true;
        }

        // Si está "Programada" para hoy, verificar si su turno ya culminó
        int hora = calHoy.get(Calendar.HOUR_OF_DAY);
        int minuto = calHoy.get(Calendar.MINUTE);
        int horaMinutos = hora * 60 + minuto;

        String turno = r.getTurno() != null ? r.getTurno().trim().toLowerCase(Locale.getDefault()) : "";
        if (turno.contains("mañ") || turno.contains("man")) {
            return horaMinutos < 780; // 13:00
        } else if (turno.contains("tard")) {
            return horaMinutos < 1080; // 18:00
        } else if (turno.contains("noch")) {
            // Noche: 18:00 a 06:00 (para hoy no expira antes de medianoche)
            return true;
        }

        return true;
    }

    /**
     * Valida que la fecha y el turno de la ruta correspondan exactamente al horario actual
     * para permitir iniciar el recorrido.
     *
     * Horarios de turnos:
     * - Mañana: 07:00 a 13:00 (420 min - 780 min)
     * - Tarde:  13:00 a 18:00 (780 min - 1080 min)
     * - Noche:  18:00 a 06:00 (1080 min a 360 min del día siguiente)
     *
     * @return Mensaje de error explicando la razón si está fuera de horario, o null si está permitido.
     */
    public static String validarHorarioTurnoParaIniciar(String fechaRuta, String turno) {
        return validarHorarioTurnoParaIniciar(null, fechaRuta, turno);
    }

    public static String validarHorarioTurnoParaIniciar(Context context, String fechaRuta, String turno) {
        if (fechaRuta == null || fechaRuta.trim().isEmpty() || turno == null || turno.trim().isEmpty()) {
            return null;
        }

        Calendar calHoy = Calendar.getInstance();
        int anioHoy = calHoy.get(Calendar.YEAR);
        int mesHoy = calHoy.get(Calendar.MONTH);
        int diaHoy = calHoy.get(Calendar.DAY_OF_MONTH);
        String hoyIso = String.format(Locale.getDefault(), "%04d-%02d-%02d", anioHoy, mesHoy + 1, diaHoy);

        int hora = calHoy.get(Calendar.HOUR_OF_DAY);
        int minuto = calHoy.get(Calendar.MINUTE);
        int horaMinutos = hora * 60 + minuto;
        String horaStr = String.format(Locale.getDefault(), "%02d:%02d", hora, minuto);

        String t = turno.trim().toLowerCase(Locale.getDefault());

        Date fechaParsed = parsearFecha(fechaRuta);
        if (fechaParsed != null) {
            Calendar calRuta = Calendar.getInstance();
            calRuta.setTime(fechaParsed);
            int anioRuta = calRuta.get(Calendar.YEAR);
            int mesRuta = calRuta.get(Calendar.MONTH);
            int diaRuta = calRuta.get(Calendar.DAY_OF_MONTH);

            boolean esFutura = (anioRuta > anioHoy)
                    || (anioRuta == anioHoy && mesRuta > mesHoy)
                    || (anioRuta == anioHoy && mesRuta == mesHoy && diaRuta > diaHoy);

            if (esFutura) {
                if (context != null) {
                    return context.getString(R.string.shift_err_future, fechaRuta.trim(), hoyIso);
                }
                return String.format(Locale.getDefault(),
                        "No puede iniciar esta ruta: está programada para una fecha futura (%s). La fecha de hoy es %s.",
                        fechaRuta.trim(), hoyIso);
            }

            boolean esPasada = (anioRuta < anioHoy)
                    || (anioRuta == anioHoy && mesRuta < mesHoy)
                    || (anioRuta == anioHoy && mesRuta == mesHoy && diaRuta < diaHoy);

            boolean esNocheMadrugada = false;
            if (esPasada && t.contains("noch")) {
                Calendar calAyer = Calendar.getInstance();
                calAyer.add(Calendar.DAY_OF_MONTH, -1);
                if (calAyer.get(Calendar.YEAR) == anioRuta
                        && calAyer.get(Calendar.MONTH) == mesRuta
                        && calAyer.get(Calendar.DAY_OF_MONTH) == diaRuta
                        && horaMinutos < 360) {
                    esNocheMadrugada = true;
                }
            }

            if (esPasada && !esNocheMadrugada) {
                if (context != null) {
                    return context.getString(R.string.shift_err_past, fechaRuta.trim(), hoyIso);
                }
                return String.format(Locale.getDefault(),
                        "No puede iniciar esta ruta: correspondía a una fecha pasada (%s). Solo puede iniciar rutas programadas para hoy (%s).",
                        fechaRuta.trim(), hoyIso);
            }
        }

        if (t.contains("mañ") || t.contains("man")) {
            if (horaMinutos < 420) {
                if (context != null) return context.getString(R.string.shift_err_morning_early, horaStr);
                return String.format(Locale.getDefault(),
                        "No puede iniciar el recorrido aún. La ruta corresponde al turno Mañana (07:00 - 13:00) y la hora actual es %s.",
                        horaStr);
            }
            if (horaMinutos >= 780) {
                String periodoActual = horaMinutos < 1080
                        ? (context != null ? context.getString(R.string.shift_afternoon) : "Tarde")
                        : (context != null ? context.getString(R.string.shift_night) : "Noche");
                if (context != null) return context.getString(R.string.shift_err_morning_late, horaStr, periodoActual);
                return String.format(Locale.getDefault(),
                        "No puede iniciar esta ruta: corresponde al turno Mañana (07:00 - 13:00) y la hora actual es %s (horario de %s).",
                        horaStr, periodoActual);
            }
        } else if (t.contains("tard")) {
            if (horaMinutos < 780) {
                if (context != null) return context.getString(R.string.shift_err_afternoon_early, horaStr);
                return String.format(Locale.getDefault(),
                        "No puede iniciar esta ruta aún: corresponde al turno Tarde (13:00 - 18:00) y la hora actual es %s (horario de Mañana).",
                        horaStr);
            }
            if (horaMinutos >= 1080) {
                if (context != null) return context.getString(R.string.shift_err_afternoon_late, horaStr);
                return String.format(Locale.getDefault(),
                        "No puede iniciar esta ruta: corresponde al turno Tarde (13:00 - 18:00) y la hora actual es %s (horario de Noche).",
                        horaStr);
            }
        } else if (t.contains("noch")) {
            if (horaMinutos >= 360 && horaMinutos < 1080) {
                String periodoActual = horaMinutos < 780
                        ? (context != null ? context.getString(R.string.shift_morning) : "Mañana")
                        : (context != null ? context.getString(R.string.shift_afternoon) : "Tarde");
                if (context != null) return context.getString(R.string.shift_err_night_early, horaStr, periodoActual);
                return String.format(Locale.getDefault(),
                        "No puede iniciar esta ruta aún: corresponde al turno Noche (18:00 - 06:00) y la hora actual es %s (horario de %s).",
                        horaStr, periodoActual);
            }
        }

        return null;
    }
}
