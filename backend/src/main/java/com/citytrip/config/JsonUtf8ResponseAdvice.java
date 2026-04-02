package com.citytrip.config;

import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.nio.charset.StandardCharsets;

/**
 * JSON 响应编码修正器，统一补充 UTF-8，避免中文返回乱码。
 */
@RestControllerAdvice
public class JsonUtf8ResponseAdvice implements ResponseBodyAdvice<Object> {

    /**
     * 判断当前响应是否需要经过 JSON UTF-8 编码修正。
     */
    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    /**
     * 在响应写出前补充 JSON UTF-8 Content-Type，保证中文正常显示。
     */
    @Override
    public Object beforeBodyWrite(Object body,
                                  MethodParameter returnType,
                                  MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request,
                                  ServerHttpResponse response) {
        if (selectedContentType != null && isJsonLike(selectedContentType)) {
            response.getHeaders().setContentType(
                    new MediaType(selectedContentType.getType(), selectedContentType.getSubtype(), StandardCharsets.UTF_8)
            );
        }
        return body;
    }

    /**
     * 根据 mediaType 判断当前业务条件是否成立。
     */
    private boolean isJsonLike(MediaType mediaType) {
        if (mediaType == null) {
            return false;
        }
        if (MediaType.APPLICATION_JSON.includes(mediaType)) {
            return true;
        }
        String subtype = mediaType.getSubtype();
        return subtype != null && subtype.endsWith("+json");
    }
}
