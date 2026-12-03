# scripts/register-backend-task.ps1 — 스테이징 PC에서 사람이 한 번만 실행: 백엔드를 실행할 작업 스케줄러 작업을 등록한다 (7주차 Step 7-1, D-21)
# 관리자 PowerShell에서:
#   powershell -ExecutionPolicy Bypass -File .\scripts\register-backend-task.ps1 -Root C:\eduhub-staging\backend -User <러너 서비스 계정>
# PC가 켜지면 자동으로 시작하고, 죽으면 1분 뒤 다시 시작한다(3번). 배포 스크립트(deploy-backend.ps1)는 이 작업을 멈추고(Stop) 켠다(Start).
# 메시지는 영어로 쓴다 (Windows PowerShell 5.1). 이 파일은 BOM 있는 UTF-8로 저장한다
param(
    [string]$Root,                                           # 기본: 프로젝트 루트의 run\backend. 스테이징: C:\eduhub-staging\backend
    [string]$TaskName = 'EduHubBackend',
    [string]$JavaExe,                                        # 기본: PATH의 java.exe (JDK 21 이상)
    [string]$SpringProfile = 'staging',
    [Parameter(Mandatory = $true)][string]$User              # self-hosted runner 서비스와 같은 계정을 권장. 비밀번호 없는 PC는 SYSTEM (러너 서비스도 로컬 시스템 계정)
)
$ErrorActionPreference = 'Stop'
# Windows PowerShell 5.1은 [Parameter()]가 있는 스크립트의 param 기본값 계산 때 $PSScriptRoot가 비어 있으므로 본문에서 정한다
if (-not $Root) { $Root = Join-Path $PSScriptRoot '..\run\backend' }
if (-not $JavaExe) {
    $java = Get-Command java.exe -ErrorAction SilentlyContinue
    if (-not $java) { throw 'java.exe not found on PATH. Install JDK 21 for all users (system PATH) or pass -JavaExe.' }
    $JavaExe = $java.Source
}
$Root = (New-Item -ItemType Directory -Force -Path $Root).FullName
New-Item -ItemType Directory -Force -Path (Join-Path $Root 'releases'), (Join-Path $Root 'logs'), (Join-Path $Root 'config') | Out-Null

# 작업 폴더를 $Root로: Spring Boot가 $Root\config\application.properties(배포 스크립트가 쓴다)를 읽는다
$argLine = "-jar `"$Root\current.jar`" --spring.profiles.active=$SpringProfile --logging.file.name=`"$Root\logs\eduhub.log`""
$action = New-ScheduledTaskAction -Execute $JavaExe -Argument $argLine -WorkingDirectory $Root
$trigger = New-ScheduledTaskTrigger -AtStartup
$settings = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -MultipleInstances IgnoreNew `
    -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1)
# 내장 서비스 계정(SYSTEM, NETWORK SERVICE, LOCAL SERVICE)은 비밀번호 없이 등록한다.
# Windows 로그인 비밀번호가 없는 계정은 작업·서비스 계정으로 쓸 수 없으므로 이 경우 SYSTEM을 쓴다 (러너 서비스도 로컬 시스템 계정으로)
$builtin = @('SYSTEM', 'NT AUTHORITY\SYSTEM', 'NETWORK SERVICE', 'NT AUTHORITY\NETWORK SERVICE', 'LOCAL SERVICE', 'NT AUTHORITY\LOCAL SERVICE')
if ($builtin -contains $User.ToUpper()) {
    $principal = New-ScheduledTaskPrincipal -UserId $User -LogonType ServiceAccount -RunLevel Limited
    Register-ScheduledTask -TaskName $TaskName -Action $action -Trigger $trigger -Settings $settings `
        -Principal $principal -Force | Out-Null
} else {
    $cred = Get-Credential -UserName $User -Message "Password of the account that runs the task ($User)"
    Register-ScheduledTask -TaskName $TaskName -Action $action -Trigger $trigger -Settings $settings `
        -User $cred.UserName -Password $cred.GetNetworkCredential().Password -RunLevel Limited -Force | Out-Null
}
Write-Host "Registered task '$TaskName': $JavaExe $argLine (working directory $Root)"
Write-Host 'No jar yet: deploy the first version with deploy-backend.ps1 -Jar ... (or the Deploy backend workflow).'
