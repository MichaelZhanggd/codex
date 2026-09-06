package com.example.agentdemo.chat;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(UpstreamServiceException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ApiError handleUpstreamFailure() {
        return new ApiError("UPSTREAM_ERROR", "上游模型服务调用失败");
    }

    @ExceptionHandler(UpstreamTimeoutException.class)
    @ResponseStatus(HttpStatus.GATEWAY_TIMEOUT)
    public ApiError handleUpstreamTimeout() {
        return new ApiError("UPSTREAM_TIMEOUT", "上游模型服务响应超时");
    }

    public record ApiError(String code, String message) {
    }
}
