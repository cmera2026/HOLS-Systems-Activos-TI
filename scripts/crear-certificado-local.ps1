# ---------------------------------------------------------------------
#  Crea un certificado propio para probar HOLS Activos con HTTPS en local
#
#  1. Genera certificados\hols-local.p12 (RSA 2048, valido 1 anio) para
#     localhost y 127.0.0.1, con una clave aleatoria
#  2. Agrega SSL_KEYSTORE_PASSWORD al .env (la clave no se muestra)
#
#  Uso (desde la carpeta del proyecto):
#     powershell -ExecutionPolicy Bypass -File scripts\crear-certificado-local.ps1
#  Luego:
#     $env:SPRING_PROFILES_ACTIVE="https"; .\mvnw spring-boot:run
#  y abrir https://localhost:8443 (el navegador avisa que el certificado
#  es propio: es normal en local).
#
#  El certificado y la clave NO se suben a Git (.gitignore).
# ---------------------------------------------------------------------
$ErrorActionPreference = "Stop"
$proyecto = Split-Path -Parent $PSScriptRoot
$carpeta = Join-Path $proyecto "certificados"
$archivo = Join-Path $carpeta "hols-local.p12"
$envArchivo = Join-Path $proyecto ".env"

$keytool = Get-Command keytool -ErrorAction SilentlyContinue
if ($keytool) { $keytool = $keytool.Source }
elseif ($env:JAVA_HOME) { $keytool = Join-Path $env:JAVA_HOME "bin\keytool.exe" }
else {
    $keytool = Get-ChildItem "C:\Program Files\Java\*\bin\keytool.exe" -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $keytool -or -not (Test-Path $keytool)) { throw "No se encontro keytool (viene con el JDK 21)." }

if (Test-Path $archivo) {
    Write-Host "Ya existe $archivo. Borrelo si quiere uno nuevo." -ForegroundColor Yellow
    exit 0
}
New-Item -ItemType Directory -Force $carpeta | Out-Null

$bytes = New-Object byte[] 24
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$clave = [Convert]::ToBase64String($bytes) -replace '[+/=]', 'x'

& $keytool -genkeypair -alias hols-local -keyalg RSA -keysize 2048 -validity 365 `
    -storetype PKCS12 -keystore $archivo -storepass $clave `
    -dname "CN=localhost, OU=HOLS Activos, O=HOLS Systems, L=Lima, C=PE" `
    -ext "SAN=dns:localhost,ip:127.0.0.1" | Out-Null

if ((Test-Path $envArchivo) -and (Select-String -Path $envArchivo -Pattern '^SSL_KEYSTORE_PASSWORD=' -Quiet)) {
    # Sin BOM: Spring leeria mal la primera variable del .env
    $lineas = (Get-Content $envArchivo) -replace '^SSL_KEYSTORE_PASSWORD=.*', "SSL_KEYSTORE_PASSWORD=$clave"
    [System.IO.File]::WriteAllLines($envArchivo, $lineas, (New-Object System.Text.UTF8Encoding($false)))
} else {
    [System.IO.File]::AppendAllText($envArchivo, "`r`nSSL_KEYSTORE_PASSWORD=$clave`r`n", (New-Object System.Text.UTF8Encoding($false)))
}
Write-Host "Certificado creado en $archivo y clave guardada en .env" -ForegroundColor Green
