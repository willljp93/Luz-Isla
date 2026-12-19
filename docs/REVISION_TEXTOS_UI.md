# Auditoría y mejora integral de textos UX/UI (Microcopy) — Luz Isla

Este documento registra la revisión y mejora del contenido textual (microcopy) de la aplicación Luz Isla, siguiendo los principios de claridad, concisión, naturalidad y coherencia con Material 3 Expressive.

## 1. Glosario de Términos Adoptados

| Concepto | Término recomendado |
|---|---|
| El circuito tiene electricidad según programación | Con servicio |
| El circuito no tiene electricidad según programación | Sin servicio |
| No existe información suficiente | Sin información |
| Horario de un día | Diario |
| Vista de siete días | Semanal |
| Regla repetitiva | Horario fijo |
| Conjunto de circuitos que comparten turno | Grupo |
| Secuencia de turnos | Ciclo rotativo |
| Cambio puntual | Excepción |
| Circuito principal del usuario | Mi vivienda |
| Lista marcada por el usuario | Favoritos |
| Información guardada localmente | Datos guardados |
| Consulta externa de una configuración | Sincronizar |
| Consulta de nuevas versiones | Comprobar actualizaciones |
| Copia local | Respaldo |

## 2. Tabla de Cambios (Antes y Después)

| Pantalla | Texto anterior | Texto nuevo | Motivo |
|---|---|---|---|
| Ajustes / Apariencia | Centrar línea de tiempo en la hora actual | Centrar la vista en la hora actual | Redacción más natural y directa |
| Ajustes / Apariencia | Intervalo de horas en la línea | Intervalo entre marcas horarias | Claridad en la función del selector |
| Ajustes / Apariencia | Mostrar info detallada por defecto | Mostrar explicaciones automáticamente | Explicación más cercana al usuario |
| Ajustes / Apariencia | Animaciones sutiles de estado eléctrico | Animar los estados eléctricos | Concisión y naturalidad |
| Ajustes / Zona horaria | Origen de zona horaria / Seleccionar huso horario / GMT | Zona horaria / Elegir zona horaria | Simplificación y términos estándar |
| Ajustes / Sincronización | Sincronización por URL (HTTPS) | Fuente de horarios | Término más claro y menos técnico |
| Ajustes / Sincronización | Sincronización automática de URL | Actualizar horarios automáticamente | Claridad en la acción |
| Ajustes / Sincronización | Reemplazar nombres y descripciones personalizadas | Usar nombres de la configuración descargada | Claridad sobre el origen de los nombres |
| Ajustes / Horarios solares | Actualizar horarios solares automáticamente | Actualizar automáticamente | Reducción de redundancias |
| Ajustes / Actualizaciones | Actualizaciones de Luz Isla | Actualizaciones de Luz Isla | Consistencia y claridad |

## 3. Pruebas y Validación

Se ejecutaron las pruebas unitarias y de Robolectric completas, verificando que la lógica funcional, los callbacks y la presentación se mantienen intactos mientras mejora notablemente la legibilidad y la experiencia del usuario.

## 4. Actualizaciones recientes de UX, microcopy y accesibilidad

| Elemento / Pantalla | Mejora aplicada | Propósito |
|---|---|---|
| Tooltips Material 3 (`LuzIslaTooltipBox`) | Etiquetas breves en verde suave al mantener pulsados filtros, cabecera de *Inicio*, estrellas de favorito, *tuerquita* y botones de acción | Explicar cada control de ícono sin recargar la interfaz |
| Filtros de *Circuitos → Edición* | Incorporación del filtro **`Personalizados`** (circuitos origen con relación o excepción propia) y fila única con desplazamiento | Identificar de un vistazo los circuitos con reglas propias |
| Bandeja de acciones con *tuerquita* | Etiquetas cortas bajo los íconos (*Subir*, *Bajar*, *Ocultar/Ver*, *Editar*, *Eliminar*, *Duplicar* y *Circuitos del grupo*) en *Edición* y las 5 pestañas de *Programación* | Mejorar claridad táctil y consistencia visual |
| Avisos y banners (`ExpressiveSnackbarHost` / *Inicio*) | Descripción accesible **`Cerrar aviso`** en el botón `✕` y estilo unificado verde suave con borde sutil en claro y oscuro | Mejorar contraste y soporte de lectores de pantalla |
| Tarjetas de *Inicio* (2 columnas) | Etiqueta de estado (*Con servicio* / *Sin servicio*) centrada | Facilitar el escaneo rápido del estado eléctrico |
| Widgets e *Inicio* (formato 24 h) | Unificación a formato **24 h** predeterminado y etiqueta compacta **`Próx.: <hora>`** sin truncar | Coherencia entre app y pantalla de inicio |

