# Desplegar Blyp (Vercel + Render + Neon)

Como Canteritos: cada merge en `main` se publica solo. Son **tres servicios que funcionan juntos**, cada uno con una parte:

| Parte | Servicio | Qué hace | Plan gratis |
|---|---|---|---|
| Web (lo que ve el usuario) | **Vercel** | Sirve el frontend de React | Sí (uso no comercial) |
| Servidor (la API) | **Render** | Ejecuta el backend de Spring Boot con el `Dockerfile` | Sí: se duerme a los 15 min sin uso y tarda hasta 1 min en despertar (la web avisa «Despertando el servidor…») |
| Base de datos | **Neon** | PostgreSQL en Fráncfort | Sí: 0,5 GB |

Orden: primero Neon (la base de datos), luego Render (necesita la base de datos) y por último Vercel (necesita la dirección de Render). Al final se vuelve a Render para poner la dirección de Vercel.

## 1. Neon: la base de datos (5 min)

1. Entra en https://neon.tech con tu cuenta de GitHub → **New project**.
2. Nombre `blyp`, región **AWS Europe Central 1 (Frankfurt)**, PostgreSQL 16 o 17.
3. Ya dentro del proyecto, pulsa el botón verde **Connect** (arriba a la izquierda, debajo del nombre del proyecto). Se abre una ventana con una línea que empieza por `postgresql://`. **Apaga el interruptor «Connection pooling»** (el backend ya tiene su propio grupo de conexiones; con él encendido el host lleva `-pooler` y puede dar errores). Pulsa **Show password** y copia la línea. Tiene esta forma:

   `postgresql://USUARIO:CONTRASEÑA@HOST/neondb?sslmode=require&channel_binding=require`

   De ahí salen los tres valores para Render:
   - **Usuario:** lo que va entre `postgresql://` y los dos puntos (suele ser `neondb_owner`).
   - **Contraseña:** lo que va entre los dos puntos y la `@`.
   - **Host:** lo que va entre la `@` y `/neondb` (algo como `ep-xxxx.eu-central-1.aws.neon.tech`).
4. La URL para Render es `jdbc:postgresql://HOST/neondb?sslmode=require`, cambiando HOST por el tuyo. **Ojo:** empieza por `jdbc:` y no lleva usuario ni contraseña; esos van aparte.

Las tablas las crea el backend solo al arrancar (`ddl-auto=update`). Con una base de datos nueva **no** hace falta `limpieza-tablas-antiguas.sql`.

## 2. Render: el servidor (10 min)

1. Entra en https://render.com con tu cuenta de GitHub → **New → Blueprint** → elige el repositorio **Blyp-Backend**.
2. Render lee `render.yaml` y te pide los valores que faltan:

   | Clave | Valor |
   |---|---|
   | `DB_URL` | La URL del paso 1 (`jdbc:postgresql://…?sslmode=require`) |
   | `DB_USERNAME` / `DB_PASSWORD` | Los de Neon |
   | `FRONTEND_URL` | De momento `http://localhost:5173`; la cambias en el paso 4 |
   | `RESEND_API_KEY` | La de Resend (correos de verificación) |
   | `GROQ_API_KEY` | La de Groq (tickets y recetas) |
   | `STRIPE_SECRET_KEY`, `STRIPE_PRICE_ID`, `STRIPE_WEBHOOK_SECRET` | Las de Stripe (de prueba, `sk_test_…`, hasta que quieras cobrar de verdad) |

   `JWT_SECRET` lo genera Render solo.
3. **Apply**. La primera compilación tarda unos minutos. Cuando acabe, tendrás una dirección como `https://blyp-backend.onrender.com`.
4. Comprueba que responde: abre `https://blyp-backend.onrender.com/api/config/planes` → tiene que salir un JSON con los planes.

## 3. Vercel: la web (5 min)

1. Entra en https://vercel.com → **Add New → Project** → importa **Blyp-Frontend**.
2. Vercel detecta Vite solo (también lo dice `vercel.json`).
3. En **Environment Variables** añade:
   - `VITE_API_URL` = la dirección de Render, **sin barra al final**: `https://blyp-backend.onrender.com`
4. **Deploy**. Te da una dirección como `https://blyp-frontend.vercel.app`.

## 4. Unir las dos partes (2 min)

1. En Render → tu servicio → **Environment** → cambia `FRONTEND_URL` por la dirección de Vercel. Si luego usas tu dominio, ponlas las dos separadas por coma: `https://blyp-frontend.vercel.app,https://appblyp.com`. La primera es a la que vuelve Stripe tras pagar.
2. Guarda: Render reinicia el servidor solo.
3. Prueba en la web de Vercel: crear cuenta, entrar, añadir un producto.

## 5. Opcional

- **Dominio appblyp.com:** en Vercel → proyecto → **Settings → Domains** → añade `appblyp.com`. Vercel te dice qué registro crear en Cloudflare (DNS). Después añade `https://appblyp.com` a `FRONTEND_URL` en Render (paso 4).
- **Correos desde hola@appblyp.com:** en Resend el dominio `appblyp.com` tiene que estar verificado (los registros DNS que pide Resend, en Cloudflare). Si no, los correos de verificación fallan.
- **Stripe:** en el panel de Stripe → Developers → Webhooks → endpoint `https://blyp-backend.onrender.com/api/pagos/webhook` con los eventos `checkout.session.completed` y `customer.subscription.deleted`; copia su `whsec_…` en `STRIPE_WEBHOOK_SECRET` de Render.

## Cuánto cuesta

0 € al mes mientras sea para probar. El plan gratis de Vercel es para uso no comercial: con suscriptores Pro de pago tocaría Vercel Pro (unos 20 $/mes) o servir la web desde Render. Render Starter (sin dormirse) cuesta unos 7 $/mes.

## Después

Cada merge en `main` de **Blyp-Backend** se despliega solo en Render, y cada merge en `main` de **Blyp-Frontend** en Vercel. Vercel también crea una vista previa de cada PR, pero con otra dirección: esas vistas previas no pueden hablar con la API (el servidor solo acepta las direcciones de `FRONTEND_URL`), así que sirven para ver el diseño, no para probar con datos.
