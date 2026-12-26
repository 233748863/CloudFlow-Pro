package com.cloudflow.common.sensitive.config;

import com.cloudflow.common.sensitive.context.SensitiveContext;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import java.io.IOException;

/**
 * 确保请求级业务解敏上下文在每次 Servlet 请求前后强制清空，避免线程复用串号。
 */
public class SensitiveContextFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        SensitiveContext.clear();
        try {
            chain.doFilter(request, response);
        } finally {
            SensitiveContext.clear();
        }
    }
}
