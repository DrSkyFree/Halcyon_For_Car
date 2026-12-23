<#
.SYNOPSIS
    车机性能基线取证（一键剧本）。

.DESCRIPTION
    在车机（或模拟器）上采集一轮可比较的基线数据：
      1. 界面帧率 / 掉帧（dumpsys gfxinfo）
      2. GC 每秒回收量与次数
      3. 进程 CPU 占用
      4. 内存与堆占用
      5. 应用自身的帧统计与可视化帧率（UiPerf 日志）
    输出到一个时间戳目录，便于版本间对比。

.PARAMETER Package
    应用包名，默认车机版 com.ella.music.car。

.PARAMETER Serial
    ADB 设备号；不赋值则自动选第一个在线设备。

.PARAMETER DurationSeconds
    每个场景的采样时长（秒），默认 20。

.PARAMETER OutputDir
    输出目录；默认在当前目录下的 perf-probe-<时间戳> 文件夹。

.EXAMPLE
    pwsh -File tools/car-perf-probe.ps1 -Serial emulator-5554
#>
param(
    [string]$Package = "com.ella.music.car",
    [string]$Serial = "",
    [int]$DurationSeconds = 20,
    [string]$OutputDir = ""
)

$ErrorActionPreference = "Stop"

function Invoke-Adb {
    # 参数用数组传入：直接写 -p / -d 等开头的参数会被 PowerShell 当成函数参数抦拿。
    param([Parameter(Mandatory = $true)][string[]]$AdbArgs)
    $output = & adb -s $Serial @AdbArgs 2>&1
    return ($output | Out-String)
}

# 自动选设备
if (-not $Serial) {
    $devices = & adb devices 2>&1 | Out-String
    $online = @($devices -split "`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ -and $_ -notmatch "^List of devices" -and $_ -match "\sdevice$" })
    if ($online.Count -eq 0) {
        Write-Error "没有在线的 ADB 设备。请先启动车机或模拟器。"
    }
    $Serial = ($online[0] -split "\s+")[0]
}

if (-not $OutputDir) {
    $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
    $OutputDir = Join-Path (Get-Location) "perf-probe-$stamp"
}
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

Write-Host "[车机基线] 设备=$Serial 包=$Package 时长=${DurationSeconds}s"
Write-Host "[车机基线] 输出目录 = $OutputDir"

$pkgPid = (Invoke-Adb @("shell", "pidof", $Package)).Trim()
if (-not $pkgPid) {
    Write-Error "应用 $Package 没有在运行。请先启动它并播放音乐。"
}
Write-Host "[车机基线] 进程 PID = $pkgPid"

function Save-Collect {
    param([string]$Name, [string]$Content)
    $path = Join-Path $OutputDir "$Name.txt"
    Set-Content -LiteralPath $path -Value $Content -Encoding UTF8
    Write-Host "[车机基线] 已保存 $Name.txt"
}

# 1) 帧统计：采样期间请在车机上播放音乐、滑动曲库、进播放页
Invoke-Adb @("shell", "dumpsys", "gfxinfo", $Package, "reset") | Out-Null
Write-Host "[车机基线] 请在这 ${DurationSeconds} 秒内播放音乐并滑动曲库..."
Start-Sleep -Seconds $DurationSeconds
Save-Collect -Name "gfxinfo" -Content (Invoke-Adb @("shell", "dumpsys", "gfxinfo", $Package))
Save-Collect -Name "gfxinfo-framestats" -Content (Invoke-Adb @("shell", "dumpsys", "gfxinfo", $Package, "framestats"))

# 2) GC：每次回收量与次数。
# 只取最后 3000 行：logcat -d 会把整个缓冲都倒出来，在调试版上会慢到几分钟。
$gc = Invoke-Adb @("logcat", "-d", "-t", "3000") | Select-String -Pattern "GC freed" | Select-Object -Last 80
Save-Collect -Name "gc" -Content ($gc | Out-String)

# 3) CPU；必须用 -b（batch），否则 top 会等待终端回复而卡住。
Save-Collect -Name "cpu" -Content (Invoke-Adb @("shell", "top", "-b", "-n", "1", "-p", $pkgPid))

# 4) 内存
Save-Collect -Name "meminfo" -Content (Invoke-Adb @("shell", "dumpsys", "meminfo", $Package))

# 5) 应用自身的帧统计（含 visFps）
$perf = Invoke-Adb @("logcat", "-d", "-t", "3000") | Select-String -Pattern "UiPerf" | Select-Object -Last 80
Save-Collect -Name "uiperf" -Content ($perf | Out-String)

Write-Host ""
Write-Host "[车机基线] 完成。重点看："
Write-Host "  gfxinfo.txt        总帧数 / Janky frames / 分位"
Write-Host "  uiperf.txt         fps / jank / visFps / heap / cpu（含 visFps 告警）"
Write-Host "  gc.txt             GC 次数与每次回收量"
Write-Host "  cpu.txt / meminfo.txt"
