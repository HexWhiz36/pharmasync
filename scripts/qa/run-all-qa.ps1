$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
Set-Location $RepoRoot

Write-Host "[1/2] Building PharmaSync artifacts..."
mvn.cmd -B clean package -DskipTests
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "[2/2] Executing live QA1-QA5 verification suite..."
python (Join-Path $PSScriptRoot "run_qa_suite.py")
exit $LASTEXITCODE
