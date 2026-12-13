# Local Cloud Monitor

Aplicación Android para monitorear en tiempo real tu servidor Linux casero
desde el teléfono, usando únicamente SSH. No necesitas instalar ningún agente
ni servicio adicional en el servidor: si puedes entrar por SSH, la app funciona.

Desarrollada por **edumirls**.

![Dashboard en tablet](docs/screenshots/dashboard-tablet.jpg)

## Características

- **Telemetría en vivo** (refresco configurable de 1 a 10 segundos):
  - CPU total y por núcleo, frecuencia y carga promedio (load average)
  - Memoria RAM y swap (total, usada, disponible, caché)
  - Temperaturas de sensores (thermal zones y hwmon, con detección del sensor de CPU)
  - Consumo eléctrico cuando el hardware lo expone (Intel RAPL, hwmon o batería)
  - Discos: montajes, porcentaje y tamaño usado/total
  - Red: velocidad de bajada (RX) y subida (TX) en KB/s
  - Uptime del servidor
- **Gráficas** de línea o circulares, con historial de las últimas muestras.
- **Dashboard personalizable**: orden y tamaño de indicadores, tarjetas visibles,
  secciones colapsables y modo pantalla completa (ideal para tablet).
- **Varios servidores**: guarda múltiples perfiles y cambia entre ellos.
- **Autenticación SSH** con contraseña o llave privada (PEM/OpenSSH).
  Las credenciales se guardan cifradas en el dispositivo con
  EncryptedSharedPreferences (AES-256).
- **Consola SSH integrada** para ejecutar comandos en el servidor desde la app.
- **Reconexión automática** con espera progresiva si se corta la conexión.
- Interfaz en español, Material 3, colores dinámicos en Android 12+.

## Capturas

<p>
  <img src="docs/screenshots/lista-servidores.jpg" width="220" alt="Lista de servidores">
  <img src="docs/screenshots/nuevo-servidor.jpg" width="220" alt="Agregar un servidor">
  <img src="docs/screenshots/detalle-telefono.jpg" width="220" alt="CPU por núcleo, memoria y temperaturas">
  <img src="docs/screenshots/apariencia.jpg" width="220" alt="Apariencia y tarjetas">
</p>

## Cómo funciona

La app abre una sesión SSH (librería JSch) y ejecuta en el servidor un script
de shell que lee `/proc` y `/sys` (`/proc/stat`, `/proc/meminfo`,
`/proc/loadavg`, `/proc/net/dev`, sensores térmicos, `df`, etc.) y emite una
línea JSON por intervalo. La app parsea ese flujo y actualiza el dashboard.
No se instala nada en el servidor y no se requiere root: basta un usuario
normal con acceso SSH (algunos sensores pueden no ser legibles según el
hardware y los permisos).

## Requisitos

- Android 8.0 (API 26) o posterior.
- Un servidor Linux con SSH habilitado, accesible desde la red del teléfono
  (misma red local, VPN o acceso remoto según tu configuración).
- Usuario y contraseña SSH, o una llave privada autorizada en el servidor.

## Uso

1. Abre la app y toca **Agregar servidor**.
2. Escribe un nombre, el host (IP o dominio), el puerto (22 por defecto) y tu usuario.
3. Elige autenticación por **contraseña** o selecciona tu archivo de **llave privada**.
4. Ajusta el intervalo de refresco y guarda.
5. Toca el servidor para conectar y ver el dashboard en vivo.

## Compilar desde el código

Requisitos: JDK 17 y Android SDK (compileSdk 37).

```bash
git clone https://github.com/edumirls/local-cloud-monitor.git
cd local-cloud-monitor
./gradlew assembleDebug
```

El APK de depuración queda en `app/build/outputs/apk/debug/`.
También puedes abrir el proyecto directamente en Android Studio.

## Seguridad

- Las credenciales nunca salen del dispositivo salvo hacia tu propio servidor
  por el canal SSH cifrado, y se almacenan cifradas localmente.
- Nota: la verificación de huella del host (host key checking) está desactivada
  para facilitar el uso en red local. Tenlo en cuenta si te conectas por redes
  no confiables; se aceptan contribuciones para implementar verificación TOFU.

## Licencia

MIT — ver [LICENSE](LICENSE).
