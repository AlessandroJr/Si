package com.example.ecoruta.data.remote.dto.request;

public class AtenderPuntoRequest {
    private final String codigo_qr;
    private final double lat_registro;
    private final double lon_registro;
    private final String observacion;
    private final String client_operation_id;

    public AtenderPuntoRequest(String codigoQr, double latRegistro, double lonRegistro,
                               String observacion, String clientOperationId) {
        this.codigo_qr = codigoQr;
        this.lat_registro = latRegistro;
        this.lon_registro = lonRegistro;
        this.observacion = observacion;
        this.client_operation_id = clientOperationId;
    }
}
