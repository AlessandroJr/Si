package com.example.ecoruta.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.example.ecoruta.data.local.dao.OperacionPendienteDao;
import com.example.ecoruta.data.local.database.EcoRutaDatabase;
import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.data.model.ResumenSupervision;
import com.example.ecoruta.data.remote.RetrofitClient;
import com.example.ecoruta.data.remote.api.ApiService;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Callback;

public class SupervisionRepository {

    private final ApiService apiService;
    private final OperacionPendienteDao opDao;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public SupervisionRepository(Context context) {
        this.apiService = RetrofitClient.createService();
        this.opDao = EcoRutaDatabase.getInstance(context).operacionPendienteDao();
    }

    public void obtenerResumen(String fecha, Callback<ApiResponse<ResumenSupervision>> callback) {
        apiService.obtenerResumenSupervision(fecha).enqueue(callback);
    }

    public LiveData<Integer> observarConteoPendientes() {
        return opDao.contarPendientesLive();
    }

    public LiveData<List<OperacionPendienteEntity>> observarOperaciones() {
        return opDao.observarTodas();
    }

    public void limpiarSincronizadas() {
        executor.execute(opDao::limpiarSincronizadas);
    }
}
