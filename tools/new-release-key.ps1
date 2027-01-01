# Makes the key that release builds are signed with. Run it once.
# The key and its password stay on this PC, outside the repository. Back up that
# folder: without the key, no later release can be installed over an earlier one.
$ErrorActionPreference = 'Stop'

$folder = Join-Path $env:USERPROFILE '.nocturne'
$store = Join-Path $folder 'release.jks'
$details = Join-Path $folder 'signing.properties'
if ((Test-Path $store) -or (Test-Path $details)) {
    Write-Host "There is already a key in $folder. It has been left as it is."
    exit 1
}

# keytool comes with Java: the one the build is set to use, else JAVA_HOME's, else the PATH's.
$settings = Join-Path $PSScriptRoot '..\gradle.properties'
$named = Select-String -Path $settings -Pattern '^org\.gradle\.java\.home=(.+)$' | Select-Object -First 1
$homes = @($(if ($named) { $named.Matches[0].Groups[1].Value.Trim() }), $env:JAVA_HOME) | Where-Object { $_ }
$keytool = $homes | ForEach-Object { Join-Path $_ 'bin\keytool.exe' } | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $keytool) { $keytool = (Get-Command keytool).Source }

function Read-Password($prompt) {
    $secure = Read-Host $prompt -AsSecureString
    (New-Object System.Net.NetworkCredential('', $secure)).Password
}

$password = Read-Password 'New password for the key (6 or more characters, no spaces)'
if ($password -cnotmatch '^[\x21-\x7E]{6,}$') {
    Write-Host 'Use 6 or more letters, digits or symbols, with no spaces. Nothing was made.'
    exit 1
}
if ((Read-Password 'The same again') -cne $password) {
    Write-Host 'Those two differ. Nothing was made.'
    exit 1
}

New-Item -ItemType Directory -Force $folder | Out-Null
# Passed through the environment, so it isn't shown in the list of running programs.
$env:NOCTURNE_KEY_PASSWORD = $password
try {
    & $keytool -genkeypair -keystore $store -storetype PKCS12 -alias nocturne -keyalg RSA -keysize 4096 `
        -validity 36500 -dname 'CN=Nocturne' '-storepass:env' NOCTURNE_KEY_PASSWORD '-keypass:env' NOCTURNE_KEY_PASSWORD
} finally {
    Remove-Item Env:NOCTURNE_KEY_PASSWORD
}
if ($LASTEXITCODE -ne 0) { Write-Host 'keytool could not make the key.'; exit 1 }

$lines = 'storeFile=release.jks', 'keyAlias=nocturne', "password=$($password.Replace('\', '\\'))"
[IO.File]::WriteAllLines($details, $lines, (New-Object Text.UTF8Encoding($false)))

Write-Host ''
Write-Host "Made. Back up this folder somewhere safe: $folder"
Write-Host 'The password is kept there in plain text, for the build to read.'
