# Changelog — Zephyr Launcher

Todos los cambios notables de Zephyr Launcher.

## [1.1.1] — 2026-12-10

Tres variantes, un solo número de versión:

| Variante | Paquete | Código de versión | Android mínimo | Objetivo |
|---|---|---|---|---|
| Zephyr | `com.launcher.zephyr` | 12 | 8.0 (API 26) | API 36 |
| Zephyr Lite | `com.launcher.zephyr.lite` | 15 | 4.0 (API 14) | API 36 |
| Zephyr Turbo | `com.launcher.zephyr.turbo` | 14 | 8.0 (API 26) | API 36 |

Ninguna variante pide permiso de internet. Verificado desde los tres APK.

### Zephyr 1.1.1 (código 12)

- Se corrigió un cierre inesperado al mantener pulsadas aplicaciones en el cajón.
- Cambiar un ajuste ya no hace parpadear la pantalla.
- La barra de estado oculta ahora cede su espacio a la pantalla principal, sin franja negra en teléfonos con notch.
- La navegación de tres botones es totalmente transparente en la pantalla principal.
- Los títulos largos de ajustes ahora se ajustan en varias líneas en lugar de cortarse.
- Animaciones más rápidas y redibujados más suaves.
- El cajón pinta completo (dos rondas acotadas); el barrido de iconos con fecha corre en su propio hilo; los badges quedan arriba.

### Zephyr Lite 1.1.1 (código 15)

- `REQUEST_DELETE_PACKAGES`: desinstalar ahora responde en Android 9 y versiones nuevas.
- El primer cuadro del cajón se pinta completo.
- Sigue siendo la edición antigua: abre donde la moderna ya no se instala (Android mínimo 4.0).

### Zephyr Turbo 1.1.1 (código 14)

- Mismas correcciones de render que la versión principal: la primera pantalla espera a sus iconos, y los escaneos de iconos corren fuera del hilo de decodificación.
- El diálogo Acerca de ahora muestra el motor que realmente está corriendo: "Rust" cuando el núcleo Rust (`.so`) está activo, "Kotlin" si no. Es una verificación en tiempo de ejecución, no una etiqueta fija.

### No está en esta versión

- **Caché permanente de iconos:** no aplicada. La caché de iconos sigue viviendo en `cacheDir` (`Icons.kt`), que Android puede limpiar cuando el almacenamiento se agota.
- **Issue #1 (barra de navegación blanca en el cajón, tema día):** la barra de navegación es transparente en el código, pero la corrección no está confirmada en un teléfono. No se lista como corregida.
