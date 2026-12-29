package com.dodibo.learncore.handler;

import com.dodibo.learncore.exception.*;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.mail.MessagingException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Set;
import java.util.TreeSet;

import static com.dodibo.learncore.handler.BusinessErrorCode.*;
import static org.springframework.http.HttpStatus.*;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceAlreadyExistsException.class)
    public ResponseEntity<ExceptionResponse> handleException(ResourceAlreadyExistsException exp){
        return ResponseEntity.status(BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(RESOURCE_ALREADY_EXISTS.getCode())
                        .businessErrorDescription(RESOURCE_ALREADY_EXISTS.getDescription())
                        .error(exp.getMessage())
                        .build()

                );
    }

    @ExceptionHandler(AccountAlreadyExistsException.class)
    public ResponseEntity<ExceptionResponse> handleException(AccountAlreadyExistsException exp) {
        return ResponseEntity.status(exp.getCode().getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(exp.getCode().getCode())
                        .businessErrorDescription(exp.getCode().getDescription())
                        .error(exp.getMessage())
                        .build());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponse> handleException(MethodArgumentNotValidException exp) {
        Set<String> errors = new TreeSet<>();
        exp.getBindingResult().getAllErrors().forEach(error -> errors.add(describe(error)));

        return ResponseEntity.status(BAD_REQUEST)
                .body(ExceptionResponse.builder().validationErrors(errors).build());
    }

    /** "categoryUuid: must not be blank", or only the message when the rule covers the whole request. */
    private static String describe(ObjectError error) {
        return error instanceof FieldError fieldError
                ? fieldError.getField() + ": " + error.getDefaultMessage()
                : String.valueOf(error.getDefaultMessage());
    }

    /** Invalid JSON or a value of the wrong type, such as an unknown enum or a badly written date. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ExceptionResponse> handleException(HttpMessageNotReadableException exp) {
        return ResponseEntity.status(BAD_REQUEST)
                .body(ExceptionResponse.builder().error("The request body is missing or badly formatted").build());
    }

    /** A path or query value of the wrong type, such as an unknown enum. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ExceptionResponse> handleException(MethodArgumentTypeMismatchException exp) {
        return ResponseEntity.status(BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .error("Invalid value for " + exp.getName() + ": " + exp.getValue()).build());
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ExceptionResponse> handleException(LockedException exp) {
        return ResponseEntity.status(UNAUTHORIZED)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ACCOUNT_LOCKED.getCode())
                        .businessErrorDescription(ACCOUNT_LOCKED.getDescription())
                        .error(exp.getMessage())
                        .build());
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ExceptionResponse> handleException(DisabledException exp) {
        return ResponseEntity.status(UNAUTHORIZED)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ACCOUNT_DISABLED.getCode())
                        .businessErrorDescription(ACCOUNT_DISABLED.getDescription())
                        .error("This account is not activated yet. Use the code sent to your email address.")
                        .build());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ExceptionResponse> handleException(BadCredentialsException exp) {
        String message = exp.getMessage() != null ? exp.getMessage() : "Login and / or Password is incorrect";
        return ResponseEntity.status(UNAUTHORIZED)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(BAD_CREDENTIALS.getCode())
                        .businessErrorDescription(BAD_CREDENTIALS.getDescription())
                        .error(message)
                        .build());
    }

    @ExceptionHandler(TenantSelectionRequiredException.class)
    public ResponseEntity<ExceptionResponse> handleException(TenantSelectionRequiredException exp) {
        return ResponseEntity.status(CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(TENANT_SELECTION_REQUIRED.getCode())
                        .businessErrorDescription(TENANT_SELECTION_REQUIRED.getDescription())
                        .error(exp.getMessage())
                        .tenants(exp.getTenants())
                        .build());
    }

    @ExceptionHandler(FileUploadException.class)
    public ResponseEntity<ExceptionResponse> handleFileUploadException(FileUploadException exp) {
        return ResponseEntity.status(exp.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(exp.getErrorCode().getCode())
                        .businessErrorDescription(exp.getErrorCode().getDescription())
                        .error(exp.getMessage())
                        .build());
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ExceptionResponse> handleMaxUploadSizeExceeded(
            org.springframework.web.multipart.MaxUploadSizeExceededException exp
    ) {
        return ResponseEntity.status(BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(FILE_TOO_LARGE.getCode())
                        .businessErrorDescription(FILE_TOO_LARGE.getDescription())
                        .error("Uploaded file exceeds the maximum allowed size")
                        .build());
    }

    @ExceptionHandler(org.springframework.web.multipart.MultipartException.class)
    public ResponseEntity<ExceptionResponse> handleMultipartException(
            org.springframework.web.multipart.MultipartException exp
    ) {
        return ResponseEntity.status(BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(FILE_UPLOAD_FAILED.getCode())
                        .businessErrorDescription(FILE_UPLOAD_FAILED.getDescription())
                        .error(exp.getMostSpecificCause().getMessage())
                        .build());
    }

    @ExceptionHandler(MessagingException.class)
    public ResponseEntity<ExceptionResponse> handleException(MessagingException exp) {
        return ResponseEntity.status(INTERNAL_SERVER_ERROR)
                .body(ExceptionResponse.builder().error(exp.getMessage()).build());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ExceptionResponse> handleException(ObjectOptimisticLockingFailureException exception) {
        return ResponseEntity.status(CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(CONCURRENT_MODIFICATION.getCode())
                        .businessErrorDescription(CONCURRENT_MODIFICATION.getDescription())
                        .error("Concurrent modification")
                        .build());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleException(DataIntegrityViolationException exception) {
        return ResponseEntity.status(CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(399)
                        .businessErrorDescription("Duplicated entry " + exception.getMessage())
                        .error("Error occurred")
                        .build());
    }

    @ExceptionHandler(OperationNotPermittedException.class)
    public ResponseEntity<ExceptionResponse> handleException(OperationNotPermittedException exp) {
        return ResponseEntity.status(BAD_REQUEST)
                .body(ExceptionResponse.builder().error(exp.getMessage()).build());
    }

    @ExceptionHandler(RoleAssignmentException.class)
    public ResponseEntity<ExceptionResponse> handleException(RoleAssignmentException exp) {
        return ResponseEntity.status(BAD_REQUEST)
                .body(ExceptionResponse.builder().error(exp.getMessage()).build());
    }

    @ExceptionHandler({TenantAccessDeniedException.class, AccessDeniedException.class})
    public ResponseEntity<ExceptionResponse> handleAccessDenied(RuntimeException exp) {
        return ResponseEntity.status(FORBIDDEN)
                .body(ExceptionResponse.builder().error(exp.getMessage()).build());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleNotFound(ResourceNotFoundException exp) {
        return ResponseEntity.status(NOT_FOUND)
                .body(ExceptionResponse.builder().error(exp.getMessage()).build());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleException(Exception exp) {
        exp.printStackTrace();
        return ResponseEntity.status(INTERNAL_SERVER_ERROR)
                .body(ExceptionResponse.builder()
                        .businessErrorDescription("Internal error, please contact the admin")
                        .error(exp.getMessage())
                        .build());
    }
}
