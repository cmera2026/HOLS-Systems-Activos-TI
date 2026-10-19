# ---------------------------------------------------------------------
#  Prepara la BD local para desarrollo (PostgreSQL 16 o superior)
#
#  1. Crea la BD hols_activos si no existe
#  2. Ejecuta los scripts de database/: 01 esquema, 02 datos de prueba,
#     04 clientes de ejemplo y 03 usuario hols_app (minimo privilegio)
#  3. Crea el archivo .env que lee la aplicacion, conectada como hols_app
#
#  Uso (desde la carpeta del proyecto):
#     powershell -ExecutionPolicy Bypass -File scripts\preparar-bd-local.ps1
#
#  OJO: el script 01 borra y vuelve a crear las tablas. Nunca usarlo
#  contra una BD con datos reales.
# ---------------------------------------------------------------------
param(
    [string]$Usuario = "postgres",
    [string]$Servidor = "localhost",
    [int]$Puerto = 5432,
    [string]$BaseDatos = "hols_activos"
)

$ErrorActionPreference = "Stop"
$proyecto = Split-Path -Parent $PSScriptRoot

function Buscar-Psql {
    $enPath = Get-Command psql -ErrorAction SilentlyContinue
    if ($enPath) { return $enPath.Source }
    $instalado = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\psql.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int]$_.Directory.Parent.Name } -Descending | Select-Object -First 1
    if ($instalado) { return $instalado.FullName }
    throw "No se encontro psql. Instale PostgreSQL o agreguelo al PATH."
}

function Nueva-Clave([int]$bytes) {
    $aleatorio = New-Object byte[] $bytes
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($aleatorio)
    # Sin + / = para que no den problemas en la URL ni en el .env
    return ([Convert]::ToBase64String($aleatorio) -replace '[+/=]', 'x')
}

function Ejecutar-Psql([string]$bd, [string[]]$argumentos) {
    & $psql -h $Servidor -p $Puerto -U $Usuario -d $bd -v ON_ERROR_STOP=1 -w @argumentos
    if ($LASTEXITCODE -ne 0) { throw "psql termino con error ($LASTEXITCODE)." }
}

$psql = Buscar-Psql
Write-Host "Usando $psql"

$claveSegura = Read-Host "Contrasena del usuario $Usuario de PostgreSQL" -AsSecureString
$clave = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
    [Runtime.InteropServices.Marshal]::SecureStringToBSTR($claveSegura))

# Solo vive en este proceso; se borra al final
$env:PGPASSWORD = $clave
$env:PGCLIENTENCODING = "UTF8"

try {
    $existe = & $psql -h $Servidor -p $Puerto -U $Usuario -d postgres -w -tAc "SELECT 1 FROM pg_database WHERE datname = '$BaseDatos'"
    if ($LASTEXITCODE -ne 0) { throw "No se pudo conectar. Revise la contrasena y que el servicio este activo." }

    if ($existe -eq "1") {
        $respuesta = Read-Host "La BD $BaseDatos ya existe y se BORRARAN sus tablas y datos. Continuar? (s/n)"
        if ($respuesta -ne "s") { Write-Host "Cancelado."; exit 1 }
    } else {
        Write-Host "Creando la BD $BaseDatos..."
        Ejecutar-Psql "postgres" @("-c", "CREATE DATABASE $BaseDatos ENCODING 'UTF8'")
    }

    Write-Host "Ejecutando esquema (01)..."
    Ejecutar-Psql $BaseDatos @("-q", "-f", (Join-Path $proyecto "database\HS_BD_01_esquema.sql"))
    Write-Host "Cargando datos de prueba (02)..."
    Ejecutar-Psql $BaseDatos @("-q", "-f", (Join-Path $proyecto "database\HS_BD_02_datos_prueba.sql"))
    Write-Host "Cargando clientes de ejemplo (04)..."
    Ejecutar-Psql $BaseDatos @("-q", "-f", (Join-Path $proyecto "database\HS_BD_04_clientes_ejemplo.sql"))

    # La app se conecta con hols_app (minimo privilegio), nunca con el superusuario
    Write-Host "Creando el usuario de la aplicacion hols_app (03)..."
    $claveApp = Nueva-Clave 18
    Ejecutar-Psql $BaseDatos @("-q", "-v", "clave=$claveApp", "-f", (Join-Path $proyecto "database\HS_BD_03_usuario_app.sql"))

    $archivoEnv = Join-Path $proyecto ".env"
    if (Test-Path $archivoEnv) {
        Write-Host ".env ya existe; se actualiza solo el usuario y la clave de la BD."
        (Get-Content $archivoEnv) -replace '^DATABASE_USER=.*', 'DATABASE_USER=hols_app' `
            -replace '^DATABASE_PASSWORD=.*', "DATABASE_PASSWORD=$claveApp" | Set-Content $archivoEnv -Encoding ASCII
    } else {
        @(
            "# Configuracion local (no se sube al repositorio)",
            "DATABASE_URL=jdbc:postgresql://${Servidor}:${Puerto}/${BaseDatos}",
            "DATABASE_USER=hols_app",
            "DATABASE_PASSWORD=$claveApp",
            "JWT_SECRET=$(Nueva-Clave 36)",
            "STORAGE_TIPO=local",
            "STORAGE_DIR=./almacenamiento",
            "QR_BASE_URL=http://localhost:8080/q/"
        ) | Set-Content -Path $archivoEnv -Encoding ASCII
        Write-Host "Se creo .env con la conexion local."
    }

    Write-Host ""
    Write-Host "Listo. Levante el backend con:  .\mvnw spring-boot:run"
    Write-Host "Usuario de prueba: coordinador@hols.test / Hols2026*"
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}
