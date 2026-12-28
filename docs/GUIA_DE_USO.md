# Guía de Uso – Luz Isla

Manual completo de todas las pantallas, controles y herramientas de **Luz Isla – Horarios Eléctricos**.

---

## Índice

1. [Asistente inicial (primer inicio)](#1-asistente-inicial-primer-inicio)
2. [Pantalla de Inicio](#2-pantalla-de-inicio)
3. [Línea de tiempo 24 h, Rueda 3D y Detalles](#3-línea-de-tiempo-24-h-rueda-3d-y-detalles)
4. [Calendario](#4-calendario)
5. [Circuitos y Programación](#5-circuitos-y-programación)
6. [Ajustes, Sincronización y Respaldos](#6-ajustes-sincronización-y-respaldos)
7. [Widgets e ícono dinámico](#7-widgets-e-ícono-dinámico)

---

## 1. Asistente inicial (primer inicio)

Al abrir la app por primera vez (o cuando eliges **Repetir asistente inicial** en Ajustes), verás una guía rápida de 3 pasos:

1. **Bienvenida y apariencia**: selecciona tema *Sistema*, *Claro* u *Oscuro* y consulta el resumen de capacidades offline.
2. **Zona horaria y formato de hora**: elige detección automática del sistema o zona horaria manual (por ejemplo `America/Havana`) y formato **24 horas** (predeterminado) o **12 horas (AM/PM)**.
3. **Confirmación**: acceso directo a la pantalla principal con la configuración base ya incluida dentro de la app, lista para funcionar sin conexión y sin mostrar un falso aviso de cambios en la primera apertura.

---

## 2. Pantalla de Inicio

La pantalla **Inicio** está diseñada para saber en segundos qué circuitos tienen electricidad y cuánto falta para el próximo cambio:

- **Cabecera día/noche**: muestra la hora actual en vivo, la fecha completa sin recortes, el indicador `GMT-X` alineado a la derecha con el mismo estilo compacto que la píldora del ciclo activo (`↻ Xh ● / Yh ●`), el cielo día/noche según los horarios solares configurados y el emblema reactivo de la Isla de la Juventud.
- **Banner único de estado**: muestra un único aviso compacto de una línea según prioridad (*Error* > *Éxito* > *Información*) —por ejemplo `"Sin conexión · datos locales"`, `"Circuitos actualizados · vX"` con acceso `[Ver cambios]`, `"Horarios solares actualizados"` o `"Nueva versión disponible: vX"` con `[Ver]`—, cierre manual con `[✕]` (*Cerrar aviso*) y autocierre configurable en Ajustes (`10 s` por defecto).
- **Resumen general**: conteo rápido de circuitos *Con servicio*, *Sin servicio* y *Sin prog.*
- **Búsqueda y filtros inteligentes**:
  - Barra de búsqueda por código oficial (ej. `A210`), nombre personalizado o localidad.
  - Botón de globo para *Todos* y chips con íconos (*Favoritos*, *Con servicio*, *Sin servicio*, *Sin info*). Los filtros que no tienen circuitos coincidentes se ocultan automáticamente para mantener limpia la interfaz.
  - Mantén pulsados los filtros y controles principales para ver una etiqueta breve de ayuda (*tooltip* Material 3 en verde suave).
- **Tarjetas de circuito**:
  - **Mi vivienda** y los circuitos marcados como **Favoritos** aparecen primero.
  - En la vista de 2 columnas, la etiqueta de estado (*Con servicio* / *Sin servicio*) aparece centrada para facilitar la lectura rápida.
  - **Con servicio programado**: muestra **`Quedan HH:MM:SS`** hasta la próxima afectación.
  - **Sin servicio programado**: muestra **`Faltan HH:MM:SS`** hasta el próximo restablecimiento.
  - Toca cualquier tarjeta para abrir su hoja de **Detalles**.
- **Barra de navegación inferior**:
  - Puedes deslizar horizontalmente sobre la barra inferior para cambiar rápidamente entre pestañas principales.
  - Puede configurarse en **Automático (scroll)** o como **Píldora plegable**, cuya flecha para ocultar va fusionada como una pestaña en el borde superior de la propia barra sin consumir espacio extra en pantalla; al tocarla o deslizarla hacia abajo se oculta por completo y deja una flecha discreta para volver a mostrarla (ambas con zona táctil cómoda y tooltip al mantener pulsado).

---

## 3. Línea de tiempo 24 h, Rueda 3D y Detalles

### Barra de 24 horas
- **Modo estándar (`00:00` – `24:00`)**: representa el día completo seleccionado de izquierda a derecha, con etiquetas claras cada **2 h**, **3 h** o **4 h** según tu ajuste (y ajuste automático de tamaño tipográfico para evitar solapamientos) más marcas menores cada **1 hora** en el borde inferior.
- **Modo centrado en la hora actual** *(activable en Ajustes → Apariencia e interfaz)*:
  - En el día de **Hoy**, muestra una ventana móvil exacta de **12 horas antes** hasta **12 horas después** de la hora actual (`24 h` totales alineadas al minuto), manteniendo el marcador blanco de **Ahora** fijo al centro.
  - Las etiquetas muestran horas exactas en punto (sin minutos) y alternan el contraste de tono cuando la ventana cruza la medianoche (`12am` / `00h`) para distinguir con facilidad un día del siguiente.

### Hoja de Detalles y Rueda 3D
Al tocar un circuito (o pulsar **Detalles**) se abre su vista extendida:
- **Rueda cilíndrica 3D continua**: se adapta automáticamente al tema Claro u Oscuro y te permite deslizar horizontalmente para recorrer días anteriores o futuros.
- **Sincronización con el selector de fechas**: mover la rueda 3D actualiza automáticamente la fecha seleccionada arriba, y cambiar la fecha en el selector mueve la rueda 3D al mismo día.
- **Resumen diario de horas**: suma el total de horas **Con servicio** y **Sin servicio** del día completo de **24 h** seleccionado (incluso cuando está activa la vista centrada `±12 h`).
- Lista de segmentos exactos del día en una sola línea legible, regla aplicada (*Excepción manual*, *Horario por fecha*, *Relación sincronizada*, *Horario fijo*, *Grupo rotativo*) y relaciones asociadas.

---

## 4. Calendario

La pestaña **Calendario** permite planificar por fecha o por circuito:

- **Selector superior de fecha** (con botones rápidos a días cercanos, límite inferior automático desde la fecha del primer ciclo configurado cuando existen ciclos —respetando excepciones o pronósticos con fecha previa—, indicador permanente del ciclo activo vigente —destacando el día o semana en que inicia un ciclo nuevo—) y filtros con íconos:
  - *Todos*
  - *Favoritos*
  - *Con servicio*
  - *Sin servicio*
  - *Sin info*
- **Modos de vista**:
  - **Diario**: estado y línea de tiempo de cada circuito filtrado para la fecha elegida.
  - **Semanal**: muestra la semana natural completa correspondiente a la fecha elegida (con número de semana del año e inicio configurable entre *Automático de Android*, *Domingo* o *Lunes ISO 8601*), navegación semanal (habilitada dentro de la semana de inicio del primer ciclo y bloqueada antes) y resumen visual por circuito.
  - **Detallado**: foco en un circuito específico con botón **Hoy**, rueda cilíndrica 3D sincronizada (acotada también a la fecha mínima navegable), resumen total de horas **Con servicio** / **Sin servicio** e intervalos completos del día (`00:00` – `24:00`).
  - **Rotativos**: tarjetas ordenadas según el ciclo activo vigente en la fecha seleccionada (mostrando solo el nuevo ciclo en días de cambio), con etiquetas compactas de circuito pulsables para abrir su detalle.
  - **Fijos**: tarjetas agrupadas por horario fijo con los circuitos representados destacados en etiquetas compactas de color pulsables para abrir su detalle.

---

## 5. Circuitos y Programación

La pestaña **Circuitos** mantiene fija su barra superior al hacer scroll y se divide en dos áreas (**Edición** y **Programación**) entre las que puedes cambiar con un toque o **deslizando horizontalmente**:

### A. Edición (circuitos)
- Crea circuitos nuevos o edita existentes: código oficial, nombre personalizado, comentario/localidad, estado activo, favorito y **Mi vivienda** (circuito principal).
- Filtra rápidamente en una sola línea desplazable (con degradado lateral e indicador cuando hay más opciones) entre *Todos*, **Fijos**, **Rotativos**, **Personalizados** (circuitos origen que tienen una relación o excepción propia), **Favoritos** y los grupos existentes; los filtros vacíos se ocultan automáticamente.
- Ordena la lista mediante el selector **Orden** (*Código oficial (A–Z)* predeterminado, *Orden manual*, *Nombre (A–Z)* o *Modalidad*); al elegir cualquier criterio automático, el reordenamiento manual queda deshabilitado para respetar el orden activo.
- **Tarjeta renovada con tuerquita**: cada circuito muestra la estrella de favorito a la izquierda, el texto completo sin recortes y el botón de **tuerquita** a la derecha. Al pulsarlo se despliega una bandeja inferior exclusiva de esa tarjeta con accesos y etiquetas breves: *Subir*, *Bajar*, *Ocultar/Ver*, *Editar* y *Eliminar* (mantén pulsado cualquier botón para ver su ayuda en tooltip verde suave).
- Asigna la modalidad de programación:
  - **Fijo**: sigue reglas semanales fijas.
  - **Rotativo**: pertenece a un grupo dentro de un ciclo rotativo.
  - **Por fecha**: se rige por bloques asignados en fechas puntuales.
  - **Sin prog.**: sin horario base asignado.

### B. Programación
Contiene 5 subsecciones (incluyendo el interruptor persistente **Solo vigentes** en *Ciclos* y *Grupos* para ocultar elementos históricos, programados o inactivos y mostrar cuántos quedaron ocultos sin borrar nada). Todas las tarjetas usan la misma **tuerquita** con bandeja inferior desplegable y etiquetas breves bajo cada ícono para mantener la pantalla ordenada y consistente con *Edición*:

1. **Ciclos**: define la duración con servicio, la duración sin servicio, el estado **Ciclo activo**, la fecha/hora de inicio y el orden de los grupos; elige el desfase **Automático** (cada grupo entra al terminar el anterior) o **Personalizado** (minutos entre grupos y ajuste exacto del desfase de cada grupo, como el 6×6 escalonado cada 1 hora) y muestra primero el ciclo vigente ahora. Dentro de su tuerquita permite **Duplicar** un ciclo existente (creando una copia inactiva con grupos propios clonados sin alterar los originales) y, al **Eliminar** un ciclo no vigente, marcar opcionalmente la eliminación de sus grupos exclusivos (con respaldo local previo y conservando intactos los grupos compartidos con otros ciclos).
2. **Grupos**: crea, edita o **duplica** grupos rotativos (conservando circuitos, duraciones y desfase en *"Sin ciclo"* para no afectar al grupo original) y gestiona **Circuitos del grupo** desde la propia tuerquita para asignar varios circuitos a la vez. Un circuito puede participar en distintos grupos si pertenecen a **ciclos diferentes**, bloqueando únicamente duplicados dentro del mismo ciclo.
3. **Fijos**: reglas por días de la semana (`L M X J V S D`), hora de inicio/fin (incluyendo cruce de medianoche) y vigencia opcional por rango de fechas.
4. **Excepciones**: anulaciones puntuales de **1 día** o por **rango de fechas (Desde / Hasta)** como un registro único, indicando si el circuito estará *Con servicio* o *Sin servicio* y el motivo.
5. **Relaciones**: vincula un **circuito dependiente** con un **circuito referencia**. Existen 5 tipos:

| Tipo | Con sincronización activa | Uso típico |
| :--- | :--- | :--- |
| **Mismo horario** | Copia exactamente los bloques con y sin servicio del circuito referencia. | Ramales o subcircuitos acoplados al mismo alimentador. |
| **Horario inverso** | Invierte el estado del circuito referencia (cuando el referencia tiene servicio, el dependiente queda sin servicio, y viceversa). | Circuitos en alternancia directa o transferencia opuesta. |
| **Dependiente** | Solo tiene servicio en los intervalos donde el circuito referencia tiene servicio confirmado; en cualquier otro caso (apagón o sin programación) queda sin servicio. | Subestaciones o circuitos que dependen de otro principal. |
| **Personalizada** | Sigue los intervalos del circuito referencia manteniendo tus notas y motivo propios. | Casos especiales documentados por el usuario. |
| **Informativa** | No modifica la programación; únicamente muestra el vínculo en los **Detalles** del circuito. | Notas de vecindad o respaldo eléctrico manual. |

> **Prioridad de las relaciones:** cada circuito puede mantener como máximo **una relación sincronizada activa** (si activas otra sobre el mismo circuito, la anterior pasa a solo informativa). Cuando una relación tiene activada **Aplicar sincronización automática**, tiene prioridad sobre el grupo rotativo o la regla fija del circuito dependiente, pero siempre respeta por encima las **Excepciones manuales** y los **Horarios por fecha**.

---

## 6. Ajustes, Sincronización y Respaldos

- **Panel de Ajustes**: organiza en diseño adaptable Material 3 Expressive *Apariencia e interfaz*, *Zona horaria y formato*, *Sincronización*, *Importar, exportar y respaldos*, *Notificaciones*, *Actualizaciones y descargas* y *Acerca de Luz Isla*, con diálogos, selectores y menús unificados.
- **Apariencia e interfaz**: tema Claro/Oscuro/Sistema, color dinámico (Android 12+), opción *Centrar la vista en la hora actual* (ventana ±12 h), selector de **etiquetas de horas cada 2 h / 3 h / 4 h**, **Modo Lite (rendimiento)** (*"Sin rebotes ni estiramientos, fondos sólidos y menos animaciones para mayor fluidez en equipos modestos"*: también aligera la rueda 3D y la barra de 24 h, bloquea el deslizamiento lateral del paginador de Circuitos y reduce los refrescos de reloj), animación de los estados eléctricos, barra inferior (*Automático* o *Píldora plegable*), estilo visual de los widgets (*Automático*, *Claro*, *Oscuro*, *Transparente*), ícono dinámico del lanzador y acceso para repetir el asistente inicial.
- **Avisos unificados en toda la app**: las notificaciones rápidas (*snackbars*) al guardar, editar, borrar o sincronizar usan el mismo estilo verde suave con borde sutil de los *tooltips* (adaptado automáticamente a tema claro y oscuro) e incluyen el botón *Cerrar aviso* (`✕`).
- **Zona horaria y formato**: detección automática del sistema o selección manual (GMT / ciudades), formato de reloj de **24 h** (predeterminado también tras actualizar la app) o **12 h (AM/PM)** e **Inicio de semana del calendario** (*Automático (Android)*, *Domingo* o *Lunes (ISO 8601)*).
- **Configuración base incluida offline**: la app incorpora dentro del propio APK la configuración base de circuitos, grupos y ciclos (incluyendo el ciclo activo `6h/6h` del 28/12/2026 con desfase personalizado) para funcionar desde el primer instante sin necesitar Internet. Nunca sobrescribe tus cambios personales ni una versión más reciente que ya hayas descargado.
- **Sincronización** *(fuentes independientes de datos y ciclo solar)*:
  - **Configuración JSON por HTTPS**: comprueba novedades automáticamente al abrir la app cuando está activada, además de sincronización periódica configurable (*Solo al abrir*, *Cada 1 h*, *Cada 3 h*, *Cada 6 h*, *Cada 12 h* o *Cada 24 h*) y reintento automático al recuperar la conexión. La fuente oficial se muestra de forma limpia como **«Dirección predeterminada»** sin exponer la URL de GitHub, con botones para **Personalizar** una URL alternativa (convierte enlaces `github.com/.../blob/...` a `raw` y codifica espacios) y **Usar dirección predeterminada** para restablecerla en un toque. Si la URL devuelve una versión anterior a la que ya tienes activa, se ignora para evitar retrocesos accidentales.
  - **Resumen de cambios y banner de Inicio**: guarda el último resumen comparativo (`ConfigChangeSummarySheet`, accesible desde *Ver último resumen de cambios* en Ajustes, el botón `[Ver cambios]` en Inicio o al tocar la notificación del sistema), muestra estado discreto por fuente (*Última sincronización: hace … · Versión X*), permite elegir el tiempo de **Autocierre de banners en Inicio** (*Nunca*, *5 s*, *10 s*, *30 s*, *1 min*) y al sincronizar manualmente abre **Resumen de sincronización** para elegir entre *Combinar*, *Reemplazar solo configuración* o *Reemplazar todo* y marcar **«Reemplazar nombres y descripciones personalizadas»** sin afectar favoritos ni *Mi vivienda*.
  - **Horarios solares (Nueva Gerona)**: sincronización automática al abrir si falta la caché del día y actualización diaria cada 24 h en segundo plano en `sunrisesunset.io` (con estado discreto propio) o ajuste manual de amanecer y atardecer.
- **Importar, exportar y respaldos**: exporta archivos `.json` con versionado diario (`YYYY.MM.DD.N`) o códigos compactos `LUZ1-...` compartibles por WhatsApp o Telegram, e incluye **Restaurar respaldo anterior** para revertir el último cambio.
- **Notificaciones**: menú desplegable de antelación (*Sin antelación*, *5 min*, *10 min*, *15 min*, *30 min* o *1 hora*), alcance (*Solo favoritos* o *Todos*), alertas de inicio, fin, próximo restablecimiento o nueva programación (con titular de cambios que abre directamente el resumen), e interruptor independiente **Notificaciones de nueva versión** para activar o silenciar todos los avisos de actualización.
- **Actualizaciones y descargas**: comprueba nuevas versiones en **GitHub Releases** al abrir la app si los avisos están activos y en segundo plano (*Solo al abrir*, *Cada 6 h*, *Cada 12 h*, *Cada 24 h* o *Cada 48 h*), muestra el estado discreto de última comprobación y un punto indicador en Ajustes cuando hay actualización disponible, detecta la ABI compatible (`arm64-v8a` / `armeabi-v7a` / `universal`), permite habilitar la **descarga directa del APK** y ofrece acceso directo a los canales oficiales activos en **GitHub Releases**, **Apklis** (`apklis.cu/application/com.threeare.luzisla`), **Telegram** (`t.me/Luz_Isla`) y **WhatsApp**.
- **Acerca de Luz Isla**: presenta la versión instalada, el resumen de solo lectura **Estado de las fuentes** (Configuración JSON, Horarios solares y Actualizaciones de la app), el *Aviso informativo*, los **créditos del autor (William JP)** y el **Historial de novedades** por categorías (*Agregado*, *Cambiado*, *Corregido* y *Eliminado*) con etiquetas de color y puntos breves en lenguaje cotidiano sincronizados desde `CHANGELOG_LITE.md` en GitHub (indicando *GitHub • En vivo*, *GitHub • Sincronizado* o *Incluido en la app*, con caché offline y recarga manual).

---

## 7. Widgets e ícono dinámico

- **Widget Favorito / Mi vivienda**: muestra automáticamente el estado de tu vivienda principal o primer favorito, ajustando el tamaño del texto de forma adaptable para evitar recortes en cualquier tamaño (incluido `1×1` micro), con etiqueta compacta `Próx.: <hora>` y el botón de actualizar y la hora siempre arriba a la derecha.
- **Widget Configurable**: al añadirlo a la pantalla de inicio te permite elegir el circuito específico y el estilo visual de tarjeta (*Automático*, *Claro*, *Oscuro*, *Transparente*).
- **Widget Todos los favoritos**: muestra en una sola tarjeta compacta todos tus circuitos favoritos en filas combinadas legibles con su estado, tiempo restante y `Próx.: <hora>`, permitiendo tocar cualquier fila para abrir directamente ese circuito.
- **Ícono dinámico del lanzador**: cuando está activado en *Ajustes → Apariencia e interfaz*, cambia el ícono de la app según el estado actual de *Mi vivienda* (con servicio, sin servicio o neutral). Los cambios de alias se difieren de forma segura hasta que la aplicación pasa a segundo plano para evitar cierres inesperados mientras estás dentro de la app.
