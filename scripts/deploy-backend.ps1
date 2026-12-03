# scripts/deploy-backend.ps1 — 백엔드 jar를 스테이징 PC에 배포(교체)하거나 되돌린다 (7주차 Step 7-2, D-21, Windows PowerShell 5.1 이상)
# 사용:
#   .\scripts\deploy-backend.ps1 -Root C:\eduhub-staging\backend -Jar <eduhub-<버전>.jar>   새 버전 배포
#   .\scripts\deploy-backend.ps1 -Root C:\eduhub-staging\backend -Rollback                  직전 버전으로 (한 단계)
#   .\scripts\deploy-backend.ps1 -Root C:\eduhub-staging\backend -Version <버전>             보관된 특정 버전으로 (두 단계 이상 전)
# 백엔드는 작업 스케줄러 작업(register-backend-task.ps1로 한 번 등록)이 <Root>\current.jar를 실행한다.
# 메시지는 영어로 쓴다 (러너가 실행하는 Windows PowerShell 5.1에서 한글이 깨지지 않게). 이 파일은 BOM 있는 UTF-8로 저장한다
param(
    [string]$Jar,
    [switch]$Rollback,
    [string]$Version,
    [string]$Root,                                                 # 기본: 프로젝트 루트의 run\backend. 스테이징: C:\eduhub-staging\backend
    [string]$TaskName = 'EduHubBackend',
    [string]$HealthUrl = 'http://localhost:8080/api/health',
    [int]$Keep = 5                                                 # releases에 남길 버전 수
)
$ErrorActionPreference = 'Stop'
# Windows PowerShell 5.1은 param 기본값 계산 때 $PSScriptRoot가 비어 있을 수 있어 본문에서 정한다
if (-not $Root) { $Root = Join-Path $PSScriptRoot '..\run\backend' }
$releases = Join-Path $Root 'releases'
$current = Join-Path $Root 'current.jar'
$cfg = Join-Path $Root 'config\application.properties'
New-Item -ItemType Directory -Force -Path $releases, (Join-Path $Root 'logs'), (Join-Path $Root 'config') | Out-Null

function Read-Mark([string]$Name) { $f = Join-Path $Root $Name; if (Test-Path $f) { (Get-Content $f -Raw).Trim() } else { '' } }
function Write-Mark([string]$Name, [string]$Value) {
    $f = Join-Path $Root $Name
    if ($Value) { Set-Content -Path $f -Value $Value -Encoding ASCII } elseif (Test-Path $f) { Remove-Item $f }
}
function Release-Path([string]$Ver) { Join-Path $releases "eduhub-$Ver.jar" }
function Test-Up { try { (Invoke-WebRequest -UseBasicParsing -TimeoutSec 3 $HealthUrl).StatusCode -eq 200 } catch { $false } }

# 배포 파이프라인이 staging 환경의 비밀 값을 넘겨주면 설정 파일로 쓴다 (없으면 기존 파일 그대로).
# 작업 폴더가 <Root>라서 Spring Boot가 <Root>\config\application.properties를 자동으로 읽는다.
# 파일 내용은 화면·로그에 출력하지 않는다 (NFR-03)
function Write-Config {
    if (-not $env:EDUHUB_JWT_SECRET) { return }
    if (Test-Path $cfg) { Copy-Item $cfg "$cfg.prev" -Force }     # 실패하면 되돌리도록 이전 파일을 남긴다
    # application-staging.yml의 ${DB_URL} 같은 변수를 이 파일이 채운다. 넘어온 값만 쓴다 (빈 값은 기본값을 덮어 기동 실패)
    # properties 형식이라 \ 는 \\ 로 (C:\eduhub-staging\web 같은 경로)
    $lines = foreach ($k in 'DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'EDUHUB_JWT_SECRET', 'EDUHUB_WEB_ROOT') {
        $v = [Environment]::GetEnvironmentVariable($k)
        if ($v) { "$k=$($v -replace '\\', '\\')" }
    }
    # BOM 없는 UTF-8로 쓴다. Windows PowerShell 5.1의 Set-Content -Encoding UTF8은 파일 앞에 BOM을 붙이고,
    # 그러면 Spring Boot가 첫 줄의 키(DB_URL)를 읽지 못해 기동에 실패한다
    $cfgPath = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($cfg)   # .NET은 상대 경로를 다르게 해석하므로 절대 경로로
    [System.IO.File]::WriteAllLines($cfgPath, [string[]]$lines, (New-Object System.Text.UTF8Encoding $false))
}

# 실행 중인 백엔드를 멈추고 <Ver>의 jar로 바꿔 다시 켠다. 성공하면 $true
function Switch-To([string]$Ver) {
    $jarPath = Release-Path $Ver
    if (-not (Test-Path $jarPath)) { throw "No kept release for this version: $jarPath" }
    Stop-ScheduledTask -TaskName $TaskName
    for ($i = 0; (Test-Up) -and $i -lt 30; $i++) { Start-Sleep 1 }   # 이전 프로세스가 끝날 때까지
    if (Test-Up) { throw "Backend did not stop (check whether a process other than task '$TaskName' is using port 8080)" }
    for ($i = 1; $i -le 10; $i++) {                                  # Windows가 jar를 잠깐 잠그고 있을 수 있다
        try { Copy-Item $jarPath $current -Force; break } catch { if ($i -eq 10) { throw }; Start-Sleep 1 }
    }
    Start-ScheduledTask -TaskName $TaskName
    for ($i = 0; $i -lt 120; $i++) {
        if (Test-Up) { return $true }
        # 프로세스가 이미 끝났으면(잘못된 jar, 설정 오류) 기다리지 않고 실패
        if ($i -ge 5 -and (Get-ScheduledTask -TaskName $TaskName).State -ne 'Running') { return $false }
        Start-Sleep 1
    }
    return $false
}

function Log([string]$Text) {
    Add-Content -Path (Join-Path $Root 'deploy-history.log') -Value "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') $Text" -Encoding UTF8
    Write-Host $Text
}

$old = Read-Mark 'current.txt'
if ($Rollback) {
    $target = Read-Mark 'previous.txt'
    if (-not $target) { throw 'No previous version to roll back to (rollback goes back one step only; use -Version <version> for older ones)' }
} elseif ($Version) {
    $target = $Version
} else {
    if (-not $Jar -or -not (Test-Path $Jar)) { throw "Jar to deploy not found: $Jar" }
    $name = Split-Path $Jar -Leaf
    if ($name -notmatch '^eduhub-(.+)\.jar$') { throw "Jar name must be eduhub-<version>.jar: $name" }
    $target = $Matches[1]
    Copy-Item $Jar (Release-Path $target) -Force
}

Write-Config
if (Switch-To $target) {
    Write-Mark 'current.txt' $target
    if ($Rollback) { Write-Mark 'previous.txt' ''; Write-Mark 'broken.txt' $old }   # 롤백은 한 단계만
    else { Write-Mark 'broken.txt' ''; if ($old -and $old -ne $target) { Write-Mark 'previous.txt' $old } }
    Log "Deployed: $target (previous: $(if ($old) { $old } else { 'none' }))$(if ($Rollback) { ' [rollback]' })"
} else {
    Write-Mark 'broken.txt' $target
    if ($old -and $old -ne $target) {
        Log "FAILED: $target did not answer $HealthUrl, restoring $old. Log: $Root\logs\eduhub.log"
        if ($env:EDUHUB_JWT_SECRET -and (Test-Path "$cfg.prev")) { Copy-Item "$cfg.prev" $cfg -Force }   # 설정도 이전 것으로
        if (-not (Switch-To $old)) { Log "Restored $old does not answer either. Follow the manual steps in docs/runbook.md" }
    } else {
        Log "FAILED: $target did not answer $HealthUrl (no previous version to restore). Log: $Root\logs\eduhub.log"
    }
    exit 1
}

# 오래된 버전 정리: 최근 $Keep개와 현재·직전 버전은 남긴다
$protect = @((Read-Mark 'current.txt'), (Read-Mark 'previous.txt')) | Where-Object { $_ } | ForEach-Object { "eduhub-$_.jar" }
Get-ChildItem $releases -Filter 'eduhub-*.jar' | Sort-Object LastWriteTime -Descending |
    Select-Object -Skip $Keep | Where-Object { $protect -notcontains $_.Name } | Remove-Item
