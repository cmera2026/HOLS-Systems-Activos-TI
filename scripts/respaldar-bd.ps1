# Respaldo de la base de datos de HOLS Activos (pg_dump) con retención de 7 días.
#
# Uso (la URL de la BD no se escribe en el script: se pasa al llamarlo o va en una variable):
#   .\scripts\respaldar-bd.ps1 -Url "postgresql://usuario:clave@host:5432/hols_activos"
#   $env:HOLS_BD_URL = "postgresql://..."; .\scripts\respaldar-bd.ps1
#
# Tarea programada diaria a las 02:00 (Programador de tareas de Windows):
#   schtasks /Create /TN "HOLS respaldo BD" /SC DAILY /ST 02:00 /TR "powershell -File C:\ruta\scripts\respaldar-bd.ps1"
# Equivalente en Linux (cron):  0 2 * * *  pg_dump -Fc "$HOLS_BD_URL" -f /respaldos/hols_$(date +\%Y\%m\%d_\%H\%M).dump

param(
    [string]$Url = $env:HOLS_BD_URL,
    [string]$Carpeta = (Join-Path $PSScriptRoot "..\respaldos"),
    [int]$DiasRetencion = 7
)

$ErrorActionPreference = "Stop"
if (-not $Url) { throw "Falta la URL de la BD: usa -Url o la variable HOLS_BD_URL" }

New-Item -ItemType Directory -Force $Carpeta | Out-Null
$archivo = Join-Path $Carpeta ("hols_activos_{0}.dump" -f (Get-Date -Format "yyyyMMdd_HHmm"))
$env:PGCLIENTENCODING = "UTF8"

# 1) Respaldo en formato propio de PostgreSQL (comprimido, se restaura con pg_restore)
& pg_dump --format=custom --no-owner --no-privileges --file=$archivo $Url
if ($LASTEXITCODE -ne 0) { throw "pg_dump falló (código $LASTEXITCODE)" }

# 2) Verificación: el respaldo se puede leer y trae las tablas principales
$contenido = & pg_restore --list $archivo
foreach ($tabla in "equipos", "asignaciones", "usuarios", "auditoria") {
    if (-not ($contenido -match "TABLE DATA public $tabla ")) { throw "El respaldo no trae la tabla $tabla" }
}
$mb = [math]::Round((Get-Item $archivo).Length / 1MB, 2)
Write-Host "Respaldo OK: $archivo ($mb MB)"

# 3) Retención: se borran los respaldos de más de $DiasRetencion días
Get-ChildItem $Carpeta -Filter "hols_activos_*.dump" |
    Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$DiasRetencion) } |
    ForEach-Object { Remove-Item $_.FullName -Confirm:$false; Write-Host "Borrado por antiguo: $($_.Name)" }
