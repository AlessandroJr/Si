package com.example.ecoruta.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;

import java.util.List;

@Dao
public interface OperacionPendienteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertar(OperacionPendienteEntity operacion);

    @Query("SELECT * FROM operaciones_pendientes WHERE estadoSync IN ('PENDIENTE', 'ERROR') ORDER BY fechaCreacion ASC")
    List<OperacionPendienteEntity> obtenerPendientesPorSincronizar();

    @Query("SELECT * FROM operaciones_pendientes ORDER BY fechaCreacion DESC")
    LiveData<List<OperacionPendienteEntity>> observarTodas();

    @Query("SELECT COUNT(*) FROM operaciones_pendientes WHERE estadoSync IN ('PENDIENTE', 'ERROR')")
    LiveData<Integer> contarPendientesLive();

    @Query("SELECT COUNT(*) FROM operaciones_pendientes WHERE estadoSync IN ('PENDIENTE', 'ERROR')")
    int contarPendientes();

    @Query("SELECT COUNT(*) FROM operaciones_pendientes WHERE idRuta = :idRuta AND tipoOperacion = 'INICIAR_RUTA' AND estadoSync IN ('PENDIENTE', 'ERROR')")
    int contarInicioRutaPendiente(int idRuta);

    @Query("SELECT COUNT(*) FROM operaciones_pendientes WHERE idRuta = :idRuta AND tipoOperacion = 'FINALIZAR_RUTA' AND estadoSync IN ('PENDIENTE', 'ERROR')")
    int contarFinalizarRutaPendiente(int idRuta);

    @Query("UPDATE operaciones_pendientes SET estadoSync = :estadoSync, intentos = intentos + 1, ultimoError = :error WHERE operationId = :operationId")
    void actualizarEstado(String operationId, String estadoSync, String error);

    @Query("DELETE FROM operaciones_pendientes WHERE estadoSync = 'SINCRONIZADO'")
    void limpiarSincronizadas();

    @Query("DELETE FROM operaciones_pendientes")
    void eliminarTodas();
}
