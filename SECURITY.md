# Política de Seguridad – Luz Isla

## 1. Versiones con soporte

Las correcciones de seguridad y estabilidad se publican sobre la versión oficial más reciente en `main`, **[GitHub Releases](https://github.com/willljp93/Luz-Isla/releases)** y **[Apklis](https://www.apklis.cu/application/com.threeare.luzisla)**:

| Versión | Estado |
|---|---|
| `2026.12.06.1` y posteriores (último Release publicado) | Soportada |
| Anteriores a `2026.12.06.1` | Sin soporte activo (actualizar al último Release) |

---

## 2. Cómo reportar una vulnerabilidad

Si detectas un problema de seguridad (validación de JSON/código `LUZ1-`, redirecciones de red, permisos, almacenamiento local o integridad de paquetes):

- **Canal preferido (privado):** abre un reporte privado mediante **[GitHub Security Advisories](https://github.com/willljp93/Luz-Isla/security/advisories/new)** en este repositorio.
- **Problemas no sensibles o dudas generales:** puedes utilizar la plantilla correspondiente en **[GitHub Issues](https://github.com/willljp93/Luz-Isla/issues/new/choose)** sin adjuntar claves ni configuraciones con datos personales.

Incluye pasos de reproducción, versión afectada (`BuildConfig.VERSION_NAME` / `VERSION_CODE`) e impacto observado.

---

## 3. Verificación criptográfica de APK oficiales

Todos los APK oficiales de **Luz Isla** se compilan exclusivamente desde el workflow automático `.github/workflows/release.yml` para su publicación en **[GitHub Releases](https://github.com/willljp93/Luz-Isla/releases)** y distribución oficial en **[Apklis](https://www.apklis.cu/application/com.threeare.luzisla)**, **Telegram** (`t.me/Luz_Isla`) y **WhatsApp** bajo:

- **ID de paquete oficial (`applicationId`):** `com.threeare.luzisla`
- **Firmante oficial:** `CN=Luz Isla, O=3are, C=CU`
- **Huella SHA-256 del certificado de firma:**
  ```text
  a93af005ba44208d2198c1b69c603ba8e4badb1c18d81913e539e6d6305d574b
  ```

### Comprobar checksum e integridad del archivo

```bash
sha256sum -c LuzIsla-v<versión>-sha256.txt
```

### Comprobar firma criptográfica del APK (`apksigner`)

```bash
apksigner verify --verbose --print-certs LuzIsla-v<versión>-arm64-v8a.apk
```

Verifica que `Signer #1 certificate SHA-256 digest` coincida exactamente con `a93af005ba44208d2198c1b69c603ba8e4badb1c18d81913e539e6d6305d574b` y nunca instales APK firmados con `CN=Android Debug` si provienen de fuera de tu propio entorno de compilación local.

---

## 4. Controles de seguridad implementados en la aplicación

- **Sincronización estrictamente HTTPS y protección contra *downgrade*:** `HttpsSyncManager` rechaza URLs no HTTPS, desactiva redirecciones de HTTPS hacia HTTP (`followSslRedirects(false)`), valida toda la cadena de redirección, limita el tamaño descargado a **2 MB** (`ConfigCodec.MAX_CONFIG_BYTES`) y, en sincronización automática (`forceApply = false`), ignora configuraciones remotas con `configVersion` inferior a `lastRemoteConfigVersion`.
- **Integridad de configuraciones JSON, embebida y `LUZ1-`:** verificación SHA-256 estricta tanto para descargas remotas como para la configuración embebida cargada desde `assets` (`BundledConfigProvider`, `verifySha256 = true`), y verificación de los primeros 4 bytes SHA-256 en códigos compactos `LUZ1-`.
- **Endurecimiento de compilaciones `release` con R8:** `buildTypes.release` activa `isMinifyEnabled = true` e `isShrinkResources = true` junto con reglas `keep` específicas (`app/proguard-rules.pro`) para serialización, enums persistidos, Room, WorkManager y componentes del manifiesto.
- **Sin secretos incrustados:** la llave oficial de firma (`my-upload-key.jks`) no forma parte del código fuente; en CI/CD se inyecta únicamente en tiempo de compilación desde secretos protegidos de GitHub Actions y se elimina del runner al finalizar.
