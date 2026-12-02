package com.example.ecoruta.data.remote.api;

import com.example.ecoruta.data.model.HistorialRuta;
import com.example.ecoruta.data.model.Incidencia;
import com.example.ecoruta.data.model.PuntoRuta;
import com.example.ecoruta.data.model.ResumenSupervision;
import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.model.Vehiculo;
import com.example.ecoruta.data.remote.dto.request.ActualizarUsuarioRequest;
import com.example.ecoruta.data.remote.dto.request.AsignarRutaRequest;
import com.example.ecoruta.data.remote.dto.request.AtenderPuntoRequest;
import com.example.ecoruta.data.remote.dto.request.CambiarEstadoUsuarioRequest;
import com.example.ecoruta.data.remote.dto.request.CrearPuntoRequest;
import com.example.ecoruta.data.remote.dto.request.CrearRutaRequest;
import com.example.ecoruta.data.remote.dto.request.CrearUsuarioRequest;
import com.example.ecoruta.data.remote.dto.request.CrearVehiculoRequest;
import com.example.ecoruta.data.remote.dto.request.EstadoIncidenciaRequest;
import com.example.ecoruta.data.remote.dto.request.EstadoRutaRequest;
import com.example.ecoruta.data.remote.dto.request.FcmTokenRequest;
import com.example.ecoruta.data.remote.dto.request.FinalizarRutaRequest;
import com.example.ecoruta.data.remote.dto.request.LoginRequest;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.Streaming;

public interface ApiService {

    // ── Autenticación y Perfil ───────────────────────────────────────────────
    @POST("auth/login")
    Call<ApiResponse<Usuario>> login(@Body LoginRequest request);

    @POST("auth/logout")
    Call<ApiResponse<Map<String, Object>>> logout();

    @POST("auth/fcm-token")
    Call<ApiResponse<Map<String, Object>>> registrarFcmToken(@Body FcmTokenRequest request);

    @GET("perfil")
    Call<ApiResponse<Usuario>> obtenerPerfil();

    @Streaming
    @GET("perfil/foto")
    Call<ResponseBody> obtenerFotoPerfil();

    // ── Rutas ────────────────────────────────────────────────────────────────
    @GET("rutas")
    Call<ApiResponse<List<Ruta>>> listarRutas(
            @Query("fecha") String fecha,
            @Query("estado") String estado,
            @Query("turno") String turno,
            @Query("id_operario") Integer idOperario,
            @Query("vigencia") String vigencia
    );

    @POST("rutas")
    Call<ApiResponse<Ruta>> crearRuta(@Body CrearRutaRequest request);

    @GET("rutas/{id}")
    Call<ApiResponse<Ruta>> obtenerRuta(@Path("id") int rutaId);

    @GET("rutas/{id}/puntos")
    Call<ApiResponse<List<PuntoRuta>>> obtenerPuntosRuta(@Path("id") int rutaId);

    @PUT("rutas/{id}/asignar")
    Call<ApiResponse<Map<String, Object>>> asignarRuta(
            @Path("id") int rutaId,
            @Body AsignarRutaRequest request
    );

    @POST("rutas/{id}/iniciar")
    Call<ApiResponse<Map<String, Object>>> iniciarRuta(@Path("id") int rutaId);

    @POST("rutas/{id}/iniciar")
    Call<ApiResponse<Map<String, Object>>> iniciarRutaOfflineSync(
            @Path("id") int rutaId,
            @Body Map<String, String> body
    );

    @POST("rutas/{id}/finalizar")
    Call<ApiResponse<Map<String, Object>>> finalizarRuta(
            @Path("id") int rutaId,
            @Body FinalizarRutaRequest request
    );

    @PUT("rutas/{id}/estado")
    Call<ApiResponse<Map<String, Object>>> cambiarEstadoRuta(
            @Path("id") int rutaId,
            @Body EstadoRutaRequest request
    );

    @GET("rutas/{id}/historial")
    Call<ApiResponse<List<HistorialRuta>>> obtenerHistorialRuta(@Path("id") int rutaId);

    @GET("rutas/{id}/incidencias")
    Call<ApiResponse<List<Incidencia>>> obtenerIncidenciasRuta(@Path("id") int rutaId);

    @GET("incidencias/mias")
    Call<ApiResponse<List<Incidencia>>> obtenerMisIncidencias();

    // ── Puntos de recolección y atención ─────────────────────────────────────
    @GET("puntos")
    Call<ApiResponse<List<Map<String, Object>>>> listarPuntosCatalogo();

    @POST("puntos")
    Call<ApiResponse<Map<String, Object>>> crearPunto(@Body CrearPuntoRequest request);

    @GET("puntos/{codigo_qr}")
    Call<ApiResponse<Map<String, Object>>> obtenerPuntoPorQr(@Path("codigo_qr") String codigoQr);

    @POST("ruta-puntos/{id}/atender")
    Call<ApiResponse<Map<String, Object>>> atenderPuntoJson(
            @Path("id") int rutaPuntoId,
            @Body AtenderPuntoRequest request
    );

    @Multipart
    @POST("ruta-puntos/{id}/atender")
    Call<ApiResponse<Map<String, Object>>> atenderPuntoMultipart(
            @Path("id") int rutaPuntoId,
            @Part("codigo_qr") RequestBody codigoQr,
            @Part("lat_registro") RequestBody latRegistro,
            @Part("lon_registro") RequestBody lonRegistro,
            @Part("observacion") RequestBody observacion,
            @Part("client_operation_id") RequestBody clientOperationId,
            @Part MultipartBody.Part foto
    );

    // ── Incidencias y Evidencias ─────────────────────────────────────────────
    @Multipart
    @POST("ruta-puntos/{id}/incidencias")
    Call<ApiResponse<Map<String, Object>>> registrarIncidenciaMultipart(
            @Path("id") int rutaPuntoId,
            @Part("tipo") RequestBody tipo,
            @Part("descripcion") RequestBody descripcion,
            @Part("client_operation_id") RequestBody clientOperationId,
            @Part MultipartBody.Part foto
    );

    @PUT("incidencias/{id}/estado")
    Call<ApiResponse<Map<String, Object>>> actualizarEstadoIncidencia(
            @Path("id") int incidenciaId,
            @Body EstadoIncidenciaRequest request
    );

    @Streaming
    @GET("evidencias/{filename}")
    Call<ResponseBody> obtenerEvidencia(@Path("filename") String filename);

    // ── Catálogos y Supervisión ──────────────────────────────────────────────
    @GET("vehiculos")
    Call<ApiResponse<List<Vehiculo>>> listarVehiculos();

    @POST("vehiculos")
    Call<ApiResponse<Vehiculo>> crearVehiculo(@Body CrearVehiculoRequest request);

    @GET("usuarios/operarios")
    Call<ApiResponse<List<Usuario>>> listarOperarios();

    // ── Gestión General de Usuarios (Supervisor) ─────────────────────────────
    @GET("usuarios")
    Call<ApiResponse<List<Usuario>>> listarTodosUsuarios(
            @Query("rol") String rol,
            @Query("estado") Integer estado
    );

    @POST("usuarios")
    Call<ApiResponse<Usuario>> crearUsuario(@Body CrearUsuarioRequest request);

    @PUT("usuarios/{id}")
    Call<ApiResponse<Map<String, Object>>> actualizarUsuario(
            @Path("id") int usuarioId,
            @Body ActualizarUsuarioRequest request
    );

    @PUT("usuarios/{id}/estado")
    Call<ApiResponse<Map<String, Object>>> cambiarEstadoUsuario(
            @Path("id") int usuarioId,
            @Body CambiarEstadoUsuarioRequest request
    );

    @Multipart
    @POST("usuarios/{id}/foto")
    Call<ApiResponse<Map<String, Object>>> subirFotoUsuario(
            @Path("id") int usuarioId,
            @Part MultipartBody.Part foto
    );

    @Streaming
    @GET("usuarios/{id}/foto")
    Call<ResponseBody> obtenerFotoUsuario(@Path("id") int usuarioId);

    @GET("supervision/resumen")
    Call<ApiResponse<ResumenSupervision>> obtenerResumenSupervision(@Query("fecha") String fecha);
}
