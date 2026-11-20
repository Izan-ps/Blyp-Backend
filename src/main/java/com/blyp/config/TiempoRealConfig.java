package com.blyp.config;

import com.blyp.repository.UsuarioRepository;
import com.blyp.tiemporeal.AvisoCambios;
import com.blyp.tiemporeal.EventosCompra;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Lista de la compra en directo: el aviso tras cada cambio y el latido de las conexiones. */
@Configuration
@EnableScheduling
public class TiempoRealConfig implements WebMvcConfigurer {

    private final AvisoCambios avisoCambios;

    public TiempoRealConfig(ObjectProvider<EventosCompra> eventos, ObjectProvider<UsuarioRepository> usuarios) {
        this.avisoCambios = new AvisoCambios(eventos, usuarios);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(avisoCambios).addPathPatterns("/api/compra/**", "/api/despensa/**");
    }
}
