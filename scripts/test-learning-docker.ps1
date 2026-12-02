param(
    [switch]$StartOnly,
    [switch]$Stop,
    [string]$JavaHome = $env:JAVA_HOME
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$composeFile = Join-Path $projectRoot 'compose.learning-test.yaml'
$localDir = Join-Path $projectRoot '.stockquest-local/learning-test'
$secretFile = Join-Path $localDir 'password.dpapi'
$names = @('SQ_DOCKER_TEST_PASSWORD','SQ_LEARNING_TEST_JDBC_URL','SQ_LEARNING_TEST_DB_USER','SQ_LEARNING_TEST_DB_PASSWORD','MAVEN_USER_HOME','JAVA_HOME')
$previous = @{}
foreach ($name in $names) { $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process') }
try {
    if ($Stop) {
        $env:SQ_DOCKER_TEST_PASSWORD = 'unused-for-down'
        & docker compose -f $composeFile down
        if ($LASTEXITCODE -ne 0) { throw 'No fue posible detener el entorno de pruebas.' }
        return
    }
    if (!(Test-Path -LiteralPath $secretFile)) {
        New-Item -ItemType Directory -Path $localDir -Force | Out-Null
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        $secure = ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force
        ConvertFrom-SecureString $secure | Set-Content -LiteralPath $secretFile
    }
    $secure = (Get-Content -LiteralPath $secretFile -Raw).Trim() | ConvertTo-SecureString
    $env:SQ_DOCKER_TEST_PASSWORD = [Net.NetworkCredential]::new('', $secure).Password
    & docker compose -f $composeFile up -d --wait --wait-timeout 90
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL de pruebas no pudo iniciarse. Comprueba Docker Desktop.' }
    Write-Host 'PostgreSQL de pruebas listo en 127.0.0.1:55432 / stockquest_test_learning.'
    if ($StartOnly) { return }
    if ([string]::IsNullOrWhiteSpace($JavaHome)) {
        $candidate = Get-ChildItem 'C:\Program Files\Java' -Directory -Filter 'jdk-21*' -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
        if ($candidate) { $JavaHome = $candidate.FullName }
    }
    if ([string]::IsNullOrWhiteSpace($JavaHome) -or !(Test-Path -LiteralPath (Join-Path $JavaHome 'bin/javac.exe'))) {
        throw 'Configura JAVA_HOME con un JDK 21 o utiliza -JavaHome.'
    }
    $env:JAVA_HOME = $JavaHome
    $env:MAVEN_USER_HOME = Join-Path $projectRoot '.stockquest-local/maven'
    $env:SQ_LEARNING_TEST_JDBC_URL = 'jdbc:postgresql://127.0.0.1:55432/stockquest_test_learning'
    $env:SQ_LEARNING_TEST_DB_USER = 'stockquest_test'
    $env:SQ_LEARNING_TEST_DB_PASSWORD = $env:SQ_DOCKER_TEST_PASSWORD
    Push-Location (Join-Path $projectRoot 'services/aprendizaje-evaluacion')
    try {
        # Mantiene las dependencias descargadas dentro del workspace.
        & .\mvnw.cmd "-Dmaven.repo.local=$projectRoot/.stockquest-local/maven-repository" -Ppostgres-it verify
        if ($LASTEXITCODE -ne 0) { throw 'Las pruebas de integración fallaron. Revisa target/failsafe-reports.' }
    } finally { Pop-Location }
} finally {
    foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
}
