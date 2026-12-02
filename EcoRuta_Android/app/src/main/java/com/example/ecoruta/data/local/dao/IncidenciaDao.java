package com.example.ecoruta.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.ecoruta.data.local.entity.IncidenciaEntity;

import java.util.List;

@Dao
public interface IncidenciaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertarTodas(List<IncidenciaEntity> incidencias);

    @Query("SELECT * FROM incidencias WHERE idRuta = :idRuta ORDER BY incidenciaId DESC")
    List<IncidenciaEntity> obtenerPorRuta(int idRuta);

    @Query("DELETE FROM incidencias WHERE idRuta = :idRuta")
    void eliminarPorRuta(int idRuta);

    @Query("DELETE FROM incidencias")
    void eliminarTodas();
}
