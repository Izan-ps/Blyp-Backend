package com.blyp.service;

import com.blyp.model.Role;
import com.blyp.model.Usuario;
import com.blyp.repository.UsuarioRepository;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.Subscription;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PagosService implements com.blyp.application.port.in.PagosUseCase {

    private static final Logger log = LoggerFactory.getLogger(PagosService.class);

    @Value("${stripe.secret-key:}")
    private String stripeSecretKey;

    @Value("${stripe.webhook-secret:}")
    private String webhookSecret;

    @Value("${stripe.price-id:}")
    private String priceId;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    /** FRONTEND_URL puede llevar varias webs separadas por comas (CORS); Stripe vuelve a la primera. */
    private String webPrincipal() {
        String primera = frontendUrl.split(",")[0].trim();
        return primera.endsWith("/") ? primera.substring(0, primera.length() - 1) : primera;
    }

    private final UsuarioRepository usuarioRepository;

    public PagosService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /** Crea una sesión de Stripe Checkout para la suscripción Pro y devuelve la URL de redirección. */
    public String crearSesion(String email) throws Exception {
        validarConfigStripe();
        Stripe.apiKey = stripeSecretKey;

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        SessionCreateParams.Builder builder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                .setSuccessUrl(webPrincipal() + "/pro?ok=1")
                .setCancelUrl(webPrincipal() + "/pro")
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setPrice(priceId)
                        .setQuantity(1L)
                        .build());

        if (usuario.getStripeCustomerId() != null) {
            builder.setCustomer(usuario.getStripeCustomerId());
        } else {
            builder.setCustomerEmail(email);
        }

        // guardamos el email en metadata para recuperarlo de forma fiable en el webhook
        builder.putMetadata("blyp_email", email);

        Session session = Session.create(builder.build());
        return session.getUrl();
    }

    /** Cancela la suscripción activa en Stripe y revierte el rol del usuario a ROLE_USER. */
    @Transactional
    public void cancelarSuscripcion(String email) throws Exception {
        validarConfigStripe();
        Stripe.apiKey = stripeSecretKey;

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        if (usuario.getStripeSubscriptionId() != null) {
            Subscription sub = Subscription.retrieve(usuario.getStripeSubscriptionId());
            sub.cancel();
        }

        usuario.setRole(Role.ROLE_USER);
        usuario.setStripeSubscriptionId(null);
        usuarioRepository.save(usuario);
    }

    /** Valida la firma del webhook de Stripe y procesa los eventos checkout.session.completed y customer.subscription.deleted. */
    @Transactional
    public void procesarWebhook(String payload, String sigHeader) {
        if (webhookSecret.isBlank()) {
            log.warn("Webhook de Stripe recibido pero STRIPE_WEBHOOK_SECRET no está configurado");
            return;
        }
        Stripe.apiKey = stripeSecretKey;

        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Firma de webhook inválida");
        }

        log.info("[Stripe webhook] tipo={}", event.getType());

        switch (event.getType()) {
            case "checkout.session.completed" -> {
                if (!(event.getDataObjectDeserializer().getObject().orElse(null) instanceof Session session)) {
                    log.warn("[Stripe webhook] session null o tipo inesperado"); break;
                }
                String email = session.getMetadata() != null
                        ? session.getMetadata().getOrDefault("blyp_email", "") : "";
                if (email.isBlank() && session.getCustomerEmail() != null) email = session.getCustomerEmail();
                log.info("[Stripe webhook] checkout.session.completed email={} customer={} subscription={}",
                        email, session.getCustomer(), session.getSubscription());
                if (email.isBlank()) { log.warn("[Stripe webhook] sin email, no se puede actualizar el usuario"); break; }
                final String emailFinal = email;
                usuarioRepository.findByEmail(emailFinal).ifPresentOrElse(u -> {
                    u.setRole(Role.ROLE_PRO);
                    u.setStripeCustomerId(session.getCustomer());
                    u.setStripeSubscriptionId(session.getSubscription());
                    usuarioRepository.save(u);
                    log.info("[Stripe webhook] Usuario {} actualizado a ROLE_PRO", u.getEmail());
                }, () -> log.warn("[Stripe webhook] Usuario no encontrado: {}", emailFinal));
            }
            case "customer.subscription.deleted" -> {
                if (!(event.getDataObjectDeserializer().getObject().orElse(null) instanceof Subscription sub)) break;
                log.info("[Stripe webhook] subscription.deleted id={}", sub.getId());
                usuarioRepository.findByStripeSubscriptionId(sub.getId()).ifPresent(u -> {
                    u.setRole(Role.ROLE_USER);
                    u.setStripeSubscriptionId(null);
                    usuarioRepository.save(u);
                    log.info("[Stripe webhook] Usuario {} revertido a ROLE_USER", u.getEmail());
                });
            }
            default -> log.debug("[Stripe webhook] evento ignorado: {}", event.getType());
        }
    }

    private void validarConfigStripe() {
        if (stripeSecretKey.isBlank() || priceId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El sistema de pagos no está configurado todavía.");
        }
    }
}
