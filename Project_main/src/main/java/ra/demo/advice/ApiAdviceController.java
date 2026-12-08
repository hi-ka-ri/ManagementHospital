package ra.demo.advice;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.FileStorageException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.exception.TooManyRequestsException;
import ra.demo.model.dto.response.ErrorResponse;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class ApiAdviceController {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException e, HttpServletRequest req) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(x -> x.getField() + ": " + x.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return error(HttpStatus.BAD_REQUEST, msg, req);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(ResourceNotFoundException e, HttpServletRequest r) {
        return error(HttpStatus.NOT_FOUND, e.getMessage(), r);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> conflict(ConflictException e, HttpServletRequest r) {
        return error(HttpStatus.CONFLICT, e.getMessage(), r);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> dataIntegrity(DataIntegrityViolationException e, HttpServletRequest r) {
        log.warn("Data integrity violation at {}: {}", r.getRequestURI(), e.getMostSpecificCause().getMessage());
        return error(HttpStatus.CONFLICT, "Dữ liệu bị trùng lặp hoặc vi phạm ràng buộc hệ thống", r);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> api(ApiException e, HttpServletRequest r) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage(), r);
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ErrorResponse> forbiddenBusiness(ForbiddenException e, HttpServletRequest r) {
        return error(HttpStatus.FORBIDDEN, e.getMessage(), r);
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ErrorResponse> tooManyRequests(TooManyRequestsException e, HttpServletRequest r) {
        return error(HttpStatus.TOO_MANY_REQUESTS, e.getMessage(), r);
    }

    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<ErrorResponse> storage(FileStorageException e, HttpServletRequest r) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), r);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> badCredentials(BadCredentialsException e, HttpServletRequest r) {
        return error(HttpStatus.UNAUTHORIZED, "Tên đăng nhập hoặc mật khẩu không chính xác", r);
    }

    @ExceptionHandler({AuthorizationDeniedException.class, AccessDeniedException.class})
    public ResponseEntity<ErrorResponse> forbidden(Exception e, HttpServletRequest r) {
        return error(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập tài nguyên này", r);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> method(HttpRequestMethodNotSupportedException e, HttpServletRequest r) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "Phương thức HTTP không được hỗ trợ", r);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> noResource(NoResourceFoundException e, HttpServletRequest r) {
        return error(HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên yêu cầu", r);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> other(Exception e, HttpServletRequest r) {
        log.error("Unhandled exception at {}", r.getRequestURI(), e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Đã xảy ra lỗi hệ thống, vui lòng thử lại sau", r);
    }

    private ResponseEntity<ErrorResponse> error(HttpStatus s, String m, HttpServletRequest r) {
        return ResponseEntity.status(s).body(ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(s.value())
                .error(s.getReasonPhrase())
                .message(m)
                .path(r.getRequestURI())
                .build());
    }
}
