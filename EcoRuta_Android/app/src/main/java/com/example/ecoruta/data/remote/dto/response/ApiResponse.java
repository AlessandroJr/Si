package com.example.ecoruta.data.remote.dto.response;

public class ApiResponse<T> {
    private T data;
    private String message;
    private boolean status;

    public T getData() {
        return data;
    }

    public String getMessage() {
        return message;
    }

    public boolean isStatus() {
        return status;
    }
}
