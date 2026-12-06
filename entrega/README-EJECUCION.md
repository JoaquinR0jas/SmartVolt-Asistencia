# Cómo ejecutar SmartVolt en otro PC y en otro teléfono

Esta guía deja la aplicación funcionando desde cero. El backend se ejecuta en el PC y la app
se conecta por la red local. También incluye la alternativa con Docker y los pasos para
compilar desde el código fuente.

## 1. Lo que se necesita

- PC con Windows 10 u 11.
- Java 17 instalado. En PowerShell se comprueba con `java -version`.
- El teléfono con Android 7.0 o superior y la app instalada.
- El PC y el teléfono conectados a la misma red Wi-Fi.
- La carpeta `entrega/` de este repositorio o el ZIP de la entrega.
- Para la marcación completa: ubicación GPS y una baliza Bluetooth BLE compatible. Sin baliza,
  la app muestra "No encontrada" y no deja registrar la marca; esto es parte del diseño de
  presencia física.

## 2. Inicio rápido en otro PC

1. Copiar el repositorio o descomprimir la entrega.
2. Abrir PowerShell en la carpeta `entrega`.
3. Ejecutar:

```powershell
.\run-backend.bat
```

El script busca Java, crea la base `%TEMP%\smartvolt-demo.db` y publica el servicio en el puerto
8080. Debe quedar abierta la ventana mientras se usa la app.

4. En otra terminal, comprobar el servicio:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

La respuesta debe ser `status : ok`.

5. Abrir Swagger en el navegador:

```text
http://localhost:8080/swagger-ui.html
```

6. Obtener la IP del PC:

```powershell
ipconfig
```

Buscar la dirección IPv4 de la red Wi-Fi, por ejemplo `192.168.1.36`.

7. Si el teléfono no conecta, permitir Java en el firewall de Windows. Desde PowerShell como
   administrador:

```powershell
New-NetFirewallRule -DisplayName "SmartVolt API 8080" -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow
```

No hace falta abrir el puerto en el router para una demo en la misma red. No se recomienda
exponer este backend a Internet: es una demo académica.

## 3. Instalar y configurar la app en el teléfono

1. Copiar `entrega/SmartVolt-Asistencia.apk` al teléfono.
2. Permitir la instalación de aplicaciones de origen desconocido para el explorador de archivos.
3. Instalar el APK. Si ya había otra versión con la misma aplicación, desinstalarla primero
   para evitar conflictos de firma.
4. Conectar el teléfono a la misma red Wi-Fi del PC.
5. Abrir SmartVolt. En la pantalla de inicio de sesión tocar la fila del servidor.
6. Escribir la URL del PC con la IP obtenida y el puerto:

```text
http://192.168.1.36:8080/
```

7. Tocar Probar. Debe aparecer "Conexión OK". Luego Guardar.
8. Iniciar sesión con cualquiera de las tres cuentas sembradas:

```text
Administrador: joaq.rojasl@duocuc.cl / admin1234
Capataz:       capataz@smartvolt.cl / demo1234
Obrero:        obrero@smartvolt.cl / demo1234
```

9. Aceptar los permisos de ubicación, Bluetooth y notificaciones. Activar la ubicación del
   teléfono y, si es posible, la precisión alta.
10. En Gestión, abrir Faena y revisar el nombre, la dirección, el radio y el centro GPS. El
    administrador puede usar "Usar mi ubicación actual" para fijar el centro.
11. En Gestión, Usuarios, comprobar que ya aparecen el capataz Julian Silva y el obrero
    Valentina Vargas. El obrero queda asignado a la cuadrilla del capataz.
12. Cerrar sesión y entrar con el obrero para probar la marcación. La marca exige estar dentro
    del radio de la faena y detectar la baliza BLE.

En el emulador de Android Studio la URL es `http://10.0.2.2:8080/` y no se necesita la IP del
PC. La baliza Bluetooth no existe en el emulador, así que la marcación completa se prueba en
un teléfono con una baliza física.

## 4. Alternativa con Docker

Si el PC tiene Docker Desktop:

```powershell
docker compose up --build -d
```

Comprobar:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

Detener:

```powershell
docker compose down
```

El `docker-compose.yml` guarda la base en el volumen `smartvolt-data`. La imagen final no se
volvió a construir después del último cambio de Swagger, pero el código y el `Dockerfile`
están en el repositorio. El JAR de `entrega/` ya está compilado y probado fuera de Docker.

## 5. Ejecutar el JAR sin el script

Desde la carpeta `entrega`:

```powershell
java -jar smartvolt-api.jar --server.port=8080
```

Variables opcionales:

```powershell
$env:SMARTVOLT_DB_PATH = "C:\ruta\smartvolt.db"
$env:ADMIN_CORREO = "joaq.rojasl@duocuc.cl"
$env:ADMIN_CLAVE = "admin1234"
java -jar smartvolt-api.jar --server.port=8080
```

La base de `run-backend.bat` está en `%TEMP%\smartvolt-demo.db`. Para empezar de cero, detener
el backend, borrar ese archivo y volver a arrancar. Al arrancar se crean la faena y el
administrador si no existen.

## 6. Compilar la app desde el código fuente

Requisitos: Android Studio reciente, JDK 17 y Android SDK.

Crear `local.properties` en la raíz del repositorio con la ruta del SDK:

```properties
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
```

Compilar debug:

```powershell
.\gradlew.bat assembleDebug
```

Compilar release firmado:

```powershell
.\gradlew.bat assembleRelease `
  -PsmartvoltApiUrl=http://192.168.1.36:8080/ `
  --no-configuration-cache --console=plain
```

El APK firmado queda en `app/build/outputs/apk/release/app-release.apk`. La firma usa
`app/smartvolt-release.jks` y `keystore.properties`, ambos versionados para la entrega.

## 7. Backend desde el código fuente

```powershell
cd backend
$env:JAVA_HOME = "C:\ruta\a\jdk-17"
.\gradlew.bat bootRun
```

Para probar y generar el JAR:

```powershell
.\gradlew.bat clean test bootJar --console=plain
```

El resultado queda en `backend/build/libs/smartvolt-api.jar`.

## 8. Swagger y pruebas rápidas

Swagger:

```text
http://localhost:8080/swagger-ui.html
http://localhost:8080/swagger-ui/index.html
http://localhost:8080/v3/api-docs
```

Login desde PowerShell:

```powershell
$login = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/auth/login `
  -ContentType "application/json" `
  -Body '{"correo":"joaq.rojasl@duocuc.cl","clave":"admin1234"}'
$login.usuario
```

El campo `token` de la respuesta se usa con `Authorization: Bearer ...` en Swagger o en las
rutas protegidas.

## 9. Problemas frecuentes

- "No se pudo conectar" en la app: revisar que el backend siga abierto, que la IP sea la del
  PC, que el teléfono esté en la misma Wi-Fi y que el firewall permita el puerto 8080.
- La app usa la URL de Render por defecto. Si Render está dormido o responde 500, cambiar la
  URL en el diálogo Servidor por la IP local del PC.
- Error de firma al instalar el APK: desinstalar la versión anterior y volver a instalar.
- Error de base de datos: detener el backend, borrar `%TEMP%\smartvolt-demo.db` y arrancar de
  nuevo. En Docker, borrar el volumen si se necesita reiniciar los datos.
- La marcación no se habilita: revisar GPS, radio de la faena y baliza Bluetooth. La baliza
  debe estar encendida y cerca; el emulador no la detecta.
- El servicio Render puede dormir en el plan gratuito y su base es efímera. Para la defensa,
  usar el backend local y dejar Render como alternativa.

## 10. Archivos de la entrega

| Archivo | Uso |
|---|---|
| `SmartVolt-Asistencia.apk` | App firmada para instalar en el teléfono. |
| `smartvolt-api.jar` | Backend Spring Boot con Swagger incluido. |
| `run-backend.bat` | Arranca el backend en Windows con Java 17. |
| `keystore.properties` y `smartvolt-release.jks` | Firma del APK release. |
| `SmartVolt-Guia-Simple.docx` y `.pdf` | Guía general del proyecto. |
| `SmartVolt-Guion-Exposicion.docx` y `.pdf` | Guion de la presentación. |
| `README-EXAMEN.md` | Documento completo de la entrega. |

El APK mide 13.593.065 bytes y el JAR 40.985.557 bytes. Las credenciales de demostración
deben cambiarse antes de usar el sistema con datos reales.
