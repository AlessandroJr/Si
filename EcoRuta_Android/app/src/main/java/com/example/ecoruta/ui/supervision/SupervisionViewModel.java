package com.example.ecoruta.ui.supervision;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.ecoruta.data.model.ResumenSupervision;
import com.example.ecoruta.data.remote.dto.response.ApiResponse;
import com.example.ecoruta.data.repository.SupervisionRepository;
import com.example.ecoruta.util.Helper;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SupervisionViewModel extends AndroidViewModel {

    private final SupervisionRepository repository;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<ResumenSupervision> resumen = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();

    public SupervisionViewModel(@NonNull Application application) {
        super(application);
        repository = new SupervisionRepository(application);
    }

    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<ResumenSupervision> getResumen() { return resumen; }
    public LiveData<String> getError() { return error; }

    public void cargarResumen(String fecha) {
        loading.setValue(true);
        error.setValue(null);

        repository.obtenerResumen(fecha, new Callback<ApiResponse<ResumenSupervision>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<ResumenSupervision>> call,
                                   @NonNull Response<ApiResponse<ResumenSupervision>> response) {
                loading.setValue(false);
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    resumen.setValue(response.body().getData());
                } else {
                    error.setValue(Helper.extraerMensajeError(response, "No se pudo obtener el resumen"));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<ResumenSupervision>> call, @NonNull Throwable t) {
                loading.setValue(false);
                error.setValue(Helper.describirErrorRed(t));
            }
        });
    }
}
