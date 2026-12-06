package com.autobots.integracao;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ErrosIntegracao {
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<?> esperado(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).cacheControl(CacheControl.noStore()).body(Map.of("status",e.getStatusCode().value(),"mensagem",e.getReason()==null?"Consulta nao concluida":e.getReason()));}
    @ExceptionHandler(MethodArgumentTypeMismatchException.class) public ResponseEntity<?> tipo(){return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(Map.of("status",400,"mensagem","Parametro invalido"));}
}
