package com.example.ecoruta.data.local.database;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.example.ecoruta.data.local.dao.IncidenciaDao;
import com.example.ecoruta.data.local.dao.OperacionPendienteDao;
import com.example.ecoruta.data.local.dao.PuntoRutaDao;
import com.example.ecoruta.data.local.dao.RutaDao;
import com.example.ecoruta.data.local.entity.IncidenciaEntity;
import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.data.local.entity.PuntoRutaEntity;
import com.example.ecoruta.data.local.entity.RutaEntity;

@Database(
        entities = {
                RutaEntity.class,
                PuntoRutaEntity.class,
                IncidenciaEntity.class,
                OperacionPendienteEntity.class
        },
        version = 1,
        exportSchema = false
)
public abstract class EcoRutaDatabase extends RoomDatabase {

    public abstract RutaDao rutaDao();
    public abstract PuntoRutaDao puntoRutaDao();
    public abstract IncidenciaDao incidenciaDao();
    public abstract OperacionPendienteDao operacionPendienteDao();

    private static volatile EcoRutaDatabase INSTANCE;

    public static EcoRutaDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (EcoRutaDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            EcoRutaDatabase.class,
                            "ecoruta.db"
                    ).build();
                }
            }
        }
        return INSTANCE;
    }
}
