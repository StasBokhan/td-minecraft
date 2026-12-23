# Сервер «Замок на замок». Запускается двойным щелчком по START.bat.
# Сам скачивает Java 25, сервер Paper и свежую версию игры, больше ничего на компьютере не меняет:
# всё лежит в этой папке, удалить её достаточно, чтобы от сервера не осталось следа.
param([switch]$AcceptEula, [switch]$NoUpdate)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Set-Location -LiteralPath $PSScriptRoot

$minecraft = '26.3'
$agent = 'td-minecraft/1.0 (https://github.com/StasBokhan/td-minecraft)'
$game = 'https://raw.githubusercontent.com/StasBokhan/td-minecraft/dist'

function Say([string]$text, [string]$color = 'Gray') { Write-Host $text -ForegroundColor $color }

function Save-File([string]$url, [string]$to) {
    Invoke-WebRequest -Uri $url -OutFile "$to.part" -UserAgent $agent -UseBasicParsing
    Move-Item -LiteralPath "$to.part" -Destination $to -Force
}

function Test-Java([string]$exe) {
    if (-not (Test-Path -LiteralPath $exe)) { return $false }
    $v = (cmd /c "`"$exe`" -version 2>&1") -join ' '
    return ($v -match 'version "(\d+)') -and ([int]$Matches[1] -ge 25)
}

Say ''
Say '  ЗАМОК НА ЗАМОК' 'Yellow'
Say ''

try {
    # Java 25: сначала своя из этой папки, потом установленная, иначе скачиваем
    $java = Join-Path $PSScriptRoot 'java\bin\java.exe'
    if (-not (Test-Java $java)) {
        $have = Get-Command java.exe -ErrorAction SilentlyContinue
        if ($have -and (Test-Java $have.Source)) { $java = $have.Source }
        else {
            Say 'Скачиваю Java 25, это около 50 МБ и только один раз...'
            Save-File 'https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jre/hotspot/normal/eclipse' 'java.zip'
            foreach ($d in 'java', 'java.tmp') { if (Test-Path $d) { Remove-Item $d -Recurse -Force } }
            Expand-Archive -LiteralPath 'java.zip' -DestinationPath 'java.tmp'
            Move-Item -LiteralPath (Get-ChildItem 'java.tmp' -Directory | Select-Object -First 1).FullName -Destination 'java'
            Remove-Item 'java.tmp' -Recurse -Force
            Remove-Item 'java.zip' -Force
        }
    }

    # Сервер Paper: последняя стабильная сборка
    try {
        $builds = Invoke-RestMethod -Uri "https://fill.papermc.io/v3/projects/paper/versions/$minecraft/builds" -UserAgent $agent -UseBasicParsing
        $build = $builds | Where-Object { $_.channel -eq 'STABLE' } | Select-Object -First 1
        $file = $build.downloads.'server:default'
        $old = if (Test-Path 'paper.version') { (Get-Content 'paper.version' -Raw).Trim() } else { '' }
        if (-not (Test-Path 'paper.jar') -or $old -ne "$($build.id)") {
            Say "Скачиваю сервер Paper $minecraft, сборка $($build.id)..."
            Save-File $file.url 'paper.new.jar'
            if ((Get-FileHash 'paper.new.jar' -Algorithm SHA256).Hash -ne $file.checksums.sha256) { throw 'Файл сервера скачался с ошибкой. Запусти ещё раз.' }
            Move-Item 'paper.new.jar' 'paper.jar' -Force
            Set-Content 'paper.version' $build.id -Encoding ASCII
        }
    } catch {
        if (-not (Test-Path 'paper.jar')) { throw }
        Say 'Не получилось проверить обновления Paper, запускаю то, что есть.' 'DarkYellow'
    }

    # Сама игра
    New-Item -ItemType Directory -Force 'plugins' | Out-Null
    if (-not $NoUpdate) {
        try {
            $new = ((Invoke-WebRequest -Uri "$game/version.txt" -UserAgent $agent -UseBasicParsing).Content).ToString().Trim()
            $old = if (Test-Path 'game.version') { (Get-Content 'game.version' -Raw).Trim() } else { '' }
            if ($new -ne $old -or -not (Test-Path 'plugins\TowerDefence.jar')) {
                Say "Обновляю игру до версии $new..."
                Save-File "$game/TowerDefence.jar" 'plugins\TowerDefence.jar'
                Set-Content 'game.version' $new -Encoding ASCII
            }
        } catch {
            if (-not (Test-Path 'plugins\TowerDefence.jar')) { throw }
            Say 'Не получилось проверить обновления игры, запускаю то, что есть.' 'DarkYellow'
        }
    }

    # Лицензия Minecraft: спрашиваем один раз
    if (-not (Test-Path 'eula.txt') -or -not (Select-String -Path 'eula.txt' -Pattern '^eula=true' -Quiet)) {
        if (-not $AcceptEula) {
            Say ''
            Say 'Чтобы запустить сервер, нужно принять лицензию Minecraft: https://aka.ms/MinecraftEULA' 'Yellow'
            Say 'Нажми Y, если принимаешь. Любая другая клавиша закроет окно.' 'Yellow'
            if ($Host.UI.RawUI.ReadKey('NoEcho,IncludeKeyDown').VirtualKeyCode -ne 89) { exit 1 }
        }
        Set-Content 'eula.txt' 'eula=true' -Encoding ASCII
    }

    $ram = [math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB)
    $heap = if ($ram -ge 14) { 4 } elseif ($ram -ge 8) { 3 } else { 2 }
    $lan = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue | Where-Object { $_.PrefixOrigin -in 'Dhcp', 'Manual' -and $_.IPAddress -notlike '169.254.*' } | Select-Object -First 1

    Say ''
    Say 'Сервер запускается. Когда внизу появится строка Done, заходи:' 'Green'
    Say "  1. В лаунчере выбери версию $minecraft." 'Green'
    Say '  2. Сетевая игра, Прямое подключение, адрес localhost.' 'Green'
    if ($lan) { Say "  Друзьям в той же сети Wi-Fi: адрес $($lan.IPAddress)" 'Green' }
    Say 'Чтобы выключить сервер, напиши здесь stop и нажми Enter.' 'Green'
    Say ''

    & $java "-Xms$($heap)G" "-Xmx$($heap)G" '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' '--enable-native-access=ALL-UNNAMED' '-jar' 'paper.jar' 'nogui'
    Say ''
    Say 'Сервер выключен.' 'Gray'
} catch {
    Say ''
    Say "Не получилось: $($_.Exception.Message)" 'Red'
    Say 'Проверь интернет и запусти START.bat ещё раз. Если не помогло, пришли Клоду снимок этого окна.' 'Red'
    exit 1
}
