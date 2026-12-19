# Política de Privacidad – Luz Isla

**Luz Isla – Horarios Eléctricos** está diseñada como una aplicación *offline-first* sin cuentas de usuario, sin servidores propios de telemetría y sin SDKs de publicidad o analítica.

---

## 1. Datos almacenados localmente en el dispositivo

Toda tu configuración operativa se guarda exclusivamente en el almacenamiento privado de la aplicación mediante **Room** (`luz_isla.db`) y **DataStore Preferences** (`luz_isla_prefs`):

- Catálogo de circuitos, grupos rotativos, ciclos, horarios fijos, excepciones manuales, relaciones y copias de respaldo previas a importaciones/sincronizaciones.
- Preferencias personales: circuitos marcados como **Favoritos**, circuito seleccionado como **Mi vivienda**, nombres personalizados, comentarios, tema, **Modo Lite**, zona horaria, inicio de semana del calendario, paso horario de la línea de tiempo, preferencias de notificaciones, widgets e ícono dinámico.
- Cachés locales opcionales para uso sin conexión: última respuesta solar, copia local de `CHANGELOG_LITE.md` y último estado conocido de GitHub Releases.

> **Respaldo del sistema (`allowBackup`):** el manifiesto de Android tiene habilitado `android:allowBackup="true"` con reglas predeterminadas del sistema operativo, por lo que el usuario puede tener activa la copia de seguridad estándar de Android según la configuración de su dispositivo.

---

## 2. Conexiones de red opcionales (solo HTTPS de lectura)

La aplicación **no envía datos personales, identificadores de dispositivo, ubicación GPS ni listas de circuitos del usuario** a ningún servidor. Todas las conexiones de red son consultas **HTTPS** de solo lectura que puedes activar, espaciar o desactivar de forma independiente desde **Ajustes**:

1. **Configuración comunitaria JSON (`ConfCircuitos/luz_isla_config.json` o URL HTTPS personalizada)**
   - **Nota sobre el primer arranque:** el APK incluye una copia embebida exacta de `ConfCircuitos/luz_isla_config.json` en sus `assets`, por lo que la app funciona completamente sin conexión desde el primer inicio.
   - **Cuándo ocurre la descarga opcional:** al abrir la app (si la sincronización automática está activada), de forma periódica con `WorkManager` (*Solo al abrir*, *1 h*, *3 h*, *6 h*, *12 h* o *24 h*) o manualmente desde *Ajustes → Sincronización*.
   - **Qué se descarga:** definición pública de circuitos, grupos, ciclos, reglas fijas, excepciones y relaciones, verificando límite máximo de 2 MB, suma **SHA-256** cuando está presente y evitando retroceder a versiones más antiguas que la activa/remota registrada.
2. **Horarios solares (`api.sunrisesunset.io`)**
   - **Cuándo ocurre:** al abrir la app si falta la caché diaria, cada 24 h si está activado *Actualizar automáticamente*, o manualmente desde *Ajustes → Sincronización*.
   - **Qué se envía en la consulta:** únicamente las coordenadas públicas fijas de Nueva Gerona (`lat=21.8867`, `lng=-82.8056`), la fecha y tu identificador de zona horaria configurado (p. ej. `America/Havana`). No utiliza GPS ni ubicación del dispositivo.
3. **Historial de novedades resumido (`raw.githubusercontent.com/.../CHANGELOG_LITE.md`)**
   - **Cuándo ocurre:** en segundo plano con caché de 6 horas o manualmente desde *Acerca de Luz Isla*.
4. **Comprobación de actualizaciones y descargas (`api.github.com/repos/willljp93/Luz-Isla/releases`)**
   - **Cuándo ocurre:** según la frecuencia configurada (*Solo al abrir*, *6 h*, *12 h*, *24 h* o *48 h*).
   - **Qué se envía:** cabecera estándar `User-Agent` con la versión instalada de la app (`Luz-Isla-Android/<versión>`) para consultar la última versión publicada. Si activas la descarga directa del APK, Android `DownloadManager` descarga el instalador oficial en tu carpeta de Descargas.

*(Los enlaces externos en Ajustes hacia Apklis, Telegram o WhatsApp solo se abren cuando los pulsas explícitamente en tu navegador. Como en cualquier conexión HTTPS estándar, los proveedores de alojamiento externos como GitHub o SunriseSunset.io pueden registrar temporalmente la dirección IP técnica de la petición conforme a sus propias políticas de privacidad).*

---

## 3. Exportación e intercambio (`JSON` y códigos `LUZ1-`)

Cuando utilizas *Ajustes → Importar, exportar y respaldos* para compartir tu programación:

- Tú decides mediante el interruptor **«Incluir mis favoritos, nombres y comentarios»** (`includesPersonalData`) si el archivo JSON o el código alfanumérico `LUZ1-` incluirá o excluirá tus nombres personalizados, comentarios, favoritos y marca de *Mi vivienda*.
- Al importar o sincronizar configuraciones comunitarias (`MERGE_KEEP_PERSONAL`), tus datos personales locales se conservan intactos.

---

## 4. Permisos declarados en Android (`AndroidManifest.xml`)

Luz Isla solicita únicamente los permisos mínimos necesarios para funcionar:

- `INTERNET` y `ACCESS_NETWORK_STATE`: descargas HTTPS opcionales configuradas por el usuario.
- `POST_NOTIFICATIONS` *(en tiempo de ejecución en Android 13+)*: opcional para mostrar avisos locales de cambios de servicio o nuevas versiones.
- `RECEIVE_BOOT_COMPLETED`: reprogramar las alertas locales de horarios tras reiniciar el dispositivo.

**Permisos no solicitados:** ubicación (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`), cámara, micrófono, contactos, lectura general de almacenamiento multimedia ni identificador de publicidad.
