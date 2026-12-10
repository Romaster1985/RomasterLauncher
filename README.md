# Romaster Launcher

[![Apache License 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-blue.svg)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-Launcher-green.svg)](https://developer.android.com)

**Launcher personalizado para Android** orientado a personalización profunda: escritorio libre, widgets modulares, ensambles, reacciones animadas, cajón inteligente y packs de iconos estilo Nova/ADW.

Versión actual documentada: **1.9.239**

<p align="center">
  <img src="Screenshots/romaster-launcher-banner.png" alt="Romaster Launcher" width="420"/>
</p>

<p align="center">
  <img src="Screenshots/01-home-desktop.png" alt="Romaster Launcher — escritorio preconfigurado" width="280"/>
</p>

---

## Tabla de contenidos

- [Capturas](#capturas)
- [Escritorio](#escritorio)
- [Dock](#dock)
- [Carpetas](#carpetas)
- [Cajón de aplicaciones](#cajón-de-aplicaciones)
- [Iconos y apariencia](#iconos-y-apariencia)
- [Widgets Romaster](#widgets-romaster)
- [Widgets del sistema](#widgets-del-sistema)
- [Reacciones animadas](#reacciones-animadas)
- [Ajustes](#ajustes)
- [Copia de seguridad y persistencia](#copia-de-seguridad-y-persistencia)
- [Compilar](#compilar)
- [Notas](#notas)

---

## Capturas

| Escritorio | Cajón | Widgets Romaster |
|:---:|:---:|:---:|
| ![](Screenshots/01-home-desktop.png) | ![](Screenshots/04-app-drawer-smart-folders.png) | ![](Screenshots/09-widget-picker-romaster.png) |

| Widget modular | Ensamble | Pila de widgets |
|:---:|:---:|:---:|
| ![](Screenshots/44-modular-desktop-gradient.png) | ![](Screenshots/22-assemble-modules-picker.png) | ![](Screenshots/28-stack-widget-menu.png) |

| Editor modular | Reacciones | Fondos / Ajustes |
|:---:|:---:|:---:|
| ![](Screenshots/39-modular-editor-formula.png) | ![](Screenshots/08-reaction-launch-clock.png) | ![](Screenshots/34-empty-longpress-wallpaper-settings.png) |

> Capturas en [`Screenshots/`](Screenshots/). Íconos del editor de reacciones y menús en [`Screenshots/icons/`](Screenshots/icons/).

---

## Escritorio

<p align="center">
  <img src="Screenshots/01-home-desktop.png" width="320" alt="Escritorio principal"/>
</p>

- **Fondo de pantalla del sistema**: usa el wallpaper nativo de Android (incluye live wallpapers).
- **Multi-página** con indicador de páginas en la parte inferior.
- **Cuadrícula configurable** (ej. 5×6) desde Ajustes → Escritorio.
- **Tamaño de iconos del escritorio** (escala porcentual).
- **Separación escritorio–dock** en dp.
- **Desplazamiento del fondo (parallax)** al cambiar de página.
- **Efectos de transición entre páginas** (ver [Ajustes](#ajustes)):
  - Ninguno, Simple, Cubo, Bisagra, Swing, Rotar, Dar la vuelta, Dar la vuelta en vertical, Acordeón, Ampliar y desvanecer, Ampliar y desvanecer + traslación, Cristal.
- **Animaciones de desbloqueo** al salir de la pantalla de bloqueo (iconos y widgets con comportamientos diferenciados).
- **Long-press en espacio vacío**: acceso rápido a **Fondos de pantalla** y **Ajustes**.

<p align="center">
  <img src="Screenshots/34-empty-longpress-wallpaper-settings.png" width="280" alt="Long-press vacío"/>
  <img src="Screenshots/25-desktop-app-menu.png" width="280" alt="Menú de app en escritorio"/>
</p>

- **Cuadrícula** editable (columnas × filas), por ejemplo 5×6:

<p align="center">
  <img src="Screenshots/24-grid-columns-rows.png" width="280" alt="Diálogo de cuadrícula"/>
</p>

- **Iconos de apps** en grilla o arrastrados desde el cajón.
- Menú de icono en escritorio: **Quitar del escritorio**, **Info de la app**, **Desinstalar**.
- **Distintivos de notificaciones** (badges) sobre iconos, con estilo numérico o punto, tamaño, posición y colores personalizables.
- **Redimensionado de widgets** con handles en los bordes/esquinas:

<p align="center">
  <img src="Screenshots/29-widget-resize-handles.png" width="300" alt="Redimensionar widget"/>
</p>

### Atajo del cajón en el escritorio

Se puede colocar un **icono 1×1 del cajón de apps** en el escritorio o en el dock.

<p align="center">
  <img src="Screenshots/02-drawer-shortcut-menu.png" width="280" alt="Menú del atajo del cajón"/>
  <img src="Screenshots/03-change-icon-dialog.png" width="280" alt="Cambiar icono del cajón"/>
</p>

Menú contextual del atajo:

| Opción | Descripción |
|--------|-------------|
| **Cambiar ícono** | Galería de iconos integrados + **Cargar ícono** personalizado |
| **Animación** | Animación de toque propia del atajo (o la global) |
| **Eliminar** | Quita el atajo del escritorio/dock |

---



### Fondos de pantalla

El launcher usa el **wallpaper del sistema** (incluye estáticos y live wallpapers).

<p align="center">
  <img src="Screenshots/35-wallpaper-picker-custom.png" width="240" alt="Selector de fondos"/>
  <img src="Screenshots/37-wallpaper-live-static.png" width="240" alt="Apps estáticos y Live Wallpapers"/>
  <img src="Screenshots/38-wallpaper-crop-align.png" width="240" alt="Alineación del fondo"/>
</p>

- Acceso desde long-press en el escritorio vacío → **Fondos de pantalla**.
- Integración con el selector nativo: galería, **Apps estáticos**, **Live Wallpapers**.
- Ajuste de encuadre: **Left / Center / Right / Stretch**.

## Dock

- Activar / desactivar dock.
- Tamaño de iconos del dock (independiente del escritorio).
- Separación entre iconos.
- **Borde cristal** opcional (efecto glass).
- Soporta apps, atajo del cajón y accesos habituales.

---

## Carpetas

<p align="center">
  <img src="Screenshots/05-folder-pages-mode.png" width="320" alt="Carpeta en modo páginas"/>
</p>

- **Modo de carpetas**: por páginas (estilo dock, con swipe horizontal y puntos de página) u otros modos configurables.
- **Cuadrícula de carpetas** (ej. 4×4).
- Apertura con animación; badges de no leídos se reflejan en la carpeta.
- Edición de contenido arrastrando apps dentro/fuera.

---

## Cajón de aplicaciones

<p align="center">
  <img src="Screenshots/04-app-drawer-smart-folders.png" width="320" alt="Cajón con Smart Folders"/>
</p>

- **Búsqueda en tiempo real** (“Buscar aplicaciones…”).
- **Smart Folders**: grupos automáticos por categoría (Social, Entertainment, Games, Finance, Shopping, Productivity, Travel, Tools, Photography, Communication, etc.).
- **Agrupar en orden alfabético** (secciones A, B, C… y #).
- **Tamaño de iconos del cajón** configurable.
- **Grupos del cajón**: carpetas y pestañas personalizadas.
- **Aplicaciones ocultas**: ocultar apps del listado sin desinstalarlas.
- **Apertura del cajón**: por **Ícono** (atajo en escritorio/dock) o por **Deslizar**.

<p align="center">
  <img src="Screenshots/23-drawer-open-mode.png" width="280" alt="Apertura del cajón"/>
</p>

- Long-press sobre una app en el cajón:

<p align="center">
  <img src="Screenshots/33-drawer-app-context-menu.png" width="300" alt="Menú de app en el cajón"/>
</p>

| Opción | Descripción |
|--------|-------------|
| <img src="Screenshots/icons/icon_add_to_folder_sq.png" width="40"/> **Agregar a carpeta** | Mueve o agrupa la app en una carpeta |
| **Ocultar** | La saca del cajón (apps ocultas) |
| **Info de la app** | Ficha del sistema |
| **Desinstalar** | Desinstalación estándar |

---

## Iconos y apariencia

### Packs de iconos

<p align="center">
  <img src="Screenshots/20-icon-packs.png" width="300" alt="Selector de packs de iconos"/>
</p>

- Compatible con la convención **Nova / ADW** (`appfilter.xml`, themes).
- Lista de packs instalados + “Iconos por defecto”.
- Al no haber mapeo para una app, se usa el icono del sistema.

### Animaciones de iconos

<p align="center">
  <img src="Screenshots/18-icon-animations.png" width="300" alt="Animaciones de iconos"/>
</p>

Al tocar un icono:

| Estilo | Efecto |
|--------|--------|
| Sin animación | Sin feedback de escala |
| Toque con rebote | Hundimiento + rebote suave hacia el usuario |
| Zoom hacia nosotros | Acercamiento |
| Aplastado elástico | Compresión elástica |
| Giro y desvanecer | Rotación + fade |

### Distintivos de no leídos

<p align="center">
  <img src="Screenshots/19-notification-badges.png" width="300" alt="Ajustes de badges"/>
</p>

- Activar / desactivar.
- Estilo: punto de color o **número**.
- Tamaño: grande / mediano / pequeño.
- Posición en las 4 esquinas del icono.
- Colores de relleno, texto y contorno.
- Curvatura de esquina y contorno opcional.
- Requiere permiso de acceso a notificaciones.

---

## Widgets Romaster

El cajón de widgets incluye una sección propia **Romaster Widgets**:

<p align="center">
  <img src="Screenshots/09-widget-picker-romaster.png" width="320" alt="Romaster Widgets en el picker"/>
</p>

### Pila de Widgets (Widget Stack)

Contenedor multi-página de widgets del sistema (tamaño típico 4×2 o el que se redimensione).

<p align="center">
  <img src="Screenshots/28-stack-widget-menu.png" width="280" alt="Menú de la pila"/>
  <img src="Screenshots/30-stack-manage-widgets.png" width="280" alt="Administrar widgets de la pila"/>
</p>

Menú contextual de la pila:

| Opción | Descripción |
|--------|-------------|
| Redimensionar | Cambia el tamaño en celdas / área libre |
| Modo de ubicación | Grilla o libre |
| **Administrar Widgets** | Agregar/quitar miembros con preview y checkbox |
| **Reintentar / actualizar** | Rebind del widget visible |
| **Orden de Pila** | Reordenar miembros con handle de arrastre |
| **Animación** | Transición al cambiar de página de la pila |
| Quitar este widget | Saca solo el miembro actual |
| Traer al frente / Mover al fondo | Z-order |
| Icons Layer | Por encima o detrás de los iconos |
| **Swipe: Vertical / Horizontal** | Dirección del gesto |
| Quitar pila | Elimina el contenedor completo |

<p align="center">
  <img src="Screenshots/31-stack-order-dialog.png" width="280" alt="Orden de pila"/>
  <img src="Screenshots/32-stack-animation.png" width="280" alt="Animación de la pila"/>
</p>

- Al **Administrar Widgets**, el orden previo se **conserva**; los nuevos se **añaden al final**. Solo se reordena el conjunto si se destildan miembros ya ordenados.
- Animaciones de pila: Ninguno, Simple, Cubo, Cubo (Interior), Bisagra, Swing, Rotar, Dar la vuelta (+ invertido), Acordeón, Ampliar y desvanecer, Ampliar y desvanecer + traslación, Cristal.
- Binds con cola de permisos del sistema y placeholders para no perder slots.

### Imágenes & GIF’s animados

<p align="center">
  <img src="Screenshots/21-gif-widget-menu.png" width="300" alt="Menú de widget IMG/GIF"/>
</p>

- Widget de imagen o GIF animado (tamaños típicos 2×2).
- **Cargar imagen / GIF** desde el almacenamiento.
- **Aspect Mode**: fill, fit, stretch, crop.
- **Reacciones** animadas (tap, swipe, etc.).
- **Ensamblar módulos**: puede formar parte de un ensamble junto a widgets modulares.
- Redimensionar, modo de ubicación (grilla / libre), capas y z-order.

### Reloj Romaster

- Reloj/fecha propio del launcher (por defecto ~5×2).
- Estilo futurista; también admite reacciones.

### Widget modular

<img src="Screenshots/icons/ic_modular_widget_sq.png" width="72" alt="Widget modular"/>

Widget de texto dinámico con fórmulas, tipografía y colores avanzados (tamaño por defecto **4×2**).

<p align="center">
  <img src="Screenshots/44-modular-desktop-gradient.png" width="280" alt="Modular en escritorio"/>
  <img src="Screenshots/43-modular-desktop-resize.png" width="280" alt="Redimensionar modular"/>
</p>

#### Editor de módulo

<p align="center">
  <img src="Screenshots/39-modular-editor-formula.png" width="260" alt="Fórmula y alineación"/>
  <img src="Screenshots/42-modular-gradient-controls.png" width="260" alt="Controles de fundido"/>
</p>

| Control | Descripción |
|---------|-------------|
| **Fórmula** | Texto con tokens tipo `$df(hh:mm:ss)$`, `$df(EEEE)$`, `$df(dd/MMM/yyyy)$`, etc. Se evalúan en vivo |
| **Fuente** | Fuente de sistema o TTF/OTF personalizada |
| **Tamaño de texto** | Slider (incluye valores grandes; puede desbordar a propósito) |
| **Alineación** | Grilla **3×3** (9 puntos: esquina, centro, lados) |
| **Colores** | **Simple** (un color) o **Fundido** (gradiente C1→C2) |
| **C1 / C2** | Selectores HSB (Hue / Saturation / Brightness) |
| **Orientación de fundido** | Horizontal o Vertical |
| **Fuerza de Fundido** | 0% (colores separados) → 100% (fundido completo) |
| **Centro de fundido** | 0–100% (punto donde cambia C1↔C2; por defecto 50%) |

<p align="center">
  <img src="Screenshots/40-modular-color-c1.png" width="240" alt="Color C1"/>
  <img src="Screenshots/41-modular-color-c2.png" width="240" alt="Color C2"/>
  <img src="Screenshots/45-modular-editor-align-bottom.png" width="240" alt="Alineación inferior"/>
</p>

- Preview del editor **fijo** (no se scrollea con los controles) y a escala 1:1 con el tamaño real del widget.
- Render optimizado (bitmap / layout estático) para minimizar parpadeos al actualizar otros widgets o la UI del sistema.

### Widgets ensamblados (módulos)

<p align="center">
  <img src="Screenshots/06-assembled-widget-menu.png" width="300" alt="Menú de widget ensamblado"/>
</p>

Varios módulos (texto modular + IMG/GIF) se unen en **un solo widget**.

<p align="center">
  <img src="Screenshots/22-assemble-modules-picker.png" width="300" alt="Diálogo Ensamblar módulos"/>
</p>

Flujo **Ensamblar módulos**:

1. Long-press en un módulo suelto → **Ensamblar módulos**.
2. Diálogo con **miniaturas + checkbox** de cada módulo en el escritorio.
3. **Guardar** → nombre del ensamble → se genera preview del conjunto.
4. Queda disponible en el cajón de widgets (Romaster) y se puede reutilizar.

| Acción | Descripción |
|--------|-------------|
| <img src="Screenshots/icons/icon_assemble_module_sq.png" width="40"/> **Ensamblar módulos** | Selector con previews + checkboxes → nombre → guardado |
| <img src="Screenshots/icons/icon_disassemble_module_sq.png" width="40"/> **Desensamblar** | Vuelve a piezas sueltas manteniendo posiciones relativas |
| **Reacciones** | Reacciones del **conjunto** (anulan las de los hijos) |
| Redimensionar | Escala desde el **centro** del conjunto |
| Modo de ubicación | Grilla o libre |
| Traer al frente / Mover al fondo | Z-order del grupo |
| Icons Layer | Capas respecto a los iconos |
| Quitar | Quita la instancia del escritorio (no borra la plantilla) |

#### Persistencia RWidgets

Los ensambles se guardan en almacenamiento del usuario, típicamente:

`Documents/Romaster Launcher/RWidgets/`

<p align="center">
  <img src="Screenshots/26-rwidgets-folder.png" width="280" alt="Carpeta RWidgets"/>
  <img src="Screenshots/27-assembly-folder-contents.png" width="280" alt="Contenido de un ensamble"/>
</p>

Cada ensamble es una carpeta con:

| Archivo / carpeta | Uso |
|-------------------|-----|
| `config.json` | Definición del ensamble y miembros |
| `preview.png` | Miniatura para el cajón de widgets |
| `media/` | PNG/GIF embebidos |
| `fonts/` | Fuentes usadas por módulos de texto |
| `index.json` (raíz) | Índice de ensambles disponibles |

- Los assets del template son **inmutables** al desensamblar o borrar módulos sueltos del escritorio.
- Solo se eliminan al borrar el ensamble desde el cajón de widgets.
- El cajón lee desde esta carpeta (no solo desde caché interna), de modo que un backup de `RWidgets` puede recuperar los widgets creados incluso tras un restablecimiento del launcher.
- Drag & drop desde el cajón en modo libre; exportación incluida en el backup del launcher.

---

## Widgets del sistema

<p align="center">
  <img src="Screenshots/10-widget-picker-apps.png" width="280" alt="Lista de apps con widgets"/>
  <img src="Screenshots/11-widget-picker-expanded.png" width="280" alt="Widgets expandidos de una app"/>
</p>

- Listado por aplicación, expandible, con preview y tamaño en celdas.
- Búsqueda de widgets.
- Convivencia con widgets Romaster y pilas en la misma página.
- Menú: redimensionar, modo de ubicación, **Reintentar / actualizar**, traer al frente, fondo, icons layer, quitar.
- Host de widgets con rebind silencioso y recuperación ante fallos de bind.

---

## Reacciones animadas

Sistema visual de **recetas por nodos** aplicable a widgets **IMG/GIF**, **modular**, **reloj** y **ensambles**.

<p align="center">
  <img src="Screenshots/07-reactions-editor-list.png" width="260" alt="Lista de animaciones"/>
  <img src="Screenshots/08-reaction-launch-clock.png" width="260" alt="Cadena Launch Clock"/>
</p>

Acceso: menú contextual del widget → **Reacciones**.

Barra inferior del editor:

| | Sección | Rol |
|---|---------|-----|
| <img src="Screenshots/icons/animator_trigger_bt_sq.png" width="52"/> | **Trigger** | Qué dispara la cadena |
| <img src="Screenshots/icons/animator_connect_bt_sq.png" width="52"/> | **Connect** | Cómo se enlazan los nodos (AND / OR / DO) |
| <img src="Screenshots/icons/animator_globals_bt_sq.png" width="52"/> | **Globals** | Variables booleanas compartidas |
| <img src="Screenshots/icons/animator_anims_bt_sq.png" width="52"/> | **Anims** | Transformaciones visuales |
| <img src="Screenshots/icons/animator_actions_bt_sq.png" width="52"/> | **Actions** | Abrir apps / shortcuts |

### <img src="Screenshots/icons/animator_trigger_bt_sq.png" width="28" align="absmiddle" alt=""/> Triggers

<p align="center">
  <img src="Screenshots/46-reaction-triggers.png" width="300" alt="Tipos de trigger"/>
</p>

| Icono | Trigger |
|-------|---------|
| <img src="Screenshots/icons/animator_trigger_tap_sq.png" width="44"/> | **Tap** / **Double tap** |
| <img src="Screenshots/icons/animator_trigger_swipe_up_sq.png" width="44"/> | **Swipe up** |
| <img src="Screenshots/icons/animator_trigger_swipe_down_sq.png" width="44"/> | **Swipe down** |
| <img src="Screenshots/icons/animator_trigger_swipe_left_sq.png" width="44"/> | **Swipe left** |
| <img src="Screenshots/icons/animator_trigger_swipe_right_sq.png" width="44"/> | **Swipe right** |
| <img src="Screenshots/icons/animator_trigger_global_sq.png" width="44"/> | **Trigger Global bool** |

### <img src="Screenshots/icons/animator_connect_bt_sq.png" width="28" align="absmiddle" alt=""/> Conexiones (Connect)

<p align="center">
  <img src="Screenshots/icons/animator_connect_do_sq.png" width="72" alt="DO"/>
  &nbsp;
  <img src="Screenshots/icons/animator_connect_and_sq.png" width="72" alt="AND"/>
  &nbsp;
  <img src="Screenshots/icons/animator_connect_or_sq.png" width="72" alt="OR"/>
</p>

<p align="center">
  <img src="Screenshots/47-reaction-connect.png" width="280" alt="Conexión AND OR DO"/>
</p>

- **DO** — ejecuta el siguiente nodo al cumplirse el anterior  
- **AND** / **OR** — combinan condiciones o ramas  

### <img src="Screenshots/icons/animator_globals_bt_sq.png" width="28" align="absmiddle" alt=""/> Globals

<p align="center">
  <img src="Screenshots/48-reaction-globals-menu.png" width="240" alt="Menú Globals"/>
  <img src="Screenshots/49-reaction-conditions.png" width="240" alt="Condiciones"/>
</p>

| Icono | Función |
|-------|---------|
| <img src="Screenshots/icons/animator_globals_assign_sq.png" width="44"/> | **NEW Global bool** / **G Assign** — crear y asignar `true`/`false` |
| <img src="Screenshots/icons/animator_global_switch_sq.png" width="44"/> | **G Switch** — alternar el valor de una variable |
| <img src="Screenshots/icons/animator_globals_conditions_sq.png" width="44"/> | **Condición** — `global == / !=`, siempre true, página == / >= N, batería >= N% |

<p align="center">
  <img src="Screenshots/50-reaction-new-global.png" width="220"/>
  <img src="Screenshots/53-reaction-gswitch.png" width="220"/>
  <img src="Screenshots/54-reaction-gassign.png" width="220"/>
</p>

Las globals permiten coordinar varios widgets (por ejemplo un toque en un GIF que mueva un modular).

### <img src="Screenshots/icons/animator_anims_bt_sq.png" width="28" align="absmiddle" alt=""/> Animaciones (Anims)

<p align="center">
  <img src="Screenshots/55-reaction-anims-menu.png" width="280" alt="Menú de animaciones"/>
</p>

| Icono | Animación | Parámetros típicos |
|-------|-----------|--------------------|
| <img src="Screenshots/icons/animator_anims_translate_sq.png" width="44"/> | **Translate X / Y** | Desplazamiento en px, velocidad px/s |
| <img src="Screenshots/icons/animator_anims_rotate_sq.png" width="44"/> | **Rotate** | Ángulo, velocidad |
| <img src="Screenshots/icons/animator_anims_zoom_sq.png" width="44"/> | **Scale / Zoom** | Factor (ej. ×0.8), velocidad |
| <img src="Screenshots/icons/animator_anims_fade_sq.png" width="44"/> | **Fade (Alpha)** | Opacidad |
| <img src="Screenshots/icons/animator_anims_hue_roll_sq.png" width="44"/> | **Hue roll** | Desplazamiento de tono |
| <img src="Screenshots/icons/animator_anims_reset_transform_sq.png" width="44"/> | **Reset transform** | Vuelve al estado base |

<p align="center">
  <img src="Screenshots/56-reaction-translate-x.png" width="240"/>
  <img src="Screenshots/57-reaction-velocity.png" width="240"/>
</p>

Las transformaciones se **persisten** para no perderse al cambiar de página o redibujar el escritorio.

### <img src="Screenshots/icons/animator_actions_bt_sq.png" width="28" align="absmiddle" alt=""/> Acciones (Actions)

<p align="center">
  <img src="Screenshots/58-reaction-actions.png" width="280" alt="Acciones"/>
</p>

| Icono | Acción |
|-------|--------|
| <img src="Screenshots/icons/animator_action_app_open_sq.png" width="44"/> | **Open app** — abre una aplicación |
| <img src="Screenshots/icons/animator_action_app_action_sq.png" width="44"/> | **Launch action (shortcut)** — atajo / acción del sistema |

### Ejemplo: Launch Clock

1. <img src="Screenshots/icons/animator_trigger_tap_sq.png" width="40"/> **Touch Trigger → Tap**  
2. <img src="Screenshots/icons/animator_anims_zoom_sq.png" width="40"/> **Scale** ×0.8  
3. <img src="Screenshots/icons/animator_anims_reset_transform_sq.png" width="40"/> **Reset transform**  
4. <img src="Screenshots/icons/animator_action_app_open_sq.png" width="40"/> **Open app** (Reloj)

En un **ensamble**, la reacción actúa sobre el **host completo**; los módulos hijos no consumen el toque por separado.

---

## Ajustes

<p align="center">
  <img src="Screenshots/12-settings-desktop.png" width="260" alt="Ajustes escritorio"/>
  <img src="Screenshots/17-page-transitions.png" width="260" alt="Efectos de desplazamiento"/>
</p>

### Escritorio

- Cuadrícula  
- Tamaño de iconos del escritorio  
- Separación escritorio–dock  
- Desplazamiento del fondo  
- Efecto de desplazamiento (transiciones de página)  
- Animaciones de desbloqueo  

#

### Fondos de pantalla

El launcher usa el **wallpaper del sistema** (incluye estáticos y live wallpapers).

<p align="center">
  <img src="Screenshots/35-wallpaper-picker-custom.png" width="240" alt="Selector de fondos"/>
  <img src="Screenshots/37-wallpaper-live-static.png" width="240" alt="Apps estáticos y Live Wallpapers"/>
  <img src="Screenshots/38-wallpaper-crop-align.png" width="240" alt="Alineación del fondo"/>
</p>

- Acceso desde long-press en el escritorio vacío → **Fondos de pantalla**.
- Integración con el selector nativo: galería, **Apps estáticos**, **Live Wallpapers**.
- Ajuste de encuadre: **Left / Center / Right / Stretch**.

## Dock

- Mostrar dock  
- Tamaño / separación de iconos  
- Borde cristal  

### Carpetas

- Modo de carpetas  
- Cuadrícula de carpetas  

### Cajón de aplicaciones

- Tamaño de iconos  
- Agrupar en orden alfabético  
- Smart Folders  
- Grupos del cajón  
- Aplicaciones ocultas  
- Apertura del cajón  

### Apariencia

- Pack de iconos  
- Animaciones de iconos  
- Distintivos de no leídos  

### Sistema

- Launcher predeterminado (abre ajustes del sistema)  
- **Copia de seguridad** (carpeta y nombre)  
- **Restaurar copia** (JSON o ZIP)  
- **Reiniciar Launcher**  
- **Restablecer de fábrica** (layout, packs, grupos y preferencias)  
- Acerca de  

---

## Copia de seguridad y persistencia

- Backup/restore del layout, preferencias y datos asociados.
- **Widgets ensamblados**: ver estructura real en [Persistencia RWidgets](#persistencia-rwidgets) (`config.json`, `preview.png`, `media/`, `fonts/`).
- Fuentes de widgets modulares incluidas en el flujo de backup.
- Al desensamblar, los assets del template **no se borran**; al quitar módulos sueltos solo se eliminan copias de escritorio, nunca la plantilla del cajón.

---

## Compilar

### Requisitos

- Android Studio / JDK 17+  
- Android SDK según `app/build.gradle.kts`

### Debug

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/`.

### Notas de desarrollo

- Paquete principal de UI: `com.romaster.launcher.ui` (`HomeActivity`, editores, picker).
- Datos: `HomeLayoutRepository`, `AssembledModuleStore`, `BackupManager`.
- Fórmulas: `FormulaEngine`.
- Reacciones: motor + editor en flujo propio del proyecto.

---

## Notas

- Proyecto en desarrollo activo; la numeración **1.9.x** refleja iteraciones frecuentes de widgets modulares, ensambles, pilas y reacciones.
- Idioma de la interfaz: **español** (con algunos términos técnicos en inglés en el editor de reacciones).
- Inspiración de UX: launchers tipo Nova (packs, dock, cajón) con un enfoque propio en **widgets composables y reacciones**.

---

<p align="center">
  <b>Romaster Launcher</b> — personalizá el inicio a tu manera.
</p>

---

## 📄 Licencia

[![Apache License 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

Copyright 2025–2026 Román Ignacio Romero (Romaster)

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.

### Desarrollador

**Román Ignacio Romero (Romaster)** 🇦🇷  
GitHub: [Romaster1985](https://github.com/Romaster1985)

- 💙 [Patreon — Romaster Android Tuning](https://www.patreon.com/romasterdroidtuning)
- ☕ [Buy me a coffee](https://buymeacoffee.com/romaster)

⭐ Si te gusta el proyecto, ¡dale una estrella en GitHub!
