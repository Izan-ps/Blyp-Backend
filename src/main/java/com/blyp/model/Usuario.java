package com.blyp.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

@Entity
@Table(name = "usuario")
public class Usuario implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 50)
    private String nombre;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 128)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.ROLE_USER;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private boolean verificado = false;

    @Column(name = "has2fa", nullable = false)
    private boolean has2fa = false;

    /** Las sesiones (JWT) emitidas antes de esta fecha ya no valen: se pone al cambiar la contraseña. */
    /** Si comparte casa: id del dueño de la despensa compartida (todo se hace sobre la suya). */
    @Column(name = "hogar_de")
    private UUID hogarDe;

    /** Código para invitar a otros a compartir su despensa (solo el dueño de la casa). */
    @Column(name = "codigo_hogar", length = 12, unique = true)
    private String codigoHogar;

    /** Calculado al cargar el usuario: la casa que comparte es Pro (no se guarda). */
    @Transient
    private boolean proPorHogar = false;

    @Column(name = "sesiones_desde")
    private LocalDateTime sesionesDesde;

    @Column(name = "stripe_customer_id", length = 100)
    private String stripeCustomerId;

    @Column(name = "stripe_subscription_id", length = 100)
    private String stripeSubscriptionId;

    /** Foto de perfil opcional: imagen pequeña (máx. 512 px) como data URL. */
    @Column(name = "foto", length = 200_000)
    private String foto;

    public String getFoto() { return foto; }
    public void setFoto(String foto) { this.foto = foto; }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // Quien comparte la casa de alguien Pro tiene también las funciones Pro
        if (proPorHogar && role == Role.ROLE_USER) return List.of(new SimpleGrantedAuthority(Role.ROLE_PRO.name()));
        return List.of(new SimpleGrantedAuthority(role.name()));
    }

    public UUID getHogarDe() { return hogarDe; }
    public void setHogarDe(UUID hogarDe) { this.hogarDe = hogarDe; }
    public String getCodigoHogar() { return codigoHogar; }
    public void setCodigoHogar(String codigoHogar) { this.codigoHogar = codigoHogar; }
    public boolean isProPorHogar() { return proPorHogar; }
    public void setProPorHogar(boolean proPorHogar) { this.proPorHogar = proPorHogar; }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }


    public boolean isPro() { return role == Role.ROLE_PRO || role == Role.ROLE_ADMIN || proPorHogar; }
    public LocalDateTime getSesionesDesde() { return sesionesDesde; }
    public void setSesionesDesde(LocalDateTime sesionesDesde) { this.sesionesDesde = sesionesDesde; }

    public String getStripeCustomerId() { return stripeCustomerId; }
    public void setStripeCustomerId(String stripeCustomerId) { this.stripeCustomerId = stripeCustomerId; }
    public String getStripeSubscriptionId() { return stripeSubscriptionId; }
    public void setStripeSubscriptionId(String id) { this.stripeSubscriptionId = id; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public boolean isVerificado() { return verificado; }
    public void setVerificado(boolean verificado) { this.verificado = verificado; }

    public boolean isHas2fa() { return has2fa; }
    public void setHas2fa(boolean has2fa) { this.has2fa = has2fa; }


}
