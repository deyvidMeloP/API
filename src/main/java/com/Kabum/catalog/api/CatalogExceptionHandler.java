package com.Kabum.catalog.api;

import jakarta.servlet.http.HttpServletRequest;
import com.Kabum.catalog.home.CatalogHomeController;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import static com.Kabum.catalog.api.CatalogDtos.*;

@RestControllerAdvice(assignableTypes = { CatalogController.class, CatalogHomeController.class, com.Kabum.catalog.cart.CartController.class }) public class CatalogExceptionHandler {
    @ExceptionHandler(CatalogRequestException.class) public ResponseEntity<ApiProblem> request(CatalogRequestException error, HttpServletRequest request) {
        return response(error.status(), error.getMessage(), request);
    }
    @ExceptionHandler(Exception.class) public ResponseEntity<ApiProblem> unexpected(Exception error, HttpServletRequest request) {
        return response(500, "Não foi possível consultar o catálogo", request);
    }

    private ResponseEntity<ApiProblem> response(int status, String detail, HttpServletRequest request) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(new ApiProblem("about:blank", status == 404 ? "Não encontrado" : status == 400 ? "Consulta inválida" : "Falha no catálogo", status, detail, request.getRequestURI(), null));
    }
}
