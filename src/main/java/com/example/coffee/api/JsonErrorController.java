package com.example.coffee.api;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@Hidden
@RestController
public class JsonErrorController implements ErrorController {
  public record ErrorResponse(int status, String error) {}

  @RequestMapping("/error")
  ResponseEntity<ErrorResponse> error(HttpServletRequest request) {
    Object value = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
    HttpStatus status = value instanceof Integer code ? HttpStatus.resolve(code) : null;
    if (status == null) status = HttpStatus.INTERNAL_SERVER_ERROR;
    return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
        .body(new ErrorResponse(status.value(), status.getReasonPhrase()));
  }
}
