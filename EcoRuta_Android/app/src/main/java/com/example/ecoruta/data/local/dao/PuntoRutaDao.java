package com.example.ecoruta.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.ecoruta.data.local.entity.PuntoRutaEntity;

import java.util.List;

@Dao
public interface PuntoRutaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertarTodos(List<PuntoRutaEntity> puntos);

    @Query("SELECT * FROM puntos_ruta WHERE idRuta = :idRuta ORDER BY orden ASC")
    List<PuntoRutaEntity> obtenerPorRuta(int idRuta);

    @Query("SELECT COUNT(*) FROM puntos_ruta WHERE idRuta = :idRuta AND LOWER(estado) = 'pendiente'")
    int contarPuntosPendientes(int idRuta);

    @Query(
            "UPDATE puntos_ruta " +
            "SET estado = :estado, fechaAtencion = :fechaAtencion, observacion = :observacion " +
            "WHERE id = :rutaPuntoId"
    )
    void actualizarEstadoLocal(int rutaPuntoId, String estado, String fechaAtencion, String observacion);

    @Query("DELETE FROM puntos_ruta WHERE idRuta = :idRuta")
    void eliminarPorRuta(int idRuta);

    @Query("DELETE FROM puntos_ruta")
    void eliminarTodos();
}
