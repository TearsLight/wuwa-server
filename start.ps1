$ErrorActionPreference = 'Stop'

$envFile = Join-Path $PSScriptRoot '.env'
if (-not (Test-Path -LiteralPath $envFile)) {
    throw "Missing .env beside start.ps1: $envFile"
}

$loaded = @{}
foreach ($line in Get-Content -LiteralPath $envFile -Encoding utf8) {
    $trimmed = $line.Trim()
    if (-not $trimmed -or $trimmed.StartsWith('#')) {
        continue
    }

    $separator = $trimmed.IndexOf('=')
    if ($separator -le 0) {
        throw "Invalid .env line: $line"
    }

    $name = $trimmed.Substring(0, $separator).Trim()
    $value = $trimmed.Substring($separator + 1).Trim()
    if (($value.StartsWith('"') -and $value.EndsWith('"')) -or
        ($value.StartsWith("'") -and $value.EndsWith("'"))) {
        $value = $value.Substring(1, $value.Length - 2)
    }

    $value = [regex]::Replace($value, '\$\{([A-Za-z_][A-Za-z0-9_]*)\}', {
        param($match)
        $variable = $match.Groups[1].Value
        if ($loaded.ContainsKey($variable)) {
            return $loaded[$variable]
        }
        return [Environment]::GetEnvironmentVariable($variable, 'Process')
    })

    $loaded[$name] = $value
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}

$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
if (-not (Test-Path -LiteralPath $java)) {
    throw "JAVA_HOME does not contain java.exe: $env:JAVA_HOME"
}

$searchDirectories = @($PSScriptRoot, (Join-Path $PSScriptRoot 'target'))
$jar = @(foreach ($directory in $searchDirectories) {
    if (Test-Path -LiteralPath $directory) {
        Get-ChildItem -LiteralPath $directory -Filter 'wuwa-*.jar' -File |
            Where-Object { $_.Name -notlike '*.original' }
    }
}) | Sort-Object LastWriteTime -Descending | Select-Object -First 1

if (-not $jar) {
    throw 'No packaged wuwa-*.jar found. Run .\mvnw.cmd -DskipTests package first.'
}

Write-Host "Starting $($jar.Name) with Java $env:JAVA_HOME"
$workingDirectory = $PSScriptRoot
$parentDirectory = Split-Path -Parent $PSScriptRoot
if ((Split-Path -Leaf $PSScriptRoot) -eq 'target' -and
    (Test-Path -LiteralPath (Join-Path $parentDirectory 'pom.xml'))) {
    $workingDirectory = $parentDirectory
}

Push-Location $workingDirectory
try {
    & $java -jar $jar.FullName @args
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
