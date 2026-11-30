package br.edu.utfpr.pb.pw44s.server.error;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class ExceptionHandlerAdvice {

    private static final Logger log = LoggerFactory.getLogger(ExceptionHandlerAdvice.class);

    // ----- Bean Validation em @RequestBody -----
    @ExceptionHandler({MethodArgumentNotValidException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handlerValidationException(MethodArgumentNotValidException exception, HttpServletRequest request) {
        BindingResult result = exception.getBindingResult();
        Map<String, String> validationErrors = new HashMap<>();
        for (FieldError fieldError : result.getFieldErrors()) {
            validationErrors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return new ApiError(HttpStatus.BAD_REQUEST.value(), "Falha na validacao dos dados.",
                request.getServletPath(), validationErrors);
    }

    // ----- Bean Validation em @RequestParam / @PathVariable -----
    @ExceptionHandler({ConstraintViolationException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handlerConstraintViolation(ConstraintViolationException exception, HttpServletRequest request) {
        Map<String, String> validationErrors = new HashMap<>();
        for (ConstraintViolation<?> v : exception.getConstraintViolations()) {
            String path = v.getPropertyPath() != null ? v.getPropertyPath().toString() : "parametro";
            validationErrors.put(path, v.getMessage());
        }
        return new ApiError(HttpStatus.BAD_REQUEST.value(), "Falha na validacao dos parametros.",
                request.getServletPath(), validationErrors);
    }

    // ----- Parametro obrigatorio ausente -----
    @ExceptionHandler({MissingServletRequestParameterException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handlerMissingParam(MissingServletRequestParameterException exception, HttpServletRequest request) {
        return new ApiError(HttpStatus.BAD_REQUEST.value(),
                "Parametro obrigatorio ausente: " + exception.getParameterName(),
                request.getServletPath(), null);
    }

    // ----- Regras de negocio (IllegalStateException) e argumento invalido -----
    @ExceptionHandler({IllegalStateException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handlerIllegalState(IllegalStateException exception, HttpServletRequest request) {
        String message = exception.getMessage() != null ? exception.getMessage() : "Operacao invalida.";
        return new ApiError(HttpStatus.BAD_REQUEST.value(), message, request.getServletPath(), null);
    }

    @ExceptionHandler({IllegalArgumentException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handlerIllegalArgument(IllegalArgumentException exception, HttpServletRequest request) {
        String message = exception.getMessage() != null ? exception.getMessage() : "Argumento invalido.";
        return new ApiError(HttpStatus.BAD_REQUEST.value(), message, request.getServletPath(), null);
    }

    // ----- JSON malformado -----
    @ExceptionHandler({HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handlerMessageNotReadable(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return new ApiError(HttpStatus.BAD_REQUEST.value(),
                "Corpo da requisicao invalido ou mal formatado.",
                request.getServletPath(), null);
    }

    // ----- Autenticacao / autorizacao -----
    @ExceptionHandler({DisabledException.class})
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiError handlerDisabled(DisabledException exception, HttpServletRequest request) {
        return new ApiError(HttpStatus.FORBIDDEN.value(),
                "Conta inativa. Aguarde um administrador ativar seu acesso.",
                request.getServletPath(), null);
    }

    @ExceptionHandler({AccessDeniedException.class})
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiError handlerAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        return new ApiError(HttpStatus.FORBIDDEN.value(),
                "Acesso negado para esse recurso.",
                request.getServletPath(), null);
    }

    // ----- Entidade nao encontrada -----
    @ExceptionHandler({EntityNotFoundException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handlerEntityNotFound(EntityNotFoundException exception, HttpServletRequest request) {
        String message = exception.getMessage() != null ? exception.getMessage() : "Registro nao encontrado.";
        return new ApiError(HttpStatus.NOT_FOUND.value(), message, request.getServletPath(), null);
    }

    // ----- ResponseStatusException (usada em Controllers com codigos explicitos) -----
    @ExceptionHandler({ResponseStatusException.class})
    public org.springframework.http.ResponseEntity<ApiError> handlerResponseStatus(ResponseStatusException exception,
                                                                                   HttpServletRequest request) {
        int status = exception.getStatusCode().value();
        String message = exception.getReason() != null ? exception.getReason() : exception.getMessage();
        return org.springframework.http.ResponseEntity.status(status)
                .body(new ApiError(status, message, request.getServletPath(), null));
    }

    // ----- Conflito de banco (unique, foreign key, etc.) -----
    @ExceptionHandler({DataIntegrityViolationException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handlerDataIntegrity(DataIntegrityViolationException exception, HttpServletRequest request) {
        return new ApiError(HttpStatus.CONFLICT.value(),
                "Conflito de dados: operacao viola uma restricao de integridade.",
                request.getServletPath(), null);
    }

    // ----- Upload maior que o permitido -----
    @ExceptionHandler({MaxUploadSizeExceededException.class})
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ApiError handlerMaxUploadSize(MaxUploadSizeExceededException exception, HttpServletRequest request) {
        return new ApiError(HttpStatus.PAYLOAD_TOO_LARGE.value(),
                "Arquivo excede o tamanho maximo permitido.",
                request.getServletPath(), null);
    }

    // ----- Fallback -----
    @ExceptionHandler({Exception.class})
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiError handlerGeneric(Exception exception, HttpServletRequest request) {
        log.error("Erro nao tratado em {}: {}", request.getServletPath(), exception.toString(), exception);
        return new ApiError(HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Erro interno. Tente novamente em instantes.",
                request.getServletPath(), null);
    }
}
