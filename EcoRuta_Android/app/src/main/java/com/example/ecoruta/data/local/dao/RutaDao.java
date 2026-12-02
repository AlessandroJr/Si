package com.example.ecoruta.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.ecoruta.data.local.entity.RutaEntity;

import java.util.List;

@Dao
public interface RutaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertarTodas(List<RutaEntity> rutas);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertar(RutaEntity ruta);

    @Query(
            "SELECT * FROM rutas " +
            "WHERE (:estado IS NULL OR estado = :estado) " +
            "AND (:fecha IS NULL OR fecha LIKE :fecha || '%') " +
            "AND (:busqueda IS NULL OR LOWER(codigo) LIKE '%' || LOWER(:busqueda) || '%') " +
            "ORDER BY fecha DESC, codigo ASC"
    )
    List<RutaEntity> buscar(String estado, String fecha, String busqueda);

    @Query("SELECT * FROM rutas WHERE rutaId = :rutaId LIMIT 1")
    RutaEntity obtenerPorId(int rutaId);

    @Query("UPDATE rutas SET estado = :estado WHERE rutaId = :rutaId")
    void actualizarEstado(int rutaId, String estado);

    @Query("DELETE FROM rutas")
    void eliminarTodas();
}
