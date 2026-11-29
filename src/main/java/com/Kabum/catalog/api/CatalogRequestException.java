package com.Kabum.catalog.api;

public class CatalogRequestException extends RuntimeException {
    private final int status;

    public CatalogRequestException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }

    public static CatalogRequestException invalid(String message) {
        return new CatalogRequestException(400, message);
    }

    public static CatalogRequestException missing() {
        return new CatalogRequestException(404, "Recurso de catálogo não encontrado");
    }
}
