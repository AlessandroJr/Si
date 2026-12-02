package com.example.ecoruta.ui.sync;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.ecoruta.R;
import com.example.ecoruta.adapter.OperacionPendienteAdapter;
import com.example.ecoruta.data.local.entity.OperacionPendienteEntity;
import com.example.ecoruta.data.repository.SupervisionRepository;
import com.example.ecoruta.databinding.FragmentSincronizacionBinding;
import com.example.ecoruta.sharedpreferences.SessionManager;
import com.example.ecoruta.util.NetworkUtils;
import com.example.ecoruta.worker.SyncScheduler;

public class SincronizacionFragment extends Fragment {

    private FragmentSincronizacionBinding binding;
    private SupervisionRepository supervisionRepository;
    private OperacionPendienteAdapter adapter;
    private SessionManager sessionManager;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSincronizacionBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        sessionManager = new SessionManager(requireContext());
        supervisionRepository = new SupervisionRepository(requireContext());

        adapter = new OperacionPendienteAdapter();
        binding.rvOperacionesSync.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvOperacionesSync.setAdapter(adapter);

        binding.txtSyncUltimaFecha.setText(getString(R.string.sync_last_date, sessionManager.getUltimaSincronizacion()));

        supervisionRepository.observarOperaciones().observe(getViewLifecycleOwner(), lista -> {
            if (binding == null) return;
            boolean vacia = lista == null || lista.isEmpty();
            binding.txtSyncEmpty.setVisibility(vacia ? View.VISIBLE : View.GONE);
            binding.rvOperacionesSync.setVisibility(vacia ? View.GONE : View.VISIBLE);
            adapter.actualizarLista(lista);

            int pendientes = 0;
            if (lista != null) {
                for (OperacionPendienteEntity op : lista) {
                    if (!OperacionPendienteEntity.SYNC_SINCRONIZADO.equals(op.getEstadoSync())) {
                        pendientes++;
                    }
                }
            }
            binding.txtSyncConteo.setText(getString(R.string.sync_pending_count, pendientes));
            binding.txtSyncUltimaFecha.setText(getString(R.string.sync_last_date, sessionManager.getUltimaSincronizacion()));
        });

        binding.btnSincronizarAhora.setOnClickListener(v -> {
            if (!NetworkUtils.hayConexionInternet(requireContext())) {
                Toast.makeText(requireContext(), getString(R.string.banner_offline_cache), Toast.LENGTH_LONG).show();
                return;
            }
            SyncScheduler.programarSincronizacion(requireContext());
            Toast.makeText(requireContext(), getString(R.string.msg_sync_enqueued), Toast.LENGTH_SHORT).show();
        });

        binding.btnLimpiarSincronizadas.setOnClickListener(v -> {
            supervisionRepository.limpiarSincronizadas();
            Toast.makeText(requireContext(), getString(R.string.msg_sync_cleared), Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
