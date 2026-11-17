-- Tablas de funciones retiradas en el rediseño (listas guardadas, recurrencias, mensajes, Telegram).
-- No toca Stripe ni los planes: los usuarios Pro siguen siendo Pro.
-- Ya no las usa el backend. Ejecutar a mano en PostgreSQL tras desplegar, con copia de seguridad previa.
-- Mientras existan, impiden borrar cuentas que tengan filas en ellas (claves ajenas a usuario).

BEGIN;
DROP TABLE IF EXISTS item_lista;
DROP TABLE IF EXISTS lista;
DROP TABLE IF EXISTS recurrencia_lista;
DROP TABLE IF EXISTS mensaje;
DROP TABLE IF EXISTS telegram_cuenta;
COMMIT;
