# Makes the key every version of the app is signed with. Run it once. The password is made here, never shown, and kept in the .properties file beside the key.
$ErrorActionPreference = 'Stop'
$dir = Join-Path (Split-Path $PSScriptRoot) 'key'
$key = Join-Path $dir 'removephoneads.p12'
$file = Join-Path $dir 'removephoneads.properties'
if ((Test-Path $key) -or (Test-Path $file)) { Write-Host 'Key pehle se maujood hai. Kuch nahi badla.'; exit 1 }
$keytool = @("$env:JAVA_HOME\bin\keytool.exe", "$env:LOCALAPPDATA\Android\jdk17\bin\keytool.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $keytool) { Write-Host 'keytool nahi mila.'; exit 1 }
# 32 random letters and digits; nobody has to type or remember them.
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$bytes = New-Object byte[] 32
$random.GetBytes($bytes)
$letters = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
$a = -join ($bytes | ForEach-Object { $letters[$_ % $letters.Length] })
New-Item -ItemType Directory -Force $dir | Out-Null
$env:RPA_PASS = $a
try {
    & $keytool -genkeypair -storetype PKCS12 -keystore $key -storepass:env RPA_PASS -alias release -keyalg RSA -keysize 4096 -validity 10950 -dname 'CN=Husnexa'
    if ($LASTEXITCODE -ne 0) { throw 'keytool' }
} finally { Remove-Item Env:RPA_PASS }
[IO.File]::WriteAllText($file, "storeFile=$($key.Replace('\', '/'))`npassword=$a`n")
Write-Host "Key ban gayi. In do files ki copy USB mein rakhein, kisi ko na dein:`n$key`n$file"
