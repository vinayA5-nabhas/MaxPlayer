# Generates a permanent Android release keystore for Max Player (keeps updates working without uninstalling)
# Do NOT commit maxplayer-release.keystore to Git (it is ignored by .gitignore).

param(
    [string]$Password = "MaxPlayerReleaseKey2027",
    [string]$Alias = "maxplayer"
)

$ErrorActionPreference = "Stop"
$keystorePath = Join-Path (Get-Location) "maxplayer-release.keystore"

if (Test-Path $keystorePath) {
    Write-Host "Keystore already exists at: $keystorePath" -ForegroundColor Yellow
} else {
    Write-Host "Generating permanent 2048-bit RSA keystore..." -ForegroundColor Cyan
    keytool -genkeypair -v `
        -keystore $keystorePath `
        -alias $Alias `
        -keyalg RSA -keysize 2048 -validity 10000 `
        -storepass $Password -keypass $Password `
        -dname "CN=MaxPlayer,OU=Android,O=MaxPlayer,L=Hyderabad,ST=Telangana,C=IN"
}

$bytes = [System.IO.File]::ReadAllBytes($keystorePath)
$base64 = [Convert]::ToBase64String($bytes)
$b64File = Join-Path (Get-Location) "KEYSTORE_BASE64.txt"
Set-Content -Path $b64File -Value $base64 -NoNewline

try {
    Set-Clipboard -Value $base64
    Write-Host "`nKEYSTORE_BASE64 has been copied to your clipboard!" -ForegroundColor Green
} catch {
    Write-Host "`nKEYSTORE_BASE64 saved to: $b64File" -ForegroundColor Green
}

Write-Host "`nAdd these 4 Repository Secrets on GitHub:" -ForegroundColor Cyan
Write-Host "https://github.com/vinayA5-nabhas/MaxPlayer/settings/secrets/actions`n"
Write-Host "  1. KEYSTORE_BASE64   -> (copied to clipboard / saved in KEYSTORE_BASE64.txt)"
Write-Host "  2. KEYSTORE_PASSWORD -> $Password"
Write-Host "  3. KEY_ALIAS         -> $Alias"
Write-Host "  4. KEY_PASSWORD      -> $Password"
Write-Host "`nIMPORTANT: Keep maxplayer-release.keystore backed up safely and delete KEYSTORE_BASE64.txt after adding the secret." -ForegroundColor Yellow
