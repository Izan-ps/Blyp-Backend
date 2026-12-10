# Blyp · backend

**Blyp** es una aplicación web para gestionar la despensa de casa: qué comida tienes, qué se acaba y qué hay que comprar. Lee tickets de la compra con IA, genera recetas con lo que tienes y lleva la lista de la compra sola. Fue mi proyecto final del ciclo de Desarrollo de Aplicaciones Web y hoy está en producción en **[appblyp.com](https://appblyp.com)**.

Este repositorio es la API REST. El frontend está en [Blyp-Frontend](https://github.com/Izan-ps/Blyp-Frontend).

![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Neon-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Render-2496ED?logo=docker&logoColor=white)
![Stripe](https://img.shields.io/badge/Pagos-Stripe-635BFF?logo=stripe&logoColor=white)

## Qué hace

- **Despensa:** entradas y salidas de productos (a mano, con código de barras, desde un ticket o desde la compra), con historial de movimientos.
- **Lista de la compra automática:** cuando un producto baja de su mínimo entra solo en la lista con la cantidad que falta hasta el ideal.
- **Tickets con IA:** lee la foto o el PDF de un ticket y da de alta los productos (Groq).
- **Recetas con IA** a partir de lo que hay en la despensa (plan Pro).
- **Gastos** por mes, categoría y tienda (plan Pro).
- **Plan Pro** con suscripción de Stripe (Checkout y webhooks).
- **Cuentas seguras:** registro con verificación por correo, JWT, verificación en dos pasos, límite de peticiones por IP y borrado de cuenta con sus datos.
- **Tiempo real:** los cambios en la despensa y la lista de la compra se avisan al resto de dispositivos del hogar.

## Arquitectura

Arquitectura hexagonal: los controladores solo hablan con **casos de uso** (`application/port/in`), y la lógica vive en los servicios que los implementan. Así la API no depende de cómo se guardan los datos ni de qué proveedor de IA o pagos se use.

```mermaid
flowchart LR
    FE[Frontend React<br/>Vercel] -->|HTTPS + JWT| CTRL[Controladores REST]
    subgraph API[Blyp backend · Spring Boot 3.5]
        CTRL --> UC[Casos de uso<br/>application/port/in]
        UC --> SRV[Servicios]
        SEC[Seguridad<br/>JWT · 2FA · Bucket4j] -.-> CTRL
        SRV --> RT[Avisos en tiempo real]
    end
    SRV --> DB[(PostgreSQL<br/>Neon)]
    SRV --> GROQ[Groq<br/>IA de tickets y recetas]
    SRV --> STRIPE[Stripe<br/>suscripción Pro]
    SRV --> MAIL[Correo<br/>Resend]
    SRV --> OFF[Open Food Facts<br/>códigos de barras]
```

| Capa | Paquete | Contenido |
|---|---|---|
| Entrada | `controller` | 12 controladores REST documentados con OpenAPI (Swagger) |
| Casos de uso | `application/port/in` | 9 interfaces: Auth, Despensa, Compra, Movimientos, Tickets, Recetas, Gastos, Pagos, Cuenta |
| Lógica | `service` | Implementaciones, cliente de Open Food Facts, análisis de tickets, correo, limpieza de cuentas sin verificar |
| Seguridad | `security`, `filter` | Filtro JWT, servicio de tokens, límite de peticiones (Bucket4j) |
| Datos | `model`, `repository` | Entidades JPA y repositorios Spring Data |

## Stack

Java 21 · Spring Boot 3.5 (Web, Security, Data JPA, Validation, Mail, Actuator) · PostgreSQL (H2 en desarrollo) · JJWT · Bucket4j · Stripe · PDFBox · springdoc-openapi · JUnit 5 y Spring Security Test (19 clases de test) · Docker · despliegue en Render con `render.yaml`.

## Autor

Hecho por **Izan Ponce de León Sufuentes**, desarrollador IBM i y full stack. [LinkedIn](https://www.linkedin.com/in/izan-ponce-de-leon-sufuentess/) · [GitHub](https://github.com/Izan-ps)

---

## Documentación técnica

API de la despensa (con plan Pro de pago vía Stripe): entradas y salidas de alimentos, historial de movimientos y lista de la compra
automática (según el mínimo de cada producto) y manual. Spring Boot 3.5, Java 21, PostgreSQL (H2 en desarrollo).

### Arrancar en local

```bash
export JWT_SECRET=una-clave-larga-de-al-menos-32-caracteres
./mvnw package -DskipTests
java -jar target/blyp-backend-0.0.1-SNAPSHOT.jar
```

En el perfil `dev` se crean `a@gmail.com` (Pro, con despensa, historial y tickets de ejemplo) y `b@gmail.com` (gratis y vacío), ambos con contraseña `Demo-Blyp-2026`.
Para probar pagos en local añade `STRIPE_SECRET_KEY`, `STRIPE_PRICE_ID` y `STRIPE_WEBHOOK_SECRET` (de prueba) al `.env`.
Documentación interactiva en `/swagger-ui/index.html`.

> Trabajando desde un disco exFAT, macOS crea ficheros `._*`. El `pom.xml` ya los ignora en los tests
> y en `spring-boot:run`; si arrancas el jar a mano añade `-Dspring.classformat.ignore=true`.

### Endpoints principales

| Método | Ruta | |
|--------|------|-|
| GET | `/api/despensa` | Productos |
| POST | `/api/despensa/entradas` | Entrada (origen `MANUAL`, `CODIGO`, `TICKET`, `COMPRA`) |
| POST | `/api/despensa/salidas` | Salida (no baja de 0; el producto se queda) |
| PATCH/DELETE | `/api/despensa/productos/{id}` | Editar (mínimo, ideal, compra automática, corregir stock) / borrar |
| GET | `/api/despensa/codigo/{ean}` | Busca en la despensa y si no en Open Food Facts |
| GET | `/api/compra` | Lista: automáticos + manuales |
| POST/PUT/DELETE | `/api/compra/items` | Artículos a mano |
| POST | `/api/compra/finalizar` | Lo comprado entra en la despensa y sale de la lista |
| GET | `/api/movimientos`, `/api/movimientos/resumen` | Historial y resumen |
| POST | `/api/tickets/analizar` | Lee un ticket con IA (3/mes gratis, 7/mes Pro: `planes.*.tickets-mes`) |
| GET | `/api/gastos?periodo=mes\|año` | **Pro.** Gastos por categoría, tienda y últimos tickets |
| POST | `/api/recetas/generar` | **Pro.** Receta con lo que hay en la despensa |
| POST | `/api/pagos/crear-sesion` | URL de Stripe Checkout para pasar a Pro |
| POST | `/api/pagos/cancelar` | Cancela la suscripción |
| POST | `/api/pagos/webhook` | Webhook de Stripe (`checkout.session.completed`, `customer.subscription.deleted`) |
| GET | `/api/config/planes` | Público: tickets por plan y precio mostrado (`planes.pro.precio`) |

### Regla de la compra automática

Un producto entra en la lista cuando `cantidad ≤ mínimo` (por defecto 0, es decir, cuando se acaba)
y pide lo que falta hasta el ideal (por defecto mínimo + 1). Se puede desactivar por producto.

### Producción

`ddl-auto=update` crea las tablas y columnas nuevas solo. Las tablas de funciones retiradas
quedan sin uso; `docs/limpieza-tablas-antiguas.sql` las borra cuando quieras.
