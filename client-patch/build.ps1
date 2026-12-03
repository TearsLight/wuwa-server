param(
    [string]$SourcePak = (Join-Path $PSScriptRoot '..\..\Client\Content\Paks\rr_fixes_100_p.pak'),
    [string]$OutputPak = (Join-Path $PSScriptRoot '..\target\client-patch\rr_fixes_100_p.pak')
)

$ErrorActionPreference = 'Stop'

$repakVersion = '0.2.3'
$repakArchiveSha256 = '6720d602144d75df477a99d5bedb6ea780997546afc335901d4937cafeaa73fa'
$repakUrl = "https://github.com/trumank/repak/releases/download/v$repakVersion/repak_cli-x86_64-pc-windows-msvc.zip"
$toolRoot = Join-Path $env:TEMP "wuwa-repak-$repakVersion"
$repak = Join-Path $toolRoot 'repak.exe'

if (-not (Test-Path -LiteralPath $repak)) {
    [IO.Directory]::CreateDirectory($toolRoot) | Out-Null
    $archive = Join-Path $toolRoot 'repak.zip'
    Invoke-WebRequest -Uri $repakUrl -OutFile $archive
    $actualSha256 = (Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actualSha256 -ne $repakArchiveSha256) {
        throw "repak checksum mismatch: expected $repakArchiveSha256, got $actualSha256"
    }
    Expand-Archive -LiteralPath $archive -DestinationPath $toolRoot -Force
}

$buildRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\target\client-patch'))
[IO.Directory]::CreateDirectory($buildRoot) | Out-Null
$override = Join-Path $PSScriptRoot 'overrides\Client\Content\Aki\JavaScript\Game\Module\Debug\View\LoginDebugView.js'
$minified = Join-Path $buildRoot 'LoginDebugView.min.js'
& npx.cmd --yes terser@5.44.1 $override --compress --output $minified
if ($LASTEXITCODE -ne 0) {
    throw "terser exited with code $LASTEXITCODE"
}
& node --check $minified
if ($LASTEXITCODE -ne 0) {
    throw 'Minified login script failed syntax validation'
}

$outputPath = [IO.Path]::GetFullPath($OutputPak)
[IO.Directory]::CreateDirectory((Split-Path -Parent $outputPath)) | Out-Null

$sourcePath = (Resolve-Path -LiteralPath $SourcePak).Path
$pakBytes = [IO.File]::ReadAllBytes($sourcePath)
$cursor = 0L
for ($index = 0; $index -le 7; $index++) {
    if ($cursor + 53 -gt $pakBytes.LongLength) {
        throw "Unexpected end of PAK before entry $index"
    }
    $storedSize = [BitConverter]::ToInt64($pakBytes, [int]($cursor + 8))
    $uncompressedSize = [BitConverter]::ToInt64($pakBytes, [int]($cursor + 16))
    $compressionMethod = [BitConverter]::ToInt32($pakBytes, [int]($cursor + 24))
    $encrypted = $pakBytes[$cursor + 48]
    $compressionBlocks = [BitConverter]::ToInt32($pakBytes, [int]($cursor + 49))
    if ($storedSize -le 0 -or
        $storedSize -ne $uncompressedSize -or
        $compressionMethod -ne 0 -or
        $encrypted -ne 0 -or
        $compressionBlocks -ne 0) {
        throw "Unsupported entry layout at index $index"
    }
    if ($index -lt 7) {
        $cursor += 53 + $storedSize
    }
}

$scriptBytes = [IO.File]::ReadAllBytes($minified)
if ($scriptBytes.LongLength -gt $storedSize) {
    throw "Minified login script is too large: $($scriptBytes.LongLength) > $storedSize"
}

$payload = New-Object byte[] ([int]$storedSize)
for ($index = 0; $index -lt $payload.Length; $index++) {
    $payload[$index] = 0x20
}
[Array]::Copy($scriptBytes, 0, $payload, 0, $scriptBytes.LongLength)
$dataOffset = $cursor + 53
[Array]::Copy($payload, 0, $pakBytes, $dataOffset, $payload.LongLength)
$sha1Algorithm = [Security.Cryptography.SHA1]::Create()
try {
    $sha1 = $sha1Algorithm.ComputeHash($payload)
} finally {
    $sha1Algorithm.Dispose()
}
[Array]::Copy($sha1, 0, $pakBytes, $cursor + 28, $sha1.LongLength)
[IO.File]::WriteAllBytes($outputPath, $pakBytes)

$listed = & $repak list $outputPath
if ($LASTEXITCODE -ne 0 -or $listed -notcontains 'Client/Content/Aki/JavaScript/Game/Module/Debug/View/LoginDebugView.js') {
    throw 'Built PAK verification failed'
}

if ((Get-Item -LiteralPath $outputPath).Length -ne (Get-Item -LiteralPath $sourcePath).Length) {
    throw 'In-place patched PAK length differs from the base PAK'
}

Write-Output "Built client patch: $outputPath"
