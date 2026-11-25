# Arranca Prometheus (http://localhost:9090) y Grafana (http://localhost:3000)
# cada uno en su ventana. Los programas viven fuera del proyecto, en C:\UTP\herramientas.
$herr = "C:\UTP\herramientas"
$aqui = $PSScriptRoot
$prom = Get-ChildItem $herr -Directory -Filter "prometheus-*" | Select-Object -First 1
$graf = Get-ChildItem $herr -Directory -Filter "grafana*" | Select-Object -First 1
if (-not $prom -or -not $graf) { throw "Falta descomprimir Prometheus o Grafana en $herr" }
if (-not (Test-Path "$aqui\clave-monitoreo.txt")) {
    throw "Falta clave-monitoreo.txt: copia MONITOREO_CLAVE y corre  Get-Clipboard | Set-Content -NoNewline monitoreo\clave-monitoreo.txt"
}

# Carpetas de datos (Grafana no las crea solo)
New-Item -ItemType Directory -Force "$herr\datos-grafana", "$herr\datos-prometheus" | Out-Null

# Prometheus: lee prometheus.yml y alertas.yml de esta carpeta
Start-Process -FilePath "$($prom.FullName)\prometheus.exe" -WorkingDirectory $aqui -ArgumentList @(
    "--config.file=prometheus.yml",
    "--storage.tsdb.path=$herr\datos-prometheus",
    "--storage.tsdb.retention.time=30d",
    "--web.enable-lifecycle")

# Grafana: la conexiÃ³n a Prometheus y el tablero se cargan solos (provisioning)
$env:GF_PATHS_PROVISIONING = "$aqui\grafana\provisioning"
$env:GF_PATHS_DATA = "$herr\datos-grafana"
$env:HOLS_DASHBOARDS = "$aqui\grafana\dashboards"
$env:GF_ANALYTICS_REPORTING_ENABLED = "false"
Start-Process -FilePath "$($graf.FullName)\bin\grafana.exe" -WorkingDirectory $graf.FullName -ArgumentList @(
    "server", "--homepath", $graf.FullName)

Write-Host "Prometheus: http://localhost:9090   Grafana: http://localhost:3000 (admin / admin la primera vez)"

