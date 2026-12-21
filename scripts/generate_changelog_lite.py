#!/usr/bin/env python3
"""Genera, promueve y valida CHANGELOG_LITE.md usando CHANGELOG.md como fuente única de verdad."""

from __future__ import annotations

import argparse
import datetime
import os
import re
import sys
from dataclasses import dataclass
from typing import Dict, List, Optional, Sequence, Tuple

MAX_BULLETS_PER_SECTION = 4
MAX_BULLET_CHARS = 95
ALLOWED_SECTIONS: Tuple[str, ...] = ("Agregado", "Cambiado", "Corregido", "Eliminado")
DEFAULT_MAINTENANCE_BULLET = "Mejoras internas y correcciones menores de estabilidad."
DEFAULT_APP_CATALOG_PATH = "app/src/main/java/com/example/domain/version/AppChangelogCatalog.kt"
DEFAULT_CHANGELOG_TEST_PATH = "app/src/test/java/com/example/ChangelogSyncTest.kt"

LITE_HEADER = (
    "# Historial resumido — Luz Isla\n\n"
    "<!-- Archivo generado automáticamente desde CHANGELOG.md. No editar manualmente. -->\n"
)

SECTION_HEADER_RE = re.compile(r"^##\s+\[([^\]]+)\](.*)$", re.MULTILINE)
SUBSECTION_RE = re.compile(r"^###\s+(.+?)\s*$", re.MULTILINE)
BUNDLED_HISTORY_SIG_RE = re.compile(
    r"(?m)^(?P<indent>[ \t]*)fun\s+bundledLiteHistory\s*\([^)]*\)\s*:\s*List<AppReleaseLiteSummary>\s*=\s*listOf\("
)
TEST_FIRST_VERSION_RE = re.compile(
    r'(assertEquals\(\s*")([^"]+)("\s*,\s*bundled\.first\(\)\.version\s*\))'
)
ISO_DATE_RE = re.compile(r"\b(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})\b")
URL_RE = re.compile(r"https?://\S+")
MD_LINK_RE = re.compile(r"\[([^\]]+)\]\([^)]+\)")
PARENS_RE = re.compile(r"\s*\(([^()]*)\)")
BACKTICK_RE = re.compile(r"`([^`]*)`")
PATH_TOKEN_RE = re.compile(r"(?:\b(?:en|de|desde|por|y|e)\s+)?\.?[A-Za-z0-9_-]+/[A-Za-z0-9_./-]*")
CODE_TOKEN_RE = re.compile(
    r"\b(?:"
    r"[A-Za-z0-9_.-]+(?:Kt|Manager|Service|Worker|Provider|Repository|ViewModel|"
    r"Coordinator|Analyzer|Dialog|Sheet|Screen|Card|Row|Box|Bar|Host|Catalog|"
    r"Engine|Utils|Codec|Tokens|Motion|Mode|State|Event|Result|Config|Rule|Entity|Dao)"
    r"|[A-Za-z0-9_.-]+\.(?:kt|java|xml|py|yml|yaml|json|kts|pro|properties|md|apk|txt)"
    r"|[a-z]+_[a-z0-9_]+"
    r"|[A-Z]{2,}_[A-Z0-9_]+"
    r")\b"
)
ISSUE_REF_RE = re.compile(r"\s*\(#?\d+(?:[–\-,\s]+#?\d+)*\)")
WS_RE = re.compile(r"\s+")

SECTION_ALIASES: Dict[str, str] = {
    "agregado": "Agregado",
    "añadido": "Agregado",
    "nuevo": "Agregado",
    "cambiado": "Cambiado",
    "mejorado": "Cambiado",
    "corregido": "Corregido",
    "arreglado": "Corregido",
    "eliminado": "Eliminado",
    "retirado": "Eliminado",
}

# Resúmenes redactados en lenguaje cotidiano para el historial ya publicado (<= 4 puntos por sección).
# Las versiones futuras que no figuren aquí se generan automáticamente desde CHANGELOG.md.
CURATED_LITE_ENTRIES: Dict[str, Dict[str, Tuple[str, ...]]] = {
    "2026.12.19.2": {
        "Cambiado": (
            "Historial de novedades organizado por categorías con etiquetas de color y puntos breves.",
        ),
        "Corregido": (
            "Sincronización automática del historial resumido al publicar nuevas versiones.",
        ),
    },
    "2026.12.19.1": {
        "Agregado": (
            "Configuración base incluida en la app para usarla sin conexión desde el inicio.",
            "Deslizamiento lateral en la barra inferior y entre Edición y Programación.",
            "Ayudas rápidas en verde suave al mantener pulsados botones y filtros.",
            "Resumen claro de cambios y aviso único de estado en Inicio.",
        ),
        "Cambiado": (
            "Tarjetas de Edición y Programación con tuerquita y bandeja desplegable de acciones.",
            "Filtro Personalizados y avisos inferiores en verde suave acordes al tema.",
            "Formato de 24 horas por defecto en la app y en los widgets.",
            "Widgets más legibles, sin textos recortados y con botón de actualizar arriba.",
        ),
        "Corregido": (
            "Mejoras de estabilidad en tareas en segundo plano y al actualizar la pantalla.",
            "Correcciones de accesibilidad y textos en controles de filtro.",
            "Mayor fluidez en pruebas y animaciones de desplazamiento.",
        ),
        "Eliminado": (
            "Archivos, recursos e importaciones sin uso para aligerar la aplicación.",
        ),
    },
    "2026.12.13.1": {
        "Agregado": (
            "Interruptor Solo vigentes en Ciclos y Grupos para ocultar elementos antiguos.",
            "Límite automático en el calendario para no retroceder antes del primer ciclo.",
            "Opción para borrar grupos exclusivos al eliminar un ciclo no vigente.",
            "Botones para duplicar ciclos y grupos sin modificar los originales.",
        ),
        "Cambiado": (
            "Ciclos ordenados mostrando primero el vigente y guías de uso actualizadas.",
        ),
        "Corregido": (
            "Cálculos más precisos en cambios que cruzan la medianoche y en relaciones.",
        ),
    },
    "2026.12.08.1": {
        "Agregado": (
            "Validación automática más rápida cuando solo cambia el número de versión.",
        ),
        "Cambiado": (
            "Actualización de librerías internas y documentación lista para publicar.",
        ),
        "Corregido": (
            "Arreglado el flujo automático de publicación de nuevas versiones.",
        ),
        "Eliminado": (
            "Limpieza de componentes, archivos y recursos que ya no se usaban.",
        ),
    },
    "2026.12.07.2": {
        "Agregado": (
            "Indicador del ciclo vigente en la barra de fechas del calendario.",
        ),
        "Cambiado": (
            "Controles del calendario más limpios y claros en la vista de rotativos.",
        ),
        "Corregido": (
            "Rotativos muestra solo los grupos del ciclo activo en la fecha elegida.",
        ),
    },
    "2026.12.07.1": {
        "Agregado": (
            "Semanas naturales configurables en el calendario (automático, domingo o lunes).",
            "Modo Lite en Apariencia para ahorrar batería y mejorar fluidez.",
            "Acceso directo al canal oficial de descarga en Apklis.",
        ),
        "Cambiado": (
            "Ajustes reorganizados y etiquetas de estado en una sola línea legible.",
        ),
        "Corregido": (
            "Sincronización exacta del botón Hoy y la rueda de días en calendario.",
            "Horarios diarios completos aunque esté activa la vista centrada.",
        ),
    },
    "2026.12.06.2": {
        "Agregado": (
            "Revisión completa de textos para que sean más claros y cotidianos.",
        ),
        "Cambiado": (
            "Los totales del día siempre calculan las 24 horas completas.",
        ),
        "Corregido": (
            "Mayor estabilidad al ejecutar las comprobaciones automáticas.",
        ),
    },
    "2026.12.06.1": {
        "Agregado": (
            "Rediseño completo con estilo Material 3 Expressive y animaciones suaves.",
            "Diálogos, menús y avisos con diseño unificado y botones más cómodos.",
            "Un circuito puede pertenecer a grupos de ciclos diferentes.",
            "Revisión previa al sincronizar para conservar o reemplazar nombres propios.",
        ),
        "Cambiado": (
            "Fuente oficial simplificada como Dirección predeterminada en Ajustes.",
            "Mejor adaptación visual en pantallas pequeñas y grandes.",
        ),
        "Corregido": (
            "Evitados solapamientos y recortes en ventanas con textos largos.",
        ),
    },
    "2026.12.03.2": {
        "Agregado": (
            "Nuevo widget compacto para ver todos tus circuitos favoritos juntos.",
        ),
        "Cambiado": (
            "Widgets más adaptables con saltos de línea para evitar recortes.",
        ),
        "Corregido": (
            "Solución al error de carga de los widgets tras actualizar la app.",
        ),
    },
    "2026.12.03.1": {
        "Agregado": (
            "Orden predeterminado por código oficial en la lista de circuitos.",
            "Historial resumido de novedades dentro de Acerca de Luz Isla.",
        ),
        "Cambiado": (
            "Buscador y filtros más uniformes en Inicio y Circuitos.",
            "Tarjeta de novedades más limpia con etiqueta de origen visible.",
        ),
        "Corregido": (
            "Totales diarios exactos de 24 horas al centrar la vista en la hora actual.",
        ),
        "Eliminado": (
            "Retirado el antiguo archivo auxiliar de historial.",
        ),
    },
    "2026.12.01.4": {
        "Cambiado": (
            "Ajuste del identificador oficial de la app para su publicación.",
        ),
    },
    "2026.12.01.3": {
        "Agregado": (
            "Accesos directos a los canales oficiales de Telegram y WhatsApp.",
        ),
        "Corregido": (
            "Publicación de versiones más estable y mejor verificación de firmas.",
        ),
    },
    "2026.12.01.2": {
        "Agregado": (
            "Enlaces activos a los canales oficiales de Telegram y WhatsApp.",
        ),
        "Corregido": (
            "Reforzada la verificación automática del instalador antes de publicar.",
        ),
    },
    "2026.12.01.1": {
        "Agregado": (
            "Control independiente para horarios, ciclo solar y actualizaciones.",
            "Opción para mostrar etiquetas de hora cada 2, 3 o 4 horas.",
            "Selector para ordenar los circuitos por nombre, modalidad u orden manual.",
            "Interruptor para activar o silenciar avisos de nuevas versiones.",
        ),
        "Cambiado": (
            "Avisos más discretos en Inicio y punto indicador en Actualizaciones.",
            "Etiquetas más compactas en Rotativos y Fijos dentro del calendario.",
        ),
        "Corregido": (
            "Corregido el desfase de 1 minuto en el resumen diario centrado.",
            "Cambio seguro del ícono dinámico cuando la app pasa a segundo plano.",
        ),
        "Eliminado": (
            "Retirado el interruptor global antiguo de comprobación.",
        ),
    },
    "2026.11.27.16": {
        "Agregado": (
            "Separación entre pruebas automáticas y publicación oficial de versiones.",
            "Historial de novedades actualizado desde Internet con copia sin conexión.",
        ),
        "Cambiado": (
            "Acerca de Luz Isla muestra origen, última consulta y botón de recarga.",
        ),
    },
    "2026.11.27.12": {
        "Agregado": (
            "Aviso y notificación cuando hay una versión más reciente disponible.",
            "Descarga directa del instalador compatible desde la app.",
            "Resumen diario con el total de horas con y sin servicio.",
            "Sección de créditos e historial de novedades en Ajustes.",
        ),
        "Cambiado": (
            "Fecha completa sin recortes en la cabecera de Inicio.",
            "Rueda de días adaptada automáticamente a tema claro y oscuro.",
        ),
        "Corregido": (
            "Corregidos recortes y saltos de línea en formularios y detalles del día.",
        ),
    },
    "2026.11.26.1": {
        "Agregado": (
            "Menús desplegables claros para antelación de avisos y sincronización.",
            "Mejoras automáticas en la publicación de instaladores oficiales.",
        ),
        "Cambiado": (
            "Pestañas de Ajustes organizadas en cuadrícula 2×2 más cómoda.",
            "Mejor contraste nocturno y contadores más fáciles de leer.",
        ),
        "Corregido": (
            "Eliminada la franja vacía al ocultar la barra inferior plegable.",
        ),
    },
    "2026.11.25.2": {
        "Agregado": (
            "Carpeta comunitaria de horarios y guía completa de uso.",
            "Marcas cada hora en la barra de 24 horas con cambio de día visible.",
        ),
        "Cambiado": (
            "Contadores claros con Quedan cuando hay luz y Faltan cuando no hay.",
            "Nombres de instaladores más simples y claros al descargar.",
        ),
        "Corregido": (
            "Retirada la opción duplicada de centrar la línea de tiempo.",
        ),
        "Eliminado": (
            "Ocultado temporalmente el enlace de tienda aún no disponible.",
        ),
    },
    "2026.11.25.1": {
        "Agregado": (
            "Sincronización entre el selector de fecha y la rueda de días.",
            "Barra de fechas fija en Circuitos y ayuda clara para cada relación.",
            "Íconos sencillos en todos los filtros de la app.",
        ),
        "Cambiado": (
            "Botón renombrado a Detalles y filtro simplificado a Todos.",
        ),
        "Corregido": (
            "Eliminada la franja negra superior en Circuitos y Ajustes.",
        ),
    },
    "2026.11.24.1": {
        "Agregado": (
            "Cielo día/noche sincronizado con los horarios solares de Nueva Gerona.",
            "Excepciones manuales por rango de fechas (Desde / Hasta).",
            "Opción para centrar la vista de 24 horas en el momento actual.",
            "Nuevos filtros con íconos en Calendario y chip Fijos en Circuitos.",
        ),
        "Cambiado": (
            "Ocultación automática de filtros vacíos en Inicio.",
        ),
        "Corregido": (
            "Las relaciones sincronizadas tienen prioridad sobre grupos y horarios fijos.",
        ),
    },
    "2026.11.23.1": {
        "Agregado": (
            "Sistema de versiones diarias y detección de actualizaciones disponibles.",
            "Comprobación automática al abrir la app de horarios, ciclo solar y versión.",
        ),
    },
    "1.0.0": {
        "Agregado": (
            "Catálogo inicial de circuitos de la Isla de la Juventud y cálculo sin conexión.",
            "Pantallas de Inicio, Calendario, Circuitos, Ajustes y guía inicial.",
            "Exportación e importación de horarios con respaldo previo automático.",
            "Alertas locales anticipadas, widgets e ícono dinámico para Mi vivienda.",
        ),
    },
}


@dataclass(frozen=True)
class LiteSection:
    title: str
    items: Tuple[str, ...]


@dataclass(frozen=True)
class LiteEntry:
    version: str
    date_label: str
    sections: Tuple[LiteSection, ...]
    sort_key: Tuple[int, ...]


def strip_html_comments(text: str) -> str:
    return re.sub(r"<!--.*?-->", "", text, flags=re.DOTALL)


def mask_html_comments(text: str) -> str:
    """Reemplaza el contenido de comentarios HTML por espacios preservando índices y saltos de línea."""
    def _blank(match: re.Match[str]) -> str:
        return re.sub(r"[^\n]", " ", match.group(0))

    return re.sub(r"<!--.*?-->", _blank, text, flags=re.DOTALL)


def is_placeholder_version(version: str) -> bool:
    """Detecta encabezados de plantilla como 'YYYY.MM.DD.N' que nunca deben tratarse como releases reales."""
    norm = version.strip().lstrip("vV")
    if not norm:
        return True
    if norm.upper() == "YYYY.MM.DD.N":
        return True
    return bool(re.search(r"\b(?:YYYY|MM|DD)\b", norm))


def version_sort_key(version: str) -> Tuple[int, ...]:
    nums = [int(part) for part in re.findall(r"\d+", version)]
    if len(nums) == 4 and nums[0] >= 2000:
        return (1, nums[0], nums[1], nums[2], nums[3])
    while len(nums) < 4:
        nums.append(0)
    return (0, nums[0], nums[1], nums[2], nums[3])


def parse_date_label(version: str, header_rest: str) -> str:
    rest = re.sub(r"\(`[^`]*`\)", "", header_rest).strip()
    if not rest.startswith("-"):
        raise ValueError(
            f"La versión [{version}] no tiene fecha o etiqueta de publicación después de ' - ' en su encabezado."
        )
    date_part = rest[1:].strip()
    if not date_part:
        raise ValueError(f"Falta la fecha en la versión [{version}].")

    iso_match = ISO_DATE_RE.search(date_part)
    if iso_match:
        y, m, d = map(int, iso_match.groups())
        try:
            parsed = datetime.date(y, m, d)
        except ValueError as exc:
            raise ValueError(
                f"La versión [{version}] tiene una fecha inválida ({date_part}): {exc}"
            ) from exc
        return parsed.isoformat()

    if re.search(r"\d{2,}[-/.]\d{1,}", date_part):
        raise ValueError(
            f"La versión [{version}] tiene un formato de fecha inválido: '{date_part}'."
        )

    return date_part


def _looks_technical_paren(inner: str) -> bool:
    s = inner.strip()
    if not s:
        return True
    if any(tok in s for tok in (".kt", ".java", ".xml", ".py", ".yml", ".json", ".kts", ".pro", ".properties", ".md")):
        return True
    if "/" in s and not re.search(r"\b\d+h\s*/\s*\d+h\b|\b12\s*h\s*/\s*24\s*h\b|\bam\s*/\s*pm\b|\bDesde\s*/\s*Hasta\b", s, flags=re.IGNORECASE):
        return True
    if "=" in s or "->" in s or "→" in s or ".." in s:
        return True
    if re.search(r"^#\d+", s):
        return True
    if re.search(r"\b[A-Z][a-z]+[A-Z][A-Za-z0-9]*\b", s):
        return True
    if re.search(r"\b[a-z]+_[a-z0-9_]+\b", s):
        return True
    if re.search(r"\b[A-Z]{2,}_[A-Z0-9_]+\b", s):
        return True
    if re.search(r"\b(?:Build|build-tools|v\d+→v\d+|O\(K|SHA-256|ABI|HTTP|PR)\b", s):
        return True
    if len(s) > 40:
        return True
    return False


def _truncate_clean(text: str, max_chars: int = MAX_BULLET_CHARS) -> str:
    s = text.strip().rstrip(".,;:")
    if not s:
        return ""
    if len(s) <= max_chars - 1:
        return s + "."

    candidate = s[: max_chars - 1]
    for sep in ("; ", ": ", " — ", ", "):
        pos = candidate.rfind(sep)
        if pos >= max_chars // 2:
            return candidate[:pos].rstrip(".,;:") + "."

    pos = candidate.rfind(" ")
    if pos >= max_chars // 2:
        cut = candidate[:pos].rstrip(".,;:")
        while True:
            new_cut = re.sub(
                r"\s+(?:de|del|la|el|los|las|en|por|para|con|sin|y|o|e|u|a|al|que|un|una|su|sus|como|cuando|donde|se|tras)$",
                "",
                cut,
                flags=re.IGNORECASE,
            ).rstrip(".,;:")
            if new_cut == cut:
                break
            cut = new_cut
        if cut:
            return cut + "."
    return candidate.rstrip(".,;:") + "."


def simplify_bullet_text(raw: str, max_chars: int = MAX_BULLET_CHARS) -> str:
    """Convierte un punto detallado de CHANGELOG.md en una frase corta y cotidiana."""
    text = raw.strip()
    if not text:
        return ""

    text = MD_LINK_RE.sub(r"\1", text)
    text = URL_RE.sub("", text)
    text = ISSUE_REF_RE.sub("", text)
    text = BACKTICK_RE.sub(r"\1", text)

    bold_lead_match = re.match(r"^\*\*([^*]+)\*\*\s*(?::|—|-)\s*(.+)$", text)
    lead_title: Optional[str] = None
    body_part: Optional[str] = None
    if bold_lead_match:
        lead_title = bold_lead_match.group(1).strip()
        body_part = bold_lead_match.group(2).strip()
        text = f"{lead_title}: {body_part}"

    text = text.replace("**", "")
    text = re.sub(r"\*([^*]+)\*", r"\1", text)

    for _ in range(3):
        def _replace_paren(match: re.Match[str]) -> str:
            return "" if _looks_technical_paren(match.group(1)) else match.group(0)

        new_text = PARENS_RE.sub(_replace_paren, text)
        if new_text == text:
            break
        text = new_text

    if lead_title and body_part:
        clean_lead = PARENS_RE.sub(
            lambda m: "" if _looks_technical_paren(m.group(1)) else m.group(0),
            lead_title,
        )
        clean_lead = PATH_TOKEN_RE.sub("", clean_lead)
        clean_lead = clean_lead.replace("**", "").strip(" .,:;-—")
        clean_lead = WS_RE.sub(" ", clean_lead)
        clean_lead = clean_lead.replace("«", "").replace("»", "").replace('"', "")
        if (
            10 <= len(clean_lead) <= max_chars - 1
            and not CODE_TOKEN_RE.search(clean_lead)
            and "/" not in clean_lead
        ):
            return _truncate_clean(clean_lead, max_chars)

    if len(text) > max_chars and ";" in text:
        first_clause = text.split(";", 1)[0].strip()
        if len(first_clause) >= 24:
            text = first_clause

    text = PATH_TOKEN_RE.sub("", text)
    text = re.sub(r"\bO\(K log K\)", "", text)
    text = text.replace("`", "")
    text = re.sub(r"\s*\(\s*\)", "", text)

    def _strip_inline_code(match: re.Match[str]) -> str:
        tok = match.group(0)
        if tok in {"JSON", "HTTPS", "APK", "GMT", "ISO", "AM", "PM", "URL", "CI", "PR", "UX", "UI", "3D", "24h", "R8", "ID", "SQL"}:
            return tok
        return ""

    text = CODE_TOKEN_RE.sub(_strip_inline_code, text)
    text = WS_RE.sub(" ", text).strip(" ,.;:-—")
    text = re.sub(r"\s+([,.;:])", r"\1", text)
    text = re.sub(r"([,.;:])\s*([,.;:])+", r"\1", text)
    text = re.sub(r"\b(?:en|de|para|con|por|y)\s*$", "", text, flags=re.IGNORECASE).strip(" ,.;:-—")

    if not text:
        return ""
    if text[0].islower():
        text = text[0].upper() + text[1:]
    return _truncate_clean(text, max_chars)


def _extract_top_level_bullets(sub_body: str) -> List[str]:
    bullets: List[str] = []
    for raw_line in sub_body.splitlines():
        if not raw_line.strip() or raw_line.strip() == "---":
            continue
        if re.match(r"^[-*•]\s+", raw_line):
            cleaned = re.sub(r"^[-*•]\s+", "", raw_line).strip()
            if cleaned:
                bullets.append(cleaned)
    return bullets


def extract_sections(version: str, body: str, use_curated: bool = True) -> Tuple[LiteSection, ...]:
    if use_curated and version in CURATED_LITE_ENTRIES:
        curated = CURATED_LITE_ENTRIES[version]
        sections = [
            LiteSection(title=name, items=tuple(curated[name][:MAX_BULLETS_PER_SECTION]))
            for name in ALLOWED_SECTIONS
            if curated.get(name)
        ]
        if sections:
            return tuple(sections)

    subsections = list(SUBSECTION_RE.finditer(body))
    if not subsections:
        # Fallback seguro en lenguaje cotidiano para versiones de mantenimiento sin categorías
        return (LiteSection(title="Cambiado", items=(DEFAULT_MAINTENANCE_BULLET,)),)

    grouped: Dict[str, List[str]] = {name: [] for name in ALLOWED_SECTIONS}

    for idx, match in enumerate(subsections):
        heading_raw = match.group(1).strip().lower()
        canonical = SECTION_ALIASES.get(heading_raw)
        if canonical is None:
            continue

        start = match.end()
        end = subsections[idx + 1].start() if idx + 1 < len(subsections) else len(body)
        sub_body = body[start:end]

        for bullet_raw in _extract_top_level_bullets(sub_body):
            simplified = simplify_bullet_text(bullet_raw)
            if simplified and simplified not in grouped[canonical]:
                grouped[canonical].append(simplified)

    result: List[LiteSection] = []
    for name in ALLOWED_SECTIONS:
        items = grouped[name][:MAX_BULLETS_PER_SECTION]
        if items:
            result.append(LiteSection(title=name, items=tuple(items)))

    if not result:
        # Evita tumbar el flujo de release cuando los puntos existen pero se quedan vacíos tras limpiar jerga técnica
        return (LiteSection(title="Cambiado", items=(DEFAULT_MAINTENANCE_BULLET,)),)

    return tuple(result)


def parse_changelog_entries(changelog_text: str, use_curated: bool = True) -> List[LiteEntry]:
    clean = strip_html_comments(changelog_text)
    matches = list(SECTION_HEADER_RE.finditer(clean))
    if not matches:
        raise ValueError("CHANGELOG.md no contiene secciones de versiones con formato '## [versión]'.")

    seen_versions = set()
    entries: List[LiteEntry] = []

    for idx, match in enumerate(matches):
        raw_version = match.group(1).strip()
        header_rest = match.group(2).strip()
        if not raw_version or raw_version.lower() == "unreleased" or is_placeholder_version(raw_version):
            continue

        norm_version = raw_version.lstrip("vV")
        if norm_version in seen_versions:
            raise ValueError(f"Versión duplicada detectada en CHANGELOG.md: [{raw_version}].")
        seen_versions.add(norm_version)

        body_start = match.end()
        body_end = matches[idx + 1].start() if idx + 1 < len(matches) else len(clean)
        body = clean[body_start:body_end]

        date_label = parse_date_label(norm_version, header_rest)
        sections = extract_sections(norm_version, body, use_curated=use_curated)

        entries.append(
            LiteEntry(
                version=norm_version,
                date_label=date_label,
                sections=sections,
                sort_key=version_sort_key(norm_version),
            )
        )

    if not entries:
        raise ValueError("No se encontraron versiones publicadas válidas en CHANGELOG.md.")

    entries.sort(key=lambda item: item.sort_key, reverse=True)
    return entries


def render_lite_markdown(entries: Sequence[LiteEntry]) -> str:
    blocks = [LITE_HEADER.rstrip("\n")]
    for entry in entries:
        lines = [f"## [{entry.version}] - {entry.date_label}"]
        for section in entry.sections:
            lines.append("")
            lines.append(f"### {section.title}")
            for item in section.items:
                lines.append(f"- {item}")
        blocks.append("\n".join(lines))
    return "\n\n".join(blocks) + "\n"


def validate_lite_structure(lite_text: str) -> None:
    """Valida reglas estructurales de CHANGELOG_LITE.md (secciones permitidas, tope de 4 puntos, sin vacías)."""
    clean = strip_html_comments(lite_text)
    matches = list(SECTION_HEADER_RE.finditer(clean))
    if not matches:
        raise ValueError("CHANGELOG_LITE.md no contiene versiones válidas.")

    for idx, match in enumerate(matches):
        ver = match.group(1).strip().lstrip("vV")
        if ver.lower() == "unreleased":
            raise ValueError("CHANGELOG_LITE.md no debe contener la sección [Unreleased].")
        if is_placeholder_version(ver):
            raise ValueError(f"CHANGELOG_LITE.md no debe contener la plantilla [{ver}].")

        start = match.end()
        end = matches[idx + 1].start() if idx + 1 < len(matches) else len(clean)
        body = clean[start:end]
        subs = list(SUBSECTION_RE.finditer(body))
        if not subs:
            raise ValueError(f"La versión [{ver}] en CHANGELOG_LITE.md no tiene subsecciones de categoría.")

        for s_idx, sub in enumerate(subs):
            title = sub.group(1).strip()
            if title not in ALLOWED_SECTIONS:
                raise ValueError(
                    f"La versión [{ver}] en CHANGELOG_LITE.md tiene una sección no permitida: '{title}'."
                )
            s_start = sub.end()
            s_end = subs[s_idx + 1].start() if s_idx + 1 < len(subs) else len(body)
            bullets = _extract_top_level_bullets(body[s_start:s_end])
            if not bullets:
                raise ValueError(
                    f"La sección '### {title}' de [{ver}] en CHANGELOG_LITE.md está vacía."
                )
            if len(bullets) > MAX_BULLETS_PER_SECTION:
                raise ValueError(
                    f"La sección '### {title}' de [{ver}] supera el máximo de {MAX_BULLETS_PER_SECTION} puntos "
                    f"(actual: {len(bullets)})."
                )
            for b in bullets:
                if len(b) > MAX_BULLET_CHARS:
                    raise ValueError(
                        f"Un punto de '### {title}' en [{ver}] supera {MAX_BULLET_CHARS} caracteres ({len(b)}): '{b}'."
                    )


def validate_existing_lite(existing_text: str, entries: Sequence[LiteEntry], expected_text: str) -> None:
    expected_versions = {e.version for e in entries}
    lite_versions = []
    for match in SECTION_HEADER_RE.finditer(strip_html_comments(existing_text)):
        ver = match.group(1).strip().lstrip("vV")
        if ver:
            lite_versions.append(ver)

    extra_versions = [v for v in lite_versions if v not in expected_versions]
    if extra_versions:
        raise ValueError(
            "CHANGELOG_LITE.md contiene versiones inexistentes en CHANGELOG.md: "
            + ", ".join(f"[{v}]" for v in extra_versions)
        )

    validate_lite_structure(existing_text)

    if existing_text != expected_text:
        raise ValueError(
            "CHANGELOG_LITE.md está desincronizado respecto a CHANGELOG.md. "
            "Ejecuta 'python3 scripts/generate_changelog_lite.py' y confirma ambos archivos."
        )


def promote_unreleased_section(
    changelog_text: str,
    version_name: str,
    release_date: str,
    build_code: str = "",
    fallback_body: str = "",
    require_content: bool = False,
) -> Tuple[str, bool]:
    """
    Promueve de forma idempotente ## [Unreleased] a ## [<version_name>] - <release_date>.
    Con require_content=True falla con ValueError si [Unreleased] no existe o no tiene
    puntos válidos en Agregado/Cambiado/Corregido/Eliminado.
    Retorna (nuevo_texto, hubo_cambios).
    """
    norm_ver = version_name.strip().lstrip("vV")
    if not norm_ver:
        raise ValueError("version_name es obligatorio para promover [Unreleased].")

    clean = strip_html_comments(changelog_text)
    existing_ver_re = re.compile(rf"^##\s+\[v?{re.escape(norm_ver)}\](?:\s|$)", re.MULTILINE)
    if existing_ver_re.search(clean):
        return changelog_text, False

    masked = mask_html_comments(changelog_text)
    unrel_header_re = re.compile(r"^##\s+\[Unreleased\][^\n]*\n", re.MULTILINE | re.IGNORECASE)
    unrel_header_match = unrel_header_re.search(masked)
    header_suffix = f" (`Build {build_code}`)" if build_code else ""
    new_version_header = f"## [{norm_ver}] - {release_date}{header_suffix}"

    if not unrel_header_match:
        if require_content:
            raise ValueError(
                "CHANGELOG.md no contiene la sección '## [Unreleased]' con las novedades de la release."
            )
        body_to_insert = fallback_body.strip() or f"### Cambiado\n- {DEFAULT_MAINTENANCE_BULLET}"
        first_ver = re.search(r"^##\s+\[", masked, re.MULTILINE)
        block = f"## [Unreleased]\n\n---\n\n{new_version_header}\n\n{body_to_insert}\n\n---\n\n"
        if first_ver:
            updated = changelog_text[: first_ver.start()] + block + changelog_text[first_ver.start() :]
        else:
            updated = changelog_text.rstrip() + "\n\n" + block
        return updated, True

    match_start = unrel_header_match.start()
    header_end = unrel_header_match.end()
    # Buscar el siguiente encabezado real '## [' fuera de comentarios HTML para no cortar la plantilla
    next_header_match = re.search(r"^##\s+\[", masked[header_end:], re.MULTILINE)
    match_end = header_end + next_header_match.start() if next_header_match else len(changelog_text)

    unrel_header = changelog_text[match_start:header_end]
    unrel_raw_body = changelog_text[header_end:match_end]

    comment_match = re.match(r"(\s*<!--.*?-->\s*)", unrel_raw_body, flags=re.DOTALL)
    preserved_comment = comment_match.group(1).strip() if comment_match else ""
    after_comment = unrel_raw_body[comment_match.end() :] if comment_match else unrel_raw_body

    cleaned_body = re.sub(r"(?:\r?\n)+\s*---\s*$", "", after_comment.strip()).strip()
    if not cleaned_body:
        if require_content:
            raise ValueError(
                "La sección [Unreleased] en CHANGELOG.md está vacía. "
                "Agrega las novedades en Agregado, Cambiado, Corregido o Eliminado antes de lanzar la release oficial."
            )
        cleaned_body = fallback_body.strip() or f"### Cambiado\n- {DEFAULT_MAINTENANCE_BULLET}"

    if not SUBSECTION_RE.search(strip_html_comments(cleaned_body)):
        if require_content:
            raise ValueError(
                "La sección [Unreleased] en CHANGELOG.md debe incluir al menos una subsección "
                "(### Agregado, ### Cambiado, ### Corregido o ### Eliminado) con puntos válidos."
            )
        cleaned_body = "### Cambiado\n" + cleaned_body

    # Comprobar que el cuerpo promovido conserve al menos una categoría con puntos reales
    has_valid_bullet = False
    clean_promoted = strip_html_comments(cleaned_body)
    promoted_subs = list(SUBSECTION_RE.finditer(clean_promoted))
    for s_idx, sub in enumerate(promoted_subs):
        canonical = SECTION_ALIASES.get(sub.group(1).strip().lower())
        if canonical is None:
            continue
        s_start = sub.end()
        s_end = promoted_subs[s_idx + 1].start() if s_idx + 1 < len(promoted_subs) else len(clean_promoted)
        if _extract_top_level_bullets(clean_promoted[s_start:s_end]):
            has_valid_bullet = True
            break
    if not has_valid_bullet:
        if require_content:
            raise ValueError(
                "La sección [Unreleased] en CHANGELOG.md no contiene puntos válidos en "
                "Agregado, Cambiado, Corregido o Eliminado. Agrega las novedades antes de lanzar la release oficial."
            )
        cleaned_body = fallback_body.strip() or f"### Cambiado\n- {DEFAULT_MAINTENANCE_BULLET}"

    clean_unreleased_parts = [unrel_header.rstrip("\n")]
    if preserved_comment:
        clean_unreleased_parts.extend(["", preserved_comment])
    clean_unreleased_parts.extend(["", "---", "", new_version_header, "", cleaned_body, "", "---", ""])
    replacement = "\n".join(clean_unreleased_parts) + "\n"

    updated = changelog_text[:match_start] + replacement + changelog_text[match_end:].lstrip("\n")
    return updated, True


def format_lite_date_label(raw_date: str) -> str:
    """Replica AppChangelogCatalog.formatLiteDateLabel para mantener paridad exacta."""
    trimmed = raw_date.strip()
    if not trimmed:
        return "Lanzamiento"
    if trimmed.lower() in ("lanzamiento inicial", "inicial"):
        return "Inicial"
    iso_match = re.match(r"^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})$", trimmed)
    if iso_match:
        year, month, day = iso_match.groups()
        return f"{day.zfill(2)}/{month.zfill(2)}/{year}"
    return trimmed


def escape_kotlin_string(text: str) -> str:
    return text.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$")


def render_bundled_lite_history_kotlin(entries: Sequence[LiteEntry], indent: str = "    ") -> str:
    """Renderiza el cuerpo de listOf(...) de AppChangelogCatalog.bundledLiteHistory()."""
    if not entries:
        raise ValueError("No hay entradas para renderizar en bundledLiteHistory().")
    i1 = indent
    i2 = indent + "    "
    i3 = indent + "        "
    i4 = indent + "            "
    i5 = indent + "                "
    i6 = indent + "                    "

    lines = [
        f"{i1}fun bundledLiteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> = listOf("
    ]
    for e_idx, entry in enumerate(entries):
        ver_label = entry.version if entry.version.lower().startswith("v") else f"v{entry.version}"
        date_label = format_lite_date_label(entry.date_label)
        lines.append(f"{i2}AppReleaseLiteSummary(")
        lines.append(f'{i3}version = "{escape_kotlin_string(ver_label)}",')
        lines.append(f'{i3}dateLabel = "{escape_kotlin_string(date_label)}",')
        lines.append(f"{i3}sections = listOf(")
        for s_idx, section in enumerate(entry.sections):
            lines.append(f"{i4}AppReleaseLiteSection(")
            lines.append(f'{i5}title = "{escape_kotlin_string(section.title)}",')
            lines.append(f"{i5}items = listOf(")
            for b_idx, item in enumerate(section.items):
                comma = "," if b_idx + 1 < len(section.items) else ""
                lines.append(f'{i6}"{escape_kotlin_string(item)}"{comma}')
            lines.append(f"{i5})")
            sec_comma = "," if s_idx + 1 < len(entry.sections) else ""
            lines.append(f"{i4}){sec_comma}")
        lines.append(f"{i3})")
        entry_comma = "," if e_idx + 1 < len(entries) else ""
        lines.append(f"{i2}){entry_comma}")
    lines.append(f"{i1})")
    return "\n".join(lines)


def _find_bundled_history_span(catalog_text: str) -> Tuple[int, int, str]:
    match = BUNDLED_HISTORY_SIG_RE.search(catalog_text)
    if not match:
        raise ValueError("No se encontró la función bundledLiteHistory(...) = listOf( en AppChangelogCatalog.kt.")
    start = match.start()
    indent = match.group("indent")
    open_paren = match.end() - 1
    depth = 0
    in_string = False
    escaped = False
    pos = open_paren
    length = len(catalog_text)
    while pos < length:
        ch = catalog_text[pos]
        if in_string:
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == '"':
                in_string = False
        else:
            if ch == '"':
                in_string = True
            elif ch == "(":
                depth += 1
            elif ch == ")":
                depth -= 1
                if depth == 0:
                    return start, pos + 1, indent
        pos += 1
    raise ValueError("Paréntesis sin cerrar en bundledLiteHistory(...) de AppChangelogCatalog.kt.")


def update_app_changelog_catalog_text(
    catalog_text: str, entries: Sequence[LiteEntry]
) -> Tuple[str, bool]:
    start, end, indent = _find_bundled_history_span(catalog_text)
    replacement = render_bundled_lite_history_kotlin(entries, indent=indent)
    if catalog_text[start:end] == replacement:
        return catalog_text, False
    return catalog_text[:start] + replacement + catalog_text[end:], True


def update_changelog_sync_test_text(test_text: str, latest_version: str) -> Tuple[str, bool]:
    norm = latest_version.strip()
    expected = norm if norm.lower().startswith("v") else f"v{norm}"
    matches = list(TEST_FIRST_VERSION_RE.finditer(test_text))
    if len(matches) != 1:
        raise ValueError(
            "No se encontró de forma única assertEquals(\"v...\", bundled.first().version) en ChangelogSyncTest.kt."
        )
    m = matches[0]
    if m.group(2) == expected:
        return test_text, False
    updated = test_text[: m.start(2)] + expected + test_text[m.end(2) :]
    return updated, True


def strip_managed_region(text: str, kind: str) -> str:
    """Elimina la región administrada para comprobar que un PR automático no tocó otra lógica Kotlin."""
    if kind == "catalog":
        start, end, _ = _find_bundled_history_span(text)
        return text[:start] + "<MANAGED_BUNDLED_HISTORY>" + text[end:]
    if kind == "test":
        matches = list(TEST_FIRST_VERSION_RE.finditer(text))
        if len(matches) != 1:
            raise ValueError("No se encontró la aserción única de versión en ChangelogSyncTest.kt.")
        m = matches[0]
        return text[: m.start(2)] + "<MANAGED_VERSION>" + text[m.end(2) :]
    raise ValueError(f"Tipo de archivo desconocido: {kind}")


def main(argv: List[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Genera, promueve o valida CHANGELOG_LITE.md a partir de CHANGELOG.md."
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="Comprueba sincronización y validaciones sin modificar archivos.",
    )
    parser.add_argument(
        "--changelog",
        default="CHANGELOG.md",
        help="Ruta al archivo CHANGELOG.md fuente (por defecto: CHANGELOG.md).",
    )
    parser.add_argument(
        "--output",
        default="CHANGELOG_LITE.md",
        help="Ruta al archivo CHANGELOG_LITE.md destino (por defecto: CHANGELOG_LITE.md).",
    )
    parser.add_argument(
        "--promote-version",
        default="",
        help="Si se indica, promueve [Unreleased] a esta versión (YYYY.MM.DD.N) en CHANGELOG.md antes de generar LITE.",
    )
    parser.add_argument(
        "--release-date",
        default="",
        help="Fecha ISO YYYY-MM-DD usada al promover [Unreleased].",
    )
    parser.add_argument(
        "--build-code",
        default="",
        help="Código de compilación opcional (Build YYMMDDNN) al promover [Unreleased].",
    )
    parser.add_argument(
        "--ignore-curated",
        action="store_true",
        help="Fuerza la simplificación automática sin usar los textos curados integrados (útil en pruebas).",
    )
    parser.add_argument(
        "--sync-app",
        action="store_true",
        help="Sincroniza también AppChangelogCatalog.kt (bundledLiteHistory) y ChangelogSyncTest.kt.",
    )
    parser.add_argument(
        "--check-app",
        action="store_true",
        help="Verifica paridad de AppChangelogCatalog.kt y ChangelogSyncTest.kt con CHANGELOG.md.",
    )
    parser.add_argument(
        "--app-catalog",
        default=DEFAULT_APP_CATALOG_PATH,
        help="Ruta a AppChangelogCatalog.kt.",
    )
    parser.add_argument(
        "--changelog-test",
        default=DEFAULT_CHANGELOG_TEST_PATH,
        help="Ruta a ChangelogSyncTest.kt.",
    )
    args = parser.parse_args(argv)

    if not os.path.exists(args.changelog):
        print(f"Error: No existe el archivo fuente '{args.changelog}'.", file=sys.stderr)
        return 1

    with open(args.changelog, "r", encoding="utf-8") as f:
        changelog_text = f.read()

    if args.promote_version:
        if args.check:
            print("Error: --promote-version no se puede combinar con --check.", file=sys.stderr)
            return 1
        rel_date = args.release_date.strip() or datetime.date.today().isoformat()
        try:
            changelog_text, changed = promote_unreleased_section(
                changelog_text=changelog_text,
                version_name=args.promote_version,
                release_date=rel_date,
                build_code=args.build_code.strip(),
            )
        except ValueError as exc:
            print(f"Error al promover [Unreleased]: {exc}", file=sys.stderr)
            return 1
        if changed:
            with open(args.changelog, "w", encoding="utf-8") as f:
                f.write(changelog_text)
            print(f"Promovido [Unreleased] a [{args.promote_version.lstrip('vV')}] en {args.changelog}.")

    try:
        entries = parse_changelog_entries(changelog_text, use_curated=not args.ignore_curated)
        expected_lite = render_lite_markdown(entries)
        validate_lite_structure(expected_lite)
    except ValueError as exc:
        print(f"Error de validación en {args.changelog}: {exc}", file=sys.stderr)
        return 1

    if args.check:
        if not os.path.exists(args.output):
            print(
                f"Error: No existe '{args.output}'. Ejecuta 'python3 scripts/generate_changelog_lite.py'.",
                file=sys.stderr,
            )
            return 1
        with open(args.output, "r", encoding="utf-8") as f:
            existing_lite = f.read()
        try:
            validate_existing_lite(existing_lite, entries, expected_lite)
            if args.check_app:
                for p in (args.app_catalog, args.changelog_test):
                    if not os.path.exists(p):
                        raise ValueError(f"No existe el archivo requerido '{p}'.")
                with open(args.app_catalog, "r", encoding="utf-8") as f:
                    catalog_text = f.read()
                _, cat_diff = update_app_changelog_catalog_text(catalog_text, entries)
                if cat_diff:
                    raise ValueError(
                        f"{args.app_catalog} está desincronizado respecto a {args.changelog}. "
                        "Ejecuta 'python3 scripts/generate_changelog_lite.py --sync-app'."
                    )
                with open(args.changelog_test, "r", encoding="utf-8") as f:
                    test_text = f.read()
                _, test_diff = update_changelog_sync_test_text(test_text, entries[0].version)
                if test_diff:
                    raise ValueError(
                        f"{args.changelog_test} no espera la versión más reciente 'v{entries[0].version}'. "
                        "Ejecuta 'python3 scripts/generate_changelog_lite.py --sync-app'."
                    )
        except ValueError as exc:
            print(f"Error de sincronización en {args.output}: {exc}", file=sys.stderr)
            return 1
        extra_msg = " y catálogo/test Android" if args.check_app else ""
        print(f"OK: {args.output}{extra_msg} está sincronizado con {args.changelog} ({len(entries)} versiones).")
        return 0

    with open(args.output, "w", encoding="utf-8") as f:
        f.write(expected_lite)
    print(f"Generado {args.output} correctamente ({len(entries)} versiones).")

    if args.sync_app:
        try:
            with open(args.app_catalog, "r", encoding="utf-8") as f:
                catalog_text = f.read()
            new_catalog, cat_changed = update_app_changelog_catalog_text(catalog_text, entries)
            if cat_changed:
                with open(args.app_catalog, "w", encoding="utf-8") as f:
                    f.write(new_catalog)
                print(f"Actualizado {args.app_catalog} ({len(entries)} versiones).")
            with open(args.changelog_test, "r", encoding="utf-8") as f:
                test_text = f.read()
            new_test, test_changed = update_changelog_sync_test_text(test_text, entries[0].version)
            if test_changed:
                with open(args.changelog_test, "w", encoding="utf-8") as f:
                    f.write(new_test)
                print(f"Actualizado {args.changelog_test} (versión esperada: v{entries[0].version}).")
        except (OSError, ValueError) as exc:
            print(f"Error al sincronizar archivos Android: {exc}", file=sys.stderr)
            return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
