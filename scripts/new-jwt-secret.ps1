# scripts/new-jwt-secret.ps1 — EDUHUB_JWT_SECRET 값(Base64, 디코드 결과 32바이트 이상)을 만든다 (7주차 Step 7-1, D-15, D-21)
# 사용:
#   .\scripts\new-jwt-secret.ps1                         # 무작위 48바이트 (권장)
#   .\scripts\new-jwt-secret.ps1 -Text "원하는 문자열"     # 원하는 문자열을 UTF-8로 인코딩 (32바이트 이상, 연습용)
#   .\scripts\new-jwt-secret.ps1 -Bytes 64                # 무작위 길이 바꾸기
#   .\scripts\new-jwt-secret.ps1 | Set-Clipboard          # 결과를 바로 클립보드로
# 결과는 GitHub staging Environment 시크릿 EDUHUB_JWT_SECRET에 넣는다. 파일이나 저장소에 저장하지 않는다 (NFR-03)
# 메시지는 영어로 쓴다 (Windows PowerShell 5.1). 이 파일은 BOM 있는 UTF-8로 저장한다
param(
    [string]$Text,
    [ValidateRange(32, 512)][int]$Bytes = 48
)
$ErrorActionPreference = 'Stop'

if ($PSBoundParameters.ContainsKey('Text')) {
    $raw = [System.Text.Encoding]::UTF8.GetBytes($Text)
    if ($raw.Length -lt 32) {
        throw "The text is $($raw.Length) bytes. It must be at least 32 bytes (e.g. 32+ ASCII characters)."
    }
    Write-Warning 'A human-chosen text is easier to guess than random bytes. Use it only for practice.'
} else {
    $raw = New-Object byte[] $Bytes
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($raw)                     # 암호학적으로 안전한 난수 (Get-Random은 쓰지 않는다)
    $rng.Dispose()
}

$secret = [Convert]::ToBase64String($raw)
$decoded = [Convert]::FromBase64String($secret).Length   # 백엔드와 같은 방식으로 되돌려 확인
Write-Host "Decoded length: $decoded bytes (must be >= 32)"
$secret                                       # 이 한 줄을 복사해 GitHub Environment secret에 넣는다
