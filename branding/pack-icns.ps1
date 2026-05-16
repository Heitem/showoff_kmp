param(
    [string]$TmpDir,
    [string]$IcnsPath
)

function WriteBE32 {
    param($bw, [uint32]$v)
    $bw.Write([byte](($v -shr 24) -band 0xFF))
    $bw.Write([byte](($v -shr 16) -band 0xFF))
    $bw.Write([byte](($v -shr 8) -band 0xFF))
    $bw.Write([byte]($v -band 0xFF))
}

function WriteType {
    param($bw, [string]$t)
    foreach ($ch in $t.ToCharArray()) {
        $bw.Write([byte][int]$ch)
    }
}

$entries = @(
    @{Type='icp4'; Size=16},
    @{Type='icp5'; Size=32},
    @{Type='icp6'; Size=64},
    @{Type='ic07'; Size=128},
    @{Type='ic08'; Size=256},
    @{Type='ic09'; Size=512},
    @{Type='ic10'; Size=1024}
)

foreach ($e in $entries) {
    $e.Bytes = [System.IO.File]::ReadAllBytes("$TmpDir\icon-$($e.Size).png")
    $e.EntryLen = 8 + $e.Bytes.Length
}

$totalEntries = 0
foreach ($e in $entries) { $totalEntries += $e.EntryLen }
$total = 8 + $totalEntries

$ms = New-Object System.IO.MemoryStream
$bw = New-Object System.IO.BinaryWriter($ms)

WriteType $bw 'icns'
WriteBE32 $bw ([uint32]$total)

foreach ($e in $entries) {
    WriteType $bw $e.Type
    WriteBE32 $bw ([uint32]$e.EntryLen)
    $bw.Write($e.Bytes)
}

$bw.Flush()
[System.IO.File]::WriteAllBytes($IcnsPath, $ms.ToArray())
$bw.Dispose()
$ms.Dispose()

Write-Output "ICNS -> $((Get-Item $IcnsPath).Length) bytes"
