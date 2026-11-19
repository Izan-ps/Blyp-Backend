package com.blyp.filter;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    @Test
    void laIpNoSeFalseaConLaPrimeraEntradaDeXForwardedFor() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("X-Forwarded-For", "1.2.3.4, 9.9.9.9");
        assertThat(RateLimitFilter.clientIp(req)).isEqualTo("9.9.9.9");
        req.addHeader("CF-Connecting-IP", "8.8.8.8");
        assertThat(RateLimitFilter.clientIp(req)).isEqualTo("8.8.8.8");
    }

    @Test
    void cambiarLaIpFalsaNoSaltaElLimiteDeAcceso() throws Exception {
        RateLimitFilter filtro = new RateLimitFilter();
        int bloqueadas = 0;
        for (int i = 0; i < 30; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/verificar");
            req.setRemoteAddr("10.0.0.1");
            req.addHeader("X-Forwarded-For", "1.1.1." + i + ", 5.5.5.5");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filtro.doFilter(req, res, new MockFilterChain());
            if (res.getStatus() == 429) bloqueadas++;
        }
        assertThat(bloqueadas).isEqualTo(15);
    }

    @Test
    void rechazaPeticionesDemasiadoGrandes() throws Exception {
        RateLimitFilter filtro = new RateLimitFilter();
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/despensa/entrada");
        req.setContent(new byte[2_000_000]);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filtro.doFilter(req, res, new MockFilterChain());
        assertThat(res.getStatus()).isEqualTo(413);
    }
}
