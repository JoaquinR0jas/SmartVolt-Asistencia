@echo off
setlocal
cd /d "%~dp0"

set "JAVA_EXE=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

if not exist "smartvolt-api.jar" (
    echo No se encontro smartvolt-api.jar en esta carpeta.
    pause
    exit /b 1
)

"%JAVA_EXE%" -version >nul 2>&1
if errorlevel 1 (
    echo No se encontro Java. Instala JDK 17 o configura JAVA_HOME.
    pause
    exit /b 1
)

set "SMARTVOLT_DB_PATH=%TEMP%\smartvolt-sync.db"
set "FAENA_DEFAULT=FAENA-DEMO-01"

echo.
echo Svolt - backend de sincronizacion
echo.
echo La app funciona sin este backend. Este proceso solo sincroniza.
echo.
echo Cuentas locales de la app (las claves se escriben solo en el telefono):
echo   Administrador: joaq.rojasl@duocuc.cl
echo   Capataz:       capataz@smartvolt.cl
echo   Obrero:        obrero@smartvolt.cl
echo.
echo PC:        http://localhost:8080/api/health
echo Usuarios:  http://localhost:8080/api/usuarios
echo Marcas:    http://localhost:8080/api/asistencias
echo Solicitud: http://localhost:8080/api/solicitudes
echo Swagger:   http://localhost:8080/swagger-ui/index.html
echo Emulador:  http://10.0.2.2:8080/
echo Telefono:  http://IP_DEL_PC:8080/
echo.
echo Las claves y sus hashes nunca salen del telefono.
echo.
echo Deja esta ventana abierta mientras uses la sincronizacion.
echo.

"%JAVA_EXE%" -jar smartvolt-api.jar --server.port=8080

if errorlevel 1 (
    echo.
    echo El backend termino con error.
    pause
)
endlocal
