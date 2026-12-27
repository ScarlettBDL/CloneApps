# CloneApps

Clona apps en Android para usar varias cuentas, sin root.

## Cómo funciona
- **Clones virtuales (principal):** la app clonada corre dentro de CloneApps con sus propios datos, como Parallel Space. Permite varios clones por app.
- **Modo perfil de trabajo (alternativo):** un solo clon por app, pero corre en Android sin virtualización. Útil si una app falla en el modo virtual.

## Uso
1. Bajar el APK desde **Actions → Build APK → Artifacts**, descomprimir e instalar.
2. Elegir una app y confirmar. Tocarla de nuevo para abrir un clon o crear otro.
3. Si la app original se actualiza: **Administrar → Actualizar clon**.

## Límites
- Algunos juegos y apps de bancos detectan la virtualización y no abren, o pueden sancionar la cuenta.
- Los clones comparten los permisos de CloneApps: cloná solo apps en las que confíes.
- Play Protect puede advertir al instalar (targetSdk 28).

## Motor
`engine/` es [NewBlackbox](https://github.com/ALEX5402/NewBlackbox) (commit 89b5983, Apache 2.0), modificado:
se quitó el envío de logs a un servidor externo, la captura de logcat a Descargas y los permisos de SMS y llamadas.
Incluye la librería precompilada Dobby.

## Firma
`signing/temporal.jks` (alias y contraseñas: `cloneapps`) es temporal y pública. No usarla para publicar.
