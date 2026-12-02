package com.example.ecoruta;

import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.data.local.entity.PuntoRutaEntity;
import com.example.ecoruta.data.local.entity.RutaEntity;
import com.example.ecoruta.data.model.HistorialRuta;
import com.example.ecoruta.data.model.Incidencia;
import com.example.ecoruta.data.model.PuntoRuta;
import com.example.ecoruta.data.model.ResumenSupervision;
import com.example.ecoruta.data.model.Ruta;
import com.example.ecoruta.data.model.Usuario;
import com.example.ecoruta.data.model.Vehiculo;
import com.example.ecoruta.data.remote.api.ApiService;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import org.junit.Test;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class ExampleUnitTest {

    @Test
    public void apiServiceModels_resuelvenAdaptadoresGsonSinConflictos() {
        Gson gson = new Gson();
        Type mapType = TypeToken.getParameterized(Map.class, String.class, Object.class).getType();
        Type[] responseTypes = new Type[]{
                TypeToken.getParameterized(ApiResponse.class, Usuario.class).getType(),
                TypeToken.getParameterized(ApiResponse.class, TypeToken.getParameterized(List.class, Ruta.class).getType()).getType(),
                TypeToken.getParameterized(ApiResponse.class, Ruta.class).getType(),
                TypeToken.getParameterized(ApiResponse.class, TypeToken.getParameterized(List.class, PuntoRuta.class).getType()).getType(),
                TypeToken.getParameterized(ApiResponse.class, TypeToken.getParameterized(List.class, HistorialRuta.class).getType()).getType(),
                TypeToken.getParameterized(ApiResponse.class, TypeToken.getParameterized(List.class, Incidencia.class).getType()).getType(),
                TypeToken.getParameterized(ApiResponse.class, TypeToken.getParameterized(List.class, Vehiculo.class).getType()).getType(),
                TypeToken.getParameterized(ApiResponse.class, TypeToken.getParameterized(List.class, Usuario.class).getType()).getType(),
                TypeToken.getParameterized(ApiResponse.class, ResumenSupervision.class).getType(),
                TypeToken.getParameterized(ApiResponse.class, mapType).getType(),
                TypeToken.getParameterized(ApiResponse.class, TypeToken.getParameterized(List.class, mapType).getType()).getType()
        };

        for (Type type : responseTypes) {
            assertNotNull("Gson adapter nulo para " + type, gson.getAdapter(TypeToken.get(type)));
        }

        for (Method method : ApiService.class.getDeclaredMethods()) {
            Type returnType = method.getGenericReturnType();
            if (returnType instanceof ParameterizedType
                    && Call.class.equals(((ParameterizedType) returnType).getRawType())) {
                Type bodyType = ((ParameterizedType) returnType).getActualTypeArguments()[0];
                if (!ResponseBody.class.equals(bodyType)) {
                    assertNotNull("Gson response adapter nulo para " + method.getName(),
                            gson.getAdapter(TypeToken.get(bodyType)));
                }
            }

            Annotation[][] paramAnnotations = method.getParameterAnnotations();
            Type[] paramTypes = method.getGenericParameterTypes();
            for (int i = 0; i < paramAnnotations.length; i++) {
                for (Annotation annotation : paramAnnotations[i]) {
                    if (annotation instanceof Body && !RequestBody.class.equals(paramTypes[i])) {
                        assertNotNull("Gson body adapter nulo para " + method.getName(),
                                gson.getAdapter(TypeToken.get(paramTypes[i])));
                    }
                }
            }
        }
    }

    @Test
    public void apiRutasJson_conCodigoYNombreYAlternates_deserializaSinColision() {
        String json = "{"
                + "\"status\":true,"
                + "\"message\":\"Rutas obtenidas correctamente\","
                + "\"data\":[{"
                + "\"id\":1,"
                + "\"ruta_id\":1,"
                + "\"codigo\":\"RUTA-NORTE-01\","
                + "\"nombre\":\"RUTA-NORTE-01\","
                + "\"fecha\":\"2026-11-11\","
                + "\"estado\":\"Programada\","
                + "\"turno\":\"Mañana\","
                + "\"id_operario\":2,"
                + "\"operario_id\":2,"
                + "\"id_vehiculo\":1,"
                + "\"vehiculo_id\":1,"
                + "\"porcentaje_avance\":50.0"
                + "}]"
                + "}";

        Type listRutasType = TypeToken.getParameterized(
                ApiResponse.class,
                TypeToken.getParameterized(List.class, Ruta.class).getType()
        ).getType();

        ApiResponse<List<Ruta>> response = new Gson().fromJson(json, listRutasType);

        assertNotNull(response);
        assertTrue(response.isStatus());
        assertNotNull(response.getData());
        assertEquals(1, response.getData().size());

        Ruta ruta = response.getData().get(0);
        assertEquals(1, ruta.getRutaId());
        assertEquals("RUTA-NORTE-01", ruta.getCodigo());
        assertEquals("RUTA-NORTE-01", ruta.getNombre());
        assertEquals(2, ruta.getOperarioId());
        assertEquals(1, ruta.getVehiculoId());
        assertEquals(50.0f, ruta.getPorcentajeAvance(), 0.001f);
    }

    @Test
    public void apiPerfilUsuarioJson_deserializaCamposPerfilCorrectamente() {
        String json = "{"
                + "\"status\":true,"
                + "\"message\":\"Perfil obtenido correctamente\","
                + "\"data\":{"
                + "\"usuario_id\":1,"
                + "\"email\":\"supervisor@ecoruta.com\","
                + "\"correo\":\"supervisor@ecoruta.com\","
                + "\"nombre\":\"Carlos Mendoza Ruiz\","
                + "\"nombres\":\"Carlos\","
                + "\"apellidos\":\"Mendoza Ruiz\","
                + "\"rol\":\"Supervisor\","
                + "\"estado\":\"ACTIVO\","
                + "\"foto\":\"supervisor.png\","
                + "\"fecha_registro\":\"10-10-2026\""
                + "}"
                + "}";

        Type usuarioType = TypeToken.getParameterized(ApiResponse.class, Usuario.class).getType();
        ApiResponse<Usuario> response = new Gson().fromJson(json, usuarioType);

        assertNotNull(response);
        assertTrue(response.isStatus());
        assertNotNull(response.getData());

        Usuario u = response.getData();
        assertEquals(1, u.getUsuarioId());
        assertEquals("Carlos Mendoza Ruiz", u.getNombre());
        assertEquals("Carlos", u.getNombres());
        assertEquals("Mendoza Ruiz", u.getApellidos());
        assertEquals("supervisor@ecoruta.com", u.getCorreo());
        assertEquals("Supervisor", u.getRol());
        assertEquals("ACTIVO", u.getEstado());
        assertEquals("supervisor.png", u.getFoto());
        assertEquals("10-10-2026", u.getFechaRegistro());
    }

    @Test
    public void apiPerfilUsuarioJson_conEstadoNumerico1_retornaActivo() {
        String json = "{"
                + "\"status\":true,"
                + "\"message\":\"Perfil obtenido correctamente\","
                + "\"data\":{"
                + "\"id\":2,"
                + "\"nombre\":\"Juan Pérez Sánchez\","
                + "\"correo\":\"operario@ecoruta.com\","
                + "\"rol\":\"Operario\","
                + "\"estado\":1"
                + "}"
                + "}";

        Type usuarioType = TypeToken.getParameterized(ApiResponse.class, Usuario.class).getType();
        ApiResponse<Usuario> response = new Gson().fromJson(json, usuarioType);

        assertNotNull(response);
        assertNotNull(response.getData());
        assertEquals("ACTIVO", response.getData().getEstado());
        assertEquals("Juan", response.getData().getNombres());
        assertEquals("Pérez Sánchez", response.getData().getApellidos());
    }

    @Test
    public void rutaEntity_mapeaCorrectamenteModeloYCache() {
        Ruta ruta = new Ruta(
                10, "RUT-USAT-01", "2026-11-11", "En curso", "Mañana",
                2, "Juan Pérez", 1, "ABC-123", "Compactador",
                4, 2, 0, 50.0f, "2026-11-11 08:00:00", null
        );
        RutaEntity entity = RutaEntity.fromModel(ruta);
        Ruta restaurada = entity.toModel();

        assertEquals(10, restaurada.getRutaId());
        assertEquals("RUT-USAT-01", restaurada.getCodigo());
        assertEquals("En curso", restaurada.getEstado());
        assertEquals(50.0f, restaurada.getPorcentajeAvance(), 0.01f);
        assertEquals("ABC-123", restaurada.getPlacaVehiculo());
    }

    @Test
    public void puntoRutaEntity_mantieneRadioPorDefecto() {
        PuntoRuta punto = new PuntoRuta(
                1, 10, 1, 1, "Pendiente",
                null, null, null, null,
                "QR_PUNTO_001", "Puerta Principal", "Av. Escrivá",
                -6.7634, -79.8652, 0, null
        );
        assertEquals(50, punto.getRadioValidacion());
        PuntoRutaEntity entity = PuntoRutaEntity.fromModel(punto);
        assertEquals("QR_PUNTO_001", entity.toModel().getCodigoQr());
    }

    @Test
    public void operacionPendiente_conservaEstadoInicial() {
        OperacionPendienteEntity op = new OperacionPendienteEntity();
        op.setOperationId("uuid-1234");
        op.setTipoOperacion(OperacionPendienteEntity.TIPO_ATENDER_PUNTO);
        op.setEstadoSync(OperacionPendienteEntity.SYNC_PENDIENTE);

        assertNotNull(op.getOperationId());
        assertEquals("PENDIENTE", op.getEstadoSync());
    }

    @Test
    public void operacionPendiente_soportaIniciarRutaOffline() {
        OperacionPendienteEntity op = new OperacionPendienteEntity();
        op.setOperationId("op-start-route-999");
        op.setTipoOperacion(OperacionPendienteEntity.TIPO_INICIAR_RUTA);
        op.setIdRuta(42);
        op.setNombrePunto("RUTA-CENTRO-01");
        op.setEstadoSync(OperacionPendienteEntity.SYNC_PENDIENTE);
        op.setFechaCreacion("2026-11-18 16:30:00");

        assertEquals(OperacionPendienteEntity.TIPO_INICIAR_RUTA, op.getTipoOperacion());
        assertEquals(42, op.getIdRuta());
        assertEquals("RUTA-CENTRO-01", op.getNombrePunto());
        assertEquals("PENDIENTE", op.getEstadoSync());
        assertEquals("2026-11-18 16:30:00", op.getFechaCreacion());
    }

    @Test
    public void operacionPendiente_soportaFinalizarRutaOffline() {
        OperacionPendienteEntity op = new OperacionPendienteEntity();
        op.setOperationId("op-finish-route-777");
        op.setTipoOperacion(OperacionPendienteEntity.TIPO_FINALIZAR_RUTA);
        op.setIdRuta(42);
        op.setNombrePunto("RUTA-CENTRO-01");
        op.setObservacion("Culminación de recorrido offline");
        op.setEstadoSync(OperacionPendienteEntity.SYNC_PENDIENTE);
        op.setFechaCreacion("2026-11-18 17:30:00");

        assertEquals(OperacionPendienteEntity.TIPO_FINALIZAR_RUTA, op.getTipoOperacion());
        assertEquals(42, op.getIdRuta());
        assertEquals("RUTA-CENTRO-01", op.getNombrePunto());
        assertEquals("Culminación de recorrido offline", op.getObservacion());
        assertEquals("PENDIENTE", op.getEstadoSync());
    }
}
