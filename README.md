# Romaster Launcher

[![Apache License 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-blue.svg)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-Launcher-green.svg)](https://developer.android.com)

**Launcher personalizado para Android** orientado a personalización profunda: escritorio libre, widgets modulares, ensambles, reacciones animadas, globals compartidos con [Romaster LiveWall Engine](https://github.com/Romaster1985/Romaster-Live-Wallpaper-Engine), cajón inteligente y packs de iconos estilo Nova/ADW.

Versión actual documentada: **1.9.279**

<p align="center">
  <img src="Screenshots/romaster-launcher-banner.png" alt="Romaster Launcher" width="420"/>
</p>

<p align="center">
  <img src="Screenshots/01-home-desktop.png" alt="Romaster Launcher — escritorio preconfigurado" width="280"/>
</p>

> English version: [README-EN.md](README-EN.md)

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
- [Globals compartidos (Launcher ↔ LiveWall)](#globals-compartidos-launcher--livewall)
- [Ajustes](#ajustes)
- [Copia de seguridad y persistencia](#copia-de-seguridad-y-persistencia)
- [Compilar](#compilar)
- [Notas](#notas)
- [Licencia](#-licencia)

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

| Globals compartidos | Fórmula de portada | Toggle LiveWall |
|:---:|:---:|:---:|
| ![](Screenshots/release/20270101_145534.jpg) | ![](Screenshots/release/20270101_165740.jpg) | ![](Screenshots/release/20270101_143100.jpg) |

> Capturas en [`Screenshots/`](Screenshots/). Íconos del editor de reacciones y menús en [`Screenshots/icons/`](Screenshots/icons/). Capturas de release en [`Screenshots/release/`](Screenshots/release/).

---

## Escritorio

<p align="center">
  <img src="Screenshots/01-home-desktop.png" width="320" alt="Escritorio principal"/>
</p>

- **Fondo de pantalla del sistema**: wallpaper nativo de Android (incluye live wallpapers).
- **Multi-página** con indicador inferior.
- **Cuadrícula configurable** (ej. 5×6) desde Ajustes → Escritorio.
- **Tamaño de iconos del escritorio** (escala porcentual).
- **Separación escritorio–dock** en dp.
- **Parallax del fondo** al cambiar de página.
- **Efectos de transición**: Ninguno, Simple, Cubo, Bisagra, Swing, Rotar, Dar la vuelta, Dar la vuelta en vertical, Acordeón, Ampliar y desvanecer, Ampliar y desvanecer + traslación, Cristal.
- **Animaciones de desbloqueo** (iconos y widgets diferenciados).
- **Long-press en vacío**: Fondos de pantalla y Ajustes.
- Iconos en grilla o desde el cajón; menú: Quitar, Info, Desinstalar.
- **Badges** de notificaciones (número o punto, posición y colores).
- **Redimensionado de widgets** con handles.
- Render con **reuso de vistas** (menos parpadeo de widgets e icon packs).

### Atajo del cajón

Icono **1×1** en escritorio o dock. Menú: Cambiar ícono, Animación, Eliminar.

### Fondos de pantalla

Wallpaper del sistema (estáticos y live). Encuadre: Left / Center / Right / Stretch.

---

## Dock

- Activar / desactivar; tamaño y separación independientes.
- **Borde cristal** opcional.
- Apps, atajo del cajón y accesos habituales.

---

## Carpetas

- Modo por **páginas** (swipe + puntos) u otros modos.
- Cuadrícula configurable (ej. 4×4); badges; arrastrar apps dentro/fuera.

---

## Cajón de aplicaciones

- Búsqueda en tiempo real; **Smart Folders**; orden alfabético.
- Tamaño de iconos, grupos, **apps ocultas**; apertura por ícono o deslizar.
- Long-press: Agregar a carpeta, Ocultar, Info, Desinstalar.
- Actualización puntual al instalar/desinstalar (sin iconos fantasma en el escritorio).

---

## Iconos y apariencia

### Packs de iconos

Compatible **Nova / ADW** (`appfilter.xml`). Packs instalados + iconos por defecto.

### Animaciones de iconos

| Estilo | Efecto |
|--------|--------|
| Sin animación | Sin feedback |
| Toque con rebote | Hundimiento + rebote suave |
| Zoom hacia nosotros | Acercamiento |
| Aplastado elástico | Compresión elástica |
| Giro y desvanecer | Rotación + fade |

### Distintivos de no leídos

Punto o número; tamaño; 4 esquinas; colores. Requiere acceso a notificaciones.

---

## Widgets Romaster

Sección **Romaster Widgets** en el cajón.

<p align="center">
  <img src="Screenshots/09-widget-picker-romaster.png" width="320" alt="Romaster Widgets"/>
</p>

### Pila de Widgets (Widget Stack)

Contenedor multi-página (típico 4×2).

- **Administrar Widgets**: el orden previo se conserva; los nuevos van al final.
- Orden de pila, swipe V/H, animaciones, **Reintentar / actualizar**.
- Convivencia con widgets Romaster y del sistema.

### Imágenes y GIFs animados

- Cargar PNG/GIF; Aspect Mode: fill, fit, stretch, crop.
- **Cargar desde Fórmula** (portada y media).
- Reacciones, ensamble, redimensionar, grilla/libre, z-order.

#### Cargar desde fórmula (portada de música)

Long-press → **Cargar desde Fórmula**:

| Fórmula | Uso |
|---------|-----|
| `$mi(cover)$` | Carátula del tema en reproducción |
| `$mi(title)$` / `$mi(artist)$` | Metadatos del reproductor |
| `$mi(playing)$` | `1` si reproduce, `0` si no |

Requiere **acceso a notificaciones**. Actualiza al cambiar de tema (no en cada tick de progreso).

<p align="center">
  <img src="Screenshots/release/20270101_165740.jpg" width="480" alt="Cargar desde fórmula y ensamblar"/>
</p>

Al **ensamblar** portada + marco u otros módulos, la fórmula **sigue activa**. Para editar miembros: **desensamblar** primero.

### Reloj Romaster

Reloj/fecha del launcher (~5×2). Admite reacciones.

### Widget modular

<img src="Screenshots/icons/ic_modular_widget_sq.png" width="72" alt="Widget modular"/>

Texto dinámico con fórmulas (por defecto **4×2**).

| Control | Descripción |
|---------|-------------|
| **Fórmula** | `$df(hh:mm)$`, `$df(EEEE)$`, `$df(dd/MMM/yyyy)$`, etc. |
| **Fuente** | Sistema o TTF/OTF |
| **Tamaño de texto** | Slider hasta valores grandes |
| **Alineación** | Grilla **3×3** |
| **Colores** | **Simple** o **Fundido** (C1→C2) |
| **Orientación de fundido** | Horizontal / Vertical |
| **Fuerza de Fundido** | 0% → 100% |
| **Centro de fundido** | 0–100% (defecto 50%) |

Preview fijo a escala 1:1 con el widget real.

### Widgets ensamblados

1. Long-press → **Ensamblar módulos**.
2. Miniaturas + checkbox.
3. Guardar → nombre → preview.
4. Disponible en el cajón Romaster.

| Acción | Descripción |
|--------|-------------|
| **Ensamblar** | Previews → nombre → guardado |
| **Desensamblar** | Piezas sueltas con posiciones relativas |
| **Reacciones** | Del **conjunto** (anulan las de los hijos) |
| Redimensionar | Escala desde el **centro** del conjunto |

#### Persistencia RWidgets

`Documents/Romaster Launcher/RWidgets/`

| Archivo / carpeta | Uso |
|-------------------|-----|
| `config.json` | Definición y miembros |
| `preview.png` | Miniatura del cajón |
| `media/` | PNG/GIF |
| `fonts/` | Fuentes |
| `index.json` | Índice |

Assets del template **inmutables** al desensamblar. Solo se borran al eliminar el ensamble desde el cajón.

---

## Widgets del sistema

Por app, búsqueda, preview. Menú: redimensionar, ubicación, Reintentar/actualizar, z-order, quitar.

---

## Reacciones animadas

Recetas por nodos para IMG/GIF, modular, reloj y **ensambles**.

| Sección | Rol |
|---------|-----|
| **Trigger** | Qué dispara |
| **Connect** | AND / OR / DO |
| **Globals** | Variables booleanas |
| **Anims** | Translate, Rotate, Scale, Fade, Hue roll, Reset |
| **Actions** | Abrir app / shortcut |

### Triggers

- Tap / Double tap, Swipe (4 direcciones)
- **Trigger Global bool**
- **Trigger functions** (flanco 0→1):
  - `$mi(playing)$` — música activa
  - `$if(mi(playing)==0, 1, 0)$` — pausa real
  - `$si(locked)$`, `$si(darkmode)$`, `$bi(charging)$`, etc.

**Puerta de reproducción:** buffering/skip cuentan como “sigue sonando”; la pausa se confirma tras unos segundos, para no cortar Hue roll entre temas.

```
$mi(playing)$  →  Hue roll ∞
$if(mi(playing)==0, 1, 0)$  →  Reset transform
```

En un **ensamble**, la reacción aplica al **host completo**.

---

## Globals compartidos (Launcher ↔ LiveWall)

Mismas variables booleanas entre Romaster Launcher y [Romaster LiveWall Engine](https://github.com/Romaster1985/Romaster-Live-Wallpaper-Engine) vía **ContentProvider** (permiso de firma; sin JSON en Documents).

| | |
|---|---|
| **Authority** | `com.romaster.launcher.sharedglobals` |
| **URI** | `content://com.romaster.launcher.sharedglobals/bools` |
| **Permission** | `com.romaster.permission.SHARED_GLOBALS` |

1. Crear global en Launcher o LiveWall (ej. `Wallpaper SW`).
2. Aparece al instante en la otra app.
3. Lectura/escritura bidireccional en tiempo real.

| Fórmula | Significado |
|---------|------------|
| `$gv(Wallpaper SW)$` | Leer (`0` / `1`) |
| `$gv(Wallpaper SW)<-1$` | Asignar true |
| `$gv(Wallpaper SW)<-0$` | Asignar false |

<p align="center">
  <img src="Screenshots/release/20270101_145534.jpg" width="420" alt="Globals compartidos"/>
</p>

Un widget del Launcher puede ser el **interruptor** del wallpaper: reacciones cambian el global; LiveWall anima según ese valor.

<p align="center">
  <img src="Screenshots/release/20270101_143100.jpg" width="420" alt="Wallpaper Anim ON/OFF"/>
</p>

**Orden de instalación:** primero Launcher, después LiveWall Engine.

---

## Ajustes

Escritorio, fondos, dock, carpetas, cajón, apariencia, sistema (backup, restaurar, reiniciar, fábrica, Acerca de).

---

## Copia de seguridad y persistencia

Layout, preferencias, ensambles (RWidgets), fuentes de módulos. Al desensamblar no se borran assets del template.

---

## Compilar

- Android Studio / JDK 17+

```bash
./gradlew assembleDebug
```

- UI: `com.romaster.launcher.ui`
- Datos: `AssembledModuleStore`, `MediaNowPlayingStore`, `BackupManager`
- Globals: `SharedGlobalsProvider`, `ReactionGlobalsStore`
- Fórmulas: `FormulaEngine` · Reacciones: `ReactionEngine`

---

## Notas

- Desarrollo activo (**1.9.x**).
- UI en **español**; términos técnicos en inglés en el editor de reacciones.
- Inspiración tipo Nova, con foco en widgets composables, fórmulas y reacciones.

### App compañera

**Romaster LiveWall Engine** — live wallpaper con las mismas globals y fórmulas:

https://github.com/Romaster1985/Romaster-Live-Wallpaper-Engine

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
