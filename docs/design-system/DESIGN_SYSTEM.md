# Guía de Estilo — Ink Design System

Sistema de diseño autocontenido y portable basado en la estética monocromática editorial de **InkLauncher / inkOS**. Está pensado para copiarse directamente a cualquier otro repositorio y obtener exactamente la misma identidad visual sin dependencias del código interno del launcher.

---

## 1. Archivos portables a copiar en otro repositorio

### A. Código Jetpack Compose (Android)
Copia la carpeta completa (0 dependencias de `Prefs`, `ViewModel` o `R.*`):

- `app/src/main/java/com/github/gezimos/inkos/designsystem/InkTokens.kt`
- `app/src/main/java/com/github/gezimos/inkos/designsystem/InkTheme.kt`
- `app/src/main/java/com/github/gezimos/inkos/designsystem/InkComponents.kt`
- `app/src/main/java/com/github/gezimos/inkos/designsystem/InkOverlays.kt`
- `app/src/main/java/com/github/gezimos/inkos/designsystem/InkStyleGuidePreview.kt` *(opcional, para previsualizar todos los componentes)*

*(Al pegar en otro proyecto, solo cambia la línea `package ...` de esos 5 archivos al paquete de tu nueva app.)*

### B. Tipografías opcionales (`app/src/main/res/font/`)
Copia las fuentes `.ttf` que quieras reutilizar en tu nueva aplicación:

- **Sans geométrica / moderna:** `publicsans.ttf`, `spacegrotesk.ttf`, `manropemedium.ttf`, `zalandosansexpandedregular.ttf`, `plusjakartasansaitalic.ttf`
- **Editorial / Serif:** `merriweather.ttf`, `vollkorn.ttf`
- **Monoespaciada / técnica:** `iosevka.ttf`, `dejavusansmono.ttf`
- **Carácter / manuscrita:** `shortstack.ttf`, `hoog.ttf`

### C. Esta guía
- `docs/design-system/DESIGN_SYSTEM.md` — inclúyela en el nuevo repositorio como referencia visual para el equipo o cualquier asistente de desarrollo.

---

## 2. Uso rápido en una nueva app Android (Jetpack Compose)

```kotlin
val appFont = FontFamily(Font(R.font.publicsans)) // o FontFamily.Default

InkDesignTheme(
    darkTheme = isSystemInDarkTheme(),
    fontFamily = appFont,
    shapeStyle = InkShapeStyle.ROUNDED // PILL, ROUNDED o SQUARE
) {
    InkScreenScaffold(
        topBar = {
            InkPageHeader(title = "Inicio", onBackClick = { /* ... */ })
        }
    ) { contentModifier ->
        Column(modifier = contentModifier) {
            InkSectionHeader(title = "General")
            InkSwitchRow(
                title = "Alto contraste",
                subtitle = "Optimizado para lectura clara",
                checked = enabled,
                onCheckedChange = { enabled = it }
            )
            InkPrimaryButton(
                text = "Guardar",
                onClick = { /* ... */ },
                modifier = Modifier.padding(horizontal = InkTheme.spacing.screenHorizontal)
            )
        }
    }
}
```

> `InkDesignTheme` configura automáticamente tanto `InkTheme.*` como `MaterialTheme.colorScheme`, `MaterialTheme.typography` y `MaterialTheme.shapes`, por lo que los componentes estándar de Material 3 también heredan el mismo estilo monocromático.

---

## 3. Reglas visuales y tokens

### Filosofía estética (E-Ink Editorial)
- **Sistema bicromático puro (`ink` sobre `paper`):**
  - Modo claro: tinta `#000000` sobre papel `#FFFFFF` (error `#B00020`).
  - Modo oscuro: tinta `#FFFFFF` sobre papel `#000000` (error `#CF6679`).
- **Prohibido:** tarjetas grises genéricas, sombras de elevación (`shadowElevation`), degradados decorativos o colores pastel sin propósito.
- **Jerarquía mediante 4 recursos puros:**
  1. **Tipografía:** encabezados en **MAYÚSCULAS** con `letterSpacing` (`0.8–1.0sp`) y contraste de peso (`Bold`/`ExtraBold` frente a `Normal`).
  2. **Trazos de tinta:** líneas finas (`0.75dp`), bordes estándar (`1dp`), bordes fuertes (`1.5dp`), barras de acento lateral (`2dp`) y el **separador discontinuo característico** (`4dp` trazo / `4dp` hueco).
  3. **Inversión de alto contraste:** estados activos, enfocados, botones primarios, chips seleccionados e insignias (p. ej. `HOY`) invierten el color a texto `paper` sobre fondo sólido `ink`.
  4. **Niveles de opacidad de tinta:**
     - `1.00` — texto principal, iconos activos, bordes fuertes
     - `0.78` — texto secundario y etiquetas
     - `0.58` — metadatos, horas, subtítulos suaves y placeholders
     - `0.45` — bordes medios de tarjetas/chips inactivos
     - `0.40` — elementos deshabilitados
     - `0.24` — líneas divisorias sutiles (*hairline*)

### Escala responsiva (`InkScaleMode`)
Se adapta automáticamente al ancho de pantalla (`screenWidthDp`):
- `< 250dp`: `0.65x` (Tiny)
- `< 300dp`: `0.75x` (Small)
- `< 360dp`: `0.85x` (Medium)
- `< 400dp`: `0.92x` (Normal)
- `< 600dp`: `1.00x` (Big)
- `< 800dp`: `1.08x` (Large)
- `>= 800dp`: `1.16x` (Extra Large)

### Espaciado y accesibilidad
- Cuadrícula base de **8dp** (`4 / 8 / 12 / 16 / 24 / 32 dp`, escalados con `screenScale`).
- Margen lateral estándar de pantalla: **`24dp`** (escalado).
- Ancho máximo de contenido en pantallas grandes/tablets: **`640dp`** centrado.
- Tamaño mínimo táctil obligatorio en cualquier control interactivo: **`48dp × 48dp`**.
- Respeto estricto de `WindowInsets.safeDrawing` (barra de estado, cámara y barra de navegación).

### Geometría (`InkShapeStyle`)
- `ROUNDED` (por defecto): contenedores `12dp`, botones/inputs `8–10dp`, insignias `4dp`.
- `PILL`: cápsulas completamente redondeadas (`50dp` / `CircleShape`).
- `SQUARE`: esquinas rectas editoriales (`0dp`).

---

## 4. Catálogo de componentes incluidos

| Componente | Uso principal |
|---|---|
| `InkScreenScaffold` | Contenedor de pantalla *edge-to-edge* con fondo `paper` e insets seguros |
| `InkPageHeader` | Barra superior con flecha atrás, título en MAYÚSCULAS y acciones a la derecha |
| `InkSectionHeader` | Encabezado `• SECCIÓN - - - - -` con línea discontinua |
| `InkDashedDivider` / `InkHairlineDivider` | Separadores discontinuo y sólido fino/fuerte |
| `InkCard` | Contenedor con borde de tinta (`1dp` o `1.5dp`) o modo invertido |
| `InkToggleSwitch` | Interruptor característico minimalista (`○━━` / `━━●`) |
| `InkListRow` / `InkSwitchRow` / `InkSelectRow` | Filas de listado/ajustes con `48dp` mínimo, subtítulo y foco invertido |
| `InkPrimaryButton` / `InkOutlinedButton` / `InkIconButton` | Botones primarios invertidos, secundarios con borde y botones de icono |
| `InkBadge` / `InkFilterChip` | Insignias compactas invertidas y chips seleccionables |
| `InkSearchBar` | Campo de búsqueda con borde fuerte de tinta e icono de limpieza |
| `InkEmptyState` | Estado vacío centrado monocromático con acción opcional |
| `InkBottomActionBar` | Barra inferior con separador superior y padding de barra de navegación |
| `InkDialog` / `InkBottomSheetFrame` | Diálogos y hojas inferiores enmarcados en tinta sin sombras |
| `InkPageDots` | Indicador de páginas (punto sólido activo, aro delineado inactivo) |

---

## 5. Equivalencia rápida de tokens (si replicases el estilo en Web/CSS)

```css
:root {
  --ink: #000000;
  --paper: #FFFFFF;
  --ink-secondary: rgba(0, 0, 0, 0.78);
  --ink-muted: rgba(0, 0, 0, 0.58);
  --ink-disabled: rgba(0, 0, 0, 0.40);
  --ink-border: rgba(0, 0, 0, 0.45);
  --ink-hairline: rgba(0, 0, 0, 0.24);
  --ink-error: #B00020;
  --radius-card: 12px;
  --radius-control: 8px;
  --radius-badge: 4px;
  --stroke-default: 1px;
  --stroke-strong: 1.5px;
  --page-padding-x: 24px;
}

@media (prefers-color-scheme: dark) {
  :root {
    --ink: #FFFFFF;
    --paper: #000000;
    --ink-secondary: rgba(255, 255, 255, 0.78);
    --ink-muted: rgba(255, 255, 255, 0.58);
    --ink-disabled: rgba(255, 255, 255, 0.40);
    --ink-border: rgba(255, 255, 255, 0.45);
    --ink-hairline: rgba(255, 255, 255, 0.24);
    --ink-error: #CF6679;
  }
}
```
