# Análisis estático (SAST) con SonarQube Community en local.
# Requisito: SonarQube corriendo en http://localhost:9000 y un token creado en
#   Mi cuenta > Seguridad > Generar token (tipo "Global Analysis Token").
# El token se pide aquí y no se guarda en ningún archivo.
param([string]$Servidor = "http://localhost:9000")

$seguro = Read-Host "Pegue su token de SonarQube" -AsSecureString
$token = [Runtime.InteropServices.Marshal]::PtrToStringBSTR(
    [Runtime.InteropServices.Marshal]::SecureStringToBSTR($seguro))

Set-Location (Join-Path $PSScriptRoot "..")
$env:SONAR_TOKEN = $token
try {
    # verify: compila, corre las pruebas y genera la cobertura de JaCoCo que SonarQube muestra
    & .\mvnw.cmd -q verify "org.sonarsource.scanner.maven:sonar-maven-plugin:sonar" `
        "-Dsonar.host.url=$Servidor" `
        "-Dsonar.projectKey=hols-activos" `
        "-Dsonar.projectName=HOLS Activos" `
        "-Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml" `
        "-Dsonar.qualitygate.wait=true"
    if ($LASTEXITCODE -eq 0) { Write-Host "`nListo: abra $Servidor/dashboard?id=hols-activos" -ForegroundColor Green }
    else { Write-Host "`nEl análisis terminó con errores (código $LASTEXITCODE)." -ForegroundColor Red }
} finally {
    Remove-Item Env:SONAR_TOKEN -ErrorAction SilentlyContinue
}
