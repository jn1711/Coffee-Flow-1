package com.example.coffee.api;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 10)
@Component
public class DeprecationFilter extends OncePerRequestFilter {
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    if (path.equals("/api/v1") || path.startsWith("/api/v1/")) {
      response.setHeader("Deprecation", "@1796601600");
      response.setHeader("Sunset", "Mon, 07 Jun 2027 00:00:00 GMT");
      response.setHeader(
          "Link", "<" + path.replaceFirst("^/api/v1", "/api/v2") + ">; rel=\"successor-version\"");
    }
    chain.doFilter(request, response);
  }
}
