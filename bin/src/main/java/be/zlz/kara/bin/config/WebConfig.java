package be.zlz.kara.bin.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.filter.UrlHandlerFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@Configuration
public class WebConfig {

    /**
     * Spring 5 matched "/api/v1/bins/" to "/api/v1/bins". Spring 6 turned that off by default and Spring 7 removed the
     * option, so the trailing slash is stripped before the request reaches the dispatcher instead.
     */
    @Bean
    public FilterRegistrationBean<OncePerRequestFilter> trailingSlashFilter() {
        UrlHandlerFilter delegate = UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest().build();
        FilterRegistrationBean<OncePerRequestFilter> registration = new FilterRegistrationBean<>(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                    throws ServletException, IOException {
                if (request.getRequestURI().endsWith("//")) {
                    chain.doFilter(request, response); // Spring 5 did not match these either, e.g. "//" is a 404
                } else {
                    delegate.doFilter(request, response, chain);
                }
            }
        });
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
