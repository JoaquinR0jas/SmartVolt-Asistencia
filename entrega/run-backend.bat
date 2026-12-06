@echo off
setlocal
cd /d "%~dp0"

if defined JAVA_HOME (
  set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
) else (
  where java >nul 2>nul
  if errorlevel 1 (
    echo [ERROR] No se encontro Java. Instala JDK 17 o define JAVA_HOME.
    pause
    exit /b 1
  )
  set "JAVA_CMD=java"
)

if not defined SMARTVOLT_DB_PATH set "SMARTVOLT_DB_PATH=%TEMP%\smartvolt-demo.db"
if not defined ADMIN_CORREO set "ADMIN_CORREO=joaq.rojasl@duocuc.cl"
if not defined ADMIN_CLAVE set "ADMIN_CLAVE=admin1234"

echo.
echo  SmartVolt API
echo  Base de datos: %SMARTVOLT_DB_PATH%
echo  URL local:     http://localhost:8080
echo  Emulador:      http://10.0.2.2:8080/
echo  Telefono:      http://IP_DEL_PC:8080/
echo.
echo  Cuentas de demostracion:
echo    Admin:    joaq.rojasl@duocuc.cl / admin1234
echo    Capataz:  capataz@smartvolt.cl / demo1234
echo    Obrero:   obrero@smartvolt.cl / demo1234
echo.

"%JAVA_CMD%" -jar "%~dp0smartvolt-api.jar" --server.port=8080
pause
