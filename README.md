# Blyp · backend

API de la despensa (con plan Pro de pago vía Stripe): entradas y salidas de alimentos, historial de movimientos y lista de la compra
automática (según el mínimo de cada producto) y manual. Spring Boot 3.5, Java 21, PostgreSQL (H2 en desarrollo).

## Arrancar en local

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

## Endpoints principales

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

## Regla de la compra automática

Un producto entra en la lista cuando `cantidad ≤ mínimo` (por defecto 0, es decir, cuando se acaba)
y pide lo que falta hasta el ideal (por defecto mínimo + 1). Se puede desactivar por producto.

## Producción

`ddl-auto=update` crea las tablas y columnas nuevas solo. Las tablas de funciones retiradas
quedan sin uso; `docs/limpieza-tablas-antiguas.sql` las borra cuando quieras.
