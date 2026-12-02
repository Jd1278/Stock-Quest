$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
& (Join-Path $PSScriptRoot 'test-learning-docker.ps1') -StartOnly
$secure = (Get-Content -LiteralPath (Join-Path $projectRoot '.stockquest-local/learning-test/password.dpapi') -Raw).Trim() | ConvertTo-SecureString
$previousPassword = $env:SQ_LAB_TEST_PASSWORD
try {
    $env:SQ_LAB_TEST_PASSWORD = [Net.NetworkCredential]::new('', $secure).Password
    & node (Join-Path $PSScriptRoot 'dev-agents-lab.cjs')
} finally { $env:SQ_LAB_TEST_PASSWORD = $previousPassword }
