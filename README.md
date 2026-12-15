# InCash

App Android para llevar tus finanzas personales: registra ingresos y gastos, mira tu saldo, el resumen del mes y en qué categorías se va tu dinero. Todo se guarda solo en el teléfono (SQLite), sin servidor.

Proyecto académico de Desarrollo de aplicativos móviles.

## Funciones

- Registro e inicio de sesión locales. Las contraseñas se guardan con PBKDF2-SHA256 (120.000 iteraciones y salt aleatorio).
- Inicio con saldo, ingresos y gastos totales, resumen por mes (con flechas para ver meses anteriores), gráfico de gastos por categoría y últimos movimientos.
- Lista de movimientos con filtro (todos, ingresos, gastos) y paginación ("Ver más").
- Crear, editar y eliminar movimientos.
- Preferencias por usuario: tipo, categoría y método de pago por defecto, filtro inicial, movimientos por página y opciones de privacidad (ocultar saldo).
- Recuperación de contraseña con el correo y el nombre completo del registro.
- Perfil con nombre, correo y cierre de sesión.

## Requisitos

- Android Studio reciente (con soporte para AGP 9.4 y Gradle 9.6).
- JDK 25 para Gradle (Android Studio lo descarga solo con la configuración de `gradle/gradle-daemon-jvm.properties`).
- Android SDK 37. La app funciona desde Android 8.0 (API 26).

## Compilar y probar

Desde la raíz del proyecto (en Windows usa `gradlew.bat`):

```bash
./gradlew assembleDebug            # APK de depuración en app/build/outputs/apk/debug/
./gradlew assembleRelease          # APK de release (sin firmar)
./gradlew testDebugUnitTest        # pruebas unitarias (JVM)
./gradlew connectedDebugAndroidTest # pruebas de interfaz y base de datos: necesitan un emulador o teléfono conectado
./gradlew lintDebug                # revisión estática de Android
```

## Estructura

```
app/src/main/java/com/example/incash_proyecto/
├── MainActivity.kt            Login
├── RegisterActivity.kt        Registro
├── RecuperarClaveActivity.kt  "¿Olvidaste tu contraseña?" (correo + nombre completo)
├── DashboardActivity.kt       Contenedor con navegación inferior
├── PreferenciasActivity.kt    Pantalla de preferencias
├── Preferencias.kt            Preferencias por usuario (SharedPreferences)
├── Sesion.kt                  Sesión actual (SharedPreferences)
├── dashboard/                 Inicio, Perfil y gráfico de dona
├── db/                        Base SQLite (AppDb) y usuarios (UsuariosRepo)
└── movimientos/               Modelo, repositorio, lista y formulario
```

## Datos y privacidad

- La base `incash.db` vive en el almacenamiento privado de la app.
- La app no hace copia de seguridad en la nube (`allowBackup="false"`). Al pasar a un teléfono nuevo con la transferencia de Android se copian los movimientos y las preferencias, pero no la sesión: hay que volver a iniciar sesión.
- "¿Olvidaste tu contraseña?" pide el correo y el nombre completo del registro. Ojo: quien conozca esos dos datos y tenga el teléfono puede cambiar la contraseña.

## Cambios en la base de datos

`AppDb` tiene un número de versión. Para cambiar el esquema: sube `VERSION`, agrega el paso en `onUpgrade` (sin borrar datos) y aplica el mismo cambio en `onCreate`. Hay una prueba (`migracionDeV1AV2ConservaLosDatos`) que sirve de modelo.

