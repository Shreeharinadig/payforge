package io.github.shreeharinadig.payforge.common.api;

import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * Wraps what our controllers return in {@link ApiResponse}, just before it becomes JSON.
 * {@code basePackages} limits this to PayForge, so /actuator/health keeps its usual format.
 */
@RestControllerAdvice(basePackages = "io.github.shreeharinadig.payforge")
public class ApiResponseWrapper implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return !returnType.getContainingClass().isAnnotationPresent(RawResponse.class);
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        // Errors are already wrapped. An empty body stays empty.
        if (body == null || body instanceof ApiResponse<?>) {
            return body;
        }
        return ApiResponse.success(body);
    }
}
