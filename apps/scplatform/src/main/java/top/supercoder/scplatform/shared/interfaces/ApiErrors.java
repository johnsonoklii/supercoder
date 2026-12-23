package top.supercoder.scplatform.shared.interfaces;

import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import top.supercoder.scplatform.shared.domain.BusinessException;

@RestControllerAdvice
public class ApiErrors {
  @ExceptionHandler(BusinessException.class)
  ResponseEntity<?> business(BusinessException error) {
    int status =
        switch (error.kind()) {
          case INVALID -> 400;
          case UNAUTHORIZED -> 401;
          case FORBIDDEN -> 403;
          case NOT_FOUND -> 404;
          case CONFLICT -> 409;
        };
    return ResponseEntity.status(status).body(Map.of("message", error.getMessage()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<?> conflict(DataIntegrityViolationException error) {
    return ResponseEntity.status(409).body(Map.of("message", "邮箱或项目标识已存在，或数据仍被使用"));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<?> validation(MethodArgumentNotValidException error) {
    String message =
        error.getBindingResult().getFieldErrors().stream()
            .map(field -> field.getField() + ": " + field.getDefaultMessage())
            .findFirst()
            .orElse("请检查填写内容");
    return ResponseEntity.badRequest().body(Map.of("message", message));
  }

  @ExceptionHandler({
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class
  })
  ResponseEntity<?> malformed(Exception error) {
    return ResponseEntity.badRequest().body(Map.of("message", "请求格式不正确"));
  }
}
