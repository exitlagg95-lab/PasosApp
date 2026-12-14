# PasosApp

Podómetro nativo Android optimizado para Samsung Galaxy J5 Prime (Android 8.0 / API 26), usando acelerómetro con algoritmo de detección de picos (el dispositivo no tiene sensor `TYPE_STEP_COUNTER`).

## Contenido
- `app/` — código fuente (Kotlin), manifest y layouts.
- `.github/workflows/build.yml` — compila automáticamente un APK debug en cada push a `main` (pestaña **Actions** del repo).
- `.gitignore` — excluye carpetas de build, keystores, etc.

## Cómo subir este proyecto a GitHub

1. Creá un repositorio nuevo en GitHub (vacío, sin README).
2. En una terminal, dentro de esta carpeta:
   ```bash
   git init
   git add .
   git commit -m "Primera version del podometro"
   git branch -M main
   git remote add origin https://github.com/TU-USUARIO/PasosApp.git
   git push -u origin main
   ```
3. Entrá a la pestaña **Actions** de tu repo en GitHub: el workflow va a correr solo y, al terminar, vas a poder descargar el APK debug desde **Artifacts**.

## No hace falta Android Studio

Este proyecto está preparado para compilarse 100% en los servidores de GitHub (GitHub Actions instala el SDK de Android y Gradle solo). No necesitás instalar nada en tu PC: solo subir los archivos a un repositorio y esperar a que termine el workflow.

## Ajustes de batería recomendados en el Samsung
Ver sección correspondiente en la conversación con Claude — resumen: desactivar optimización de batería para la app, sacarla de "apps dormidas" y de cualquier lista de bloqueo en segundo plano del Mantenimiento del dispositivo.
