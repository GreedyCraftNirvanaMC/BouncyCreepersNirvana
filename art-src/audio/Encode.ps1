param(
    [Parameter(Mandatory)]
    [string]$Render
)

$ErrorActionPreference = 'Stop'
$inputFile = (Resolve-Path -LiteralPath $Render).Path
$destination = Join-Path $PSScriptRoot '../../src/main/resources/assets/bouncy_creepersnirvana/sounds'
New-Item -ItemType Directory -Force -Path $destination | Out-Null

# REAPER 工程中各段相隔两秒。去掉段间空白，并给有损编码保留峰值余量。
$clips = [ordered]@{ boing = '0.56'; hurt = '0.33'; death = '0.96'; inflate = '1.45'; popping = '0.82' }
$start = 0
foreach ($clip in $clips.GetEnumerator()) {
    $file = Join-Path $destination "bouncy_creeper_$($clip.Key).ogg"
    ffmpeg -v error -y -ss $start -t $clip.Value -i $inputFile -map_metadata -1 -ac 1 -ar 48000 -af volume=-2dB -c:a libvorbis -q:a 5 $file
    if ($LASTEXITCODE -ne 0) {
        throw "Could not encode $file"
    }
    $start += 2
}
