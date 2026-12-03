param(
    [Parameter(Mandatory = $true)]
    [string]$SourcePak,

    [Parameter(Mandatory = $true)]
    [string]$Destination
)

$ErrorActionPreference = 'Stop'

$entries = @(
    'Client/Config/Kuro/KuroPublicConfig.ini',
    'Client/Content/Aki/JavaScript/Game/KuroSdk/KuroSdkDefine.js',
    'Client/Content/Aki/JavaScript/Game/Manager/PakManager.js',
    'Client/Content/Aki/JavaScript/Launcher/BaseConfig/BaseDefine.js',
    'Client/Content/Aki/JavaScript/Launcher/BaseConfig/BaseConfigController.js',
    'Client/Plugins/TpSafe/Config/DefaultTpSafe.ini',
    'Client/Content/Aki/JavaScript/Launcher/HotPatchKuroSdk/LauncherSdk.js',
    'Client/Content/Aki/JavaScript/Game/Module/Debug/View/LoginDebugView.js'
)

$sourcePath = (Resolve-Path -LiteralPath $SourcePak).Path
$destinationPath = [IO.Path]::GetFullPath($Destination)
$bytes = [IO.File]::ReadAllBytes($sourcePath)
$cursor = 0L

for ($index = 0; $index -lt $entries.Count; $index++) {
    if ($cursor + 53 -gt $bytes.LongLength) {
        throw "Unexpected end of PAK before entry $index"
    }

    $storedOffset = [BitConverter]::ToInt64($bytes, [int]$cursor)
    $storedSize = [BitConverter]::ToInt64($bytes, [int]($cursor + 8))
    $uncompressedSize = [BitConverter]::ToInt64($bytes, [int]($cursor + 16))
    $compressionMethod = [BitConverter]::ToInt32($bytes, [int]($cursor + 24))
    $encrypted = $bytes[$cursor + 48]
    $compressionBlocks = [BitConverter]::ToInt32($bytes, [int]($cursor + 49))

    if ($storedOffset -ne 0 -or
        $storedSize -le 0 -or
        $storedSize -ne $uncompressedSize -or
        $compressionMethod -ne 0 -or
        $encrypted -ne 0 -or
        $compressionBlocks -ne 0) {
        throw "Unsupported entry layout at index $index"
    }

    $dataOffset = $cursor + 53
    if ($dataOffset + $storedSize -gt $bytes.LongLength) {
        throw "Entry $index exceeds PAK length"
    }

    $target = Join-Path $destinationPath $entries[$index]
    $parent = Split-Path -Parent $target
    [IO.Directory]::CreateDirectory($parent) | Out-Null
    $payload = New-Object byte[] ([int]$storedSize)
    [Array]::Copy($bytes, $dataOffset, $payload, 0, $storedSize)
    [IO.File]::WriteAllBytes($target, $payload)
    $cursor = $dataOffset + $storedSize
}

Write-Output "Extracted $($entries.Count) client patch files to $destinationPath"
