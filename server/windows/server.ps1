# Сервер «Замок на замок». Запускается двойным щелчком по START.bat.
# Сам скачивает Java 25, сервер Paper и свежую версию игры. Всё лежит в этой папке, удалить её достаточно,
# чтобы от сервера не осталось следа. Одно исключение про Java описано ниже.
param([switch]$AcceptEula, [switch]$NoUpdate)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Set-Location -LiteralPath $PSScriptRoot

$minecraft = '26.3'
$agent = 'td-minecraft/1.0 (https://github.com/StasBokhan/td-minecraft)'
$game = 'https://raw.githubusercontent.com/StasBokhan/td-minecraft/dist'

# Java не запускается, если в пути к ней есть русские буквы. Тогда она лежит отдельно, в C:\ProgramData\td-java.
$javaHome = if ($PSScriptRoot -match '[^\x00-\x7F]') { Join-Path $env:ProgramData 'td-java' } else { Join-Path $PSScriptRoot 'java' }

function Say([string]$text, [string]$color = 'Gray') { Write-Host $text -ForegroundColor $color }

function Save-File([string]$url, [string]$to) {
    Invoke-WebRequest -Uri $url -OutFile "$to.part" -UserAgent $agent -UseBasicParsing
    Move-Item -LiteralPath "$to.part" -Destination $to -Force
}

# Пробует ссылки по очереди: если один сайт не отдаёт файл, берём его с другого
function Save-Any([string[]]$urls, [string]$to) {
    foreach ($url in $urls) {
        try { Save-File $url $to; return }
        catch {
            $fail = $_
            Say "$(([uri]$url).Host) не отдаёт файл ($($_.Exception.Message)), пробую дальше..." 'DarkYellow'
        }
    }
    throw $fail
}

function Test-Java([string]$exe) {
    if (-not (Test-Path -LiteralPath $exe)) { return $false }
    $ErrorActionPreference = 'SilentlyContinue'
    return ((& $exe --version 2>$null) -join ' ') -match '^\w+ 25\b'
}

Say ''
Say '  ЗАМОК НА ЗАМОК' 'Yellow'
Say ''

try {
    if (Get-NetTCPConnection -LocalPort 25565 -State Listen -ErrorAction SilentlyContinue) { throw 'Сервер уже запущен в другом окне. Закрой его и попробуй снова.' }

    # Java 25: сначала своя, потом установленная, иначе скачиваем
    $java = Join-Path $javaHome 'bin\java.exe'
    if (-not (Test-Java $java)) {
        $have = Get-Command java.exe -ErrorAction SilentlyContinue
        if ($have -and (Test-Java $have.Source)) { $java = $have.Source }
        else {
            Say 'Скачиваю Java 25, это около 50 МБ и только один раз...'
            $github = 'https://github.com/adoptium/temurin25-binaries/releases/download'
            Save-Any @(
                'https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jre/hotspot/normal/eclipse'
                "$github/jdk-25.0.5.1%2B2/OpenJDK25U-jre_x64_windows_hotspot_25.0.5.1_2.zip"
                "$github/jdk-25.0.3%2B9/OpenJDK25U-jre_x64_windows_hotspot_25.0.3_9.zip"
            ) 'java.zip'
            foreach ($d in $javaHome, "$javaHome.tmp") { if (Test-Path -LiteralPath $d) { Remove-Item -LiteralPath $d -Recurse -Force } }
            Add-Type -AssemblyName System.IO.Compression.FileSystem
            [IO.Compression.ZipFile]::ExtractToDirectory((Join-Path $PSScriptRoot 'java.zip'), "$javaHome.tmp")
            Move-Item -LiteralPath (Get-ChildItem -LiteralPath "$javaHome.tmp" -Directory | Select-Object -First 1).FullName -Destination $javaHome
            Remove-Item -LiteralPath "$javaHome.tmp" -Recurse -Force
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
            $new, $hash = "$(Invoke-RestMethod -Uri "$game/version.txt" -UserAgent $agent -UseBasicParsing)".Trim() -split '\s+'
            $old = if (Test-Path 'game.version') { (Get-Content 'game.version' -Raw).Trim() } else { '' }
            if ($new -ne $old -or -not (Test-Path 'plugins\TowerDefence.jar')) {
                Say "Обновляю игру до версии $new..."
                Save-File "$game/TowerDefence.jar" 'game.new.jar'
                if ((Get-FileHash 'game.new.jar' -Algorithm SHA256).Hash -ne $hash) { throw 'Файл игры скачался не целиком' }
                Move-Item 'game.new.jar' 'plugins\TowerDefence.jar' -Force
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
            Say 'Нажми Y, если принимаешь, или N, чтобы выйти.' 'Yellow'
            do { $key = $Host.UI.RawUI.ReadKey('NoEcho,IncludeKeyDown').VirtualKeyCode } until ($key -in 89, 78)
            if ($key -eq 78) { exit 1 }
        }
        Set-Content 'eula.txt' 'eula=true' -Encoding ASCII
    }

    $ram = [math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB)
    $heap = if ($ram -ge 12) { 3 } else { 2 }
    $lan = Get-NetIPConfiguration -ErrorAction SilentlyContinue | Where-Object { $_.IPv4DefaultGateway } | ForEach-Object { $_.IPv4Address.IPAddress } | Select-Object -First 1

    Say ''
    Say 'Сервер запускается. Когда внизу появится строка Done, заходи:' 'Green'
    Say "  1. В лаунчере выбери версию $minecraft." 'Green'
    Say '  2. Сетевая игра, Прямое подключение, адрес localhost.' 'Green'
    if ($lan) { Say "  Друзьям в той же сети Wi-Fi: адрес $lan" 'Green' }
    Say 'Чтобы выключить сервер, напиши здесь stop и нажми Enter.' 'Green'
    Say ''

    & $java "-Xms1G" "-Xmx$($heap)G" '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' '--enable-native-access=ALL-UNNAMED' '-jar' 'paper.jar' 'nogui'
    Say ''
    Say 'Сервер выключен.' 'Gray'
} catch {
    Say ''
    Say "Не получилось: $($_.Exception.Message)" 'Red'
    Say 'Проверь интернет и запусти START.bat ещё раз. Если не помогло, пришли Клоду снимок этого окна.' 'Red'
    exit 1
}
