package com.agent.controller;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.agent.common.AgentException;

/**
 全局异常处理器，将 AgentException（及其他异常）转换为统一的 JSON 错误响应。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AgentException.class)
    public ResponseEntity<Map<String, Object>> handleAgentException(AgentException e) {
        log.warn("AgentException: [{}] {}", e.code(), e.getMessage());
        return ResponseEntity
                .status(toHttpStatus(e.code()))
                .body(Map.of(
                        "error", true,
                        "code", e.code(),
                        "message", e.getMessage()
                ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("Bad request: {}", e.getMessage());
        return ResponseEntity.badRequest().body(Map.of(
                "error", true,
                "code", 1001,
                "message", e.getMessage()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception e) {
        log.error("Unhandled exception", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "error", true,
                "code", 1000,
                "message", "Internal server error: " + e.getMessage()
        ));
    }

    private HttpStatus toHttpStatus(int code) {
        if (code >= 2000 && code < 3000) return HttpStatus.NOT_FOUND;
        if (code >= 3000 && code < 4000) return HttpStatus.BAD_GATEWAY;
        if (code >= 4000 && code < 5000) return HttpStatus.UNPROCESSABLE_ENTITY;
        if (code >= 5000 && code < 6000) return HttpStatus.INTERNAL_SERVER_ERROR;
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
