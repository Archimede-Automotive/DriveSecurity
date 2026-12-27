# First-time DriveSecurity signing setup. Run locally on the owner's Windows PC.
# Never run from a shared shell or commit the keystore. Refuses existing signing config.
[CmdletBinding()]
param([string]$KeyDirectory = (Join-Path $HOME "DriveSecuritySigning"))
$ErrorActionPreference = 'Stop'
$Repo = 'Archimede-Automotive/DriveSecurity'
function Check-Exit([string]$Operation) {
    if ($LASTEXITCODE -ne 0) { throw "$Operation failed; stop and keep any generated keystore. Do not generate another key." }
}
Get-Command gh, keytool -ErrorAction Stop | Out-Null
function Set-RepositorySecret([string]$Name,[string]$Value) {
    if ($Name -notmatch '^DRIVESECURITY_[A-Z_]+
& gh auth status
Check-Exit 'GitHub authorization'
$names = & gh secret list --repo $Repo --json name --jq '.[].name'
Check-Exit 'Secret metadata'
$vars = & gh variable list --repo $Repo --json name --jq '.[].name'
Check-Exit 'Variable metadata'
$expected = @('DRIVESECURITY_KEYSTORE_BASE64','DRIVESECURITY_STORE_PASSWORD','DRIVESECURITY_KEY_PASSWORD')
if (($names | Where-Object { $_ -in $expected }) -or ($vars -contains 'DRIVESECURITY_CERT_SHA256')) {
    throw 'Existing or partial signing configuration detected. Stop; recover and reuse its original key, never overwrite blindly.'
}
$KeyDirectory = [IO.Path]::GetFullPath($KeyDirectory)
$keystore = Join-Path $KeyDirectory 'drivesecurity.p12'
$cert = Join-Path $KeyDirectory 'drivesecurity.cer'
if ((Test-Path $keystore) -or (Test-Path $cert)) { throw 'Existing signing material found. Stop; preserve the original.' }
Write-Host "Target: $Repo. New permanent PKCS12 key (alias drivesecurity) will be saved in $KeyDirectory."
Write-Host 'Keep a protected offline backup and store the password in your password manager. Losing the key prevents future in-place APK updates.'
if ((Read-Host 'Type CREATE to confirm') -cne 'CREATE') { throw 'Cancelled; no change.' }
$secure = Read-Host 'Choose a strong permanent keystore password (minimum 16 characters)' -AsSecureString
if ($secure.Length -lt 16) { throw 'Password too short.' }
$confirm = Read-Host 'Repeat password' -AsSecureString
$b1=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
$b2=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($confirm)
try {
    $password=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($b1)
    if ($password -cne [Runtime.InteropServices.Marshal]::PtrToStringBSTR($b2)) { throw 'Passwords differ.' }
    New-Item -ItemType Directory -Force -Path $KeyDirectory | Out-Null
    $env:DRIVESECURITY_LOCAL_PASSWORD=$password
    & keytool -genkeypair -storetype PKCS12 -keystore $keystore -alias drivesecurity -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Archimede Security Release, O=Archimede Automotive' -storepass:env DRIVESECURITY_LOCAL_PASSWORD -keypass:env DRIVESECURITY_LOCAL_PASSWORD
    Check-Exit 'Key generation'
    & keytool -exportcert -storetype PKCS12 -keystore $keystore -alias drivesecurity -storepass:env DRIVESECURITY_LOCAL_PASSWORD -file $cert
    Check-Exit 'Certificate export'
    $fingerprint=(Get-FileHash $cert -Algorithm SHA256).Hash.ToLowerInvariant()
    $b64=[Convert]::ToBase64String([IO.File]::ReadAllBytes($keystore))
    # stdin only: values are not command-line arguments and are not printed.
    Set-RepositorySecret 'DRIVESECURITY_KEYSTORE_BASE64' $b64
    Set-RepositorySecret 'DRIVESECURITY_STORE_PASSWORD' $password
    Set-RepositorySecret 'DRIVESECURITY_KEY_PASSWORD' $password
    & gh variable set DRIVESECURITY_CERT_SHA256 --body $fingerprint --repo $Repo
    Check-Exit 'Certificate fingerprint variable'
    Write-Host "Signing configuration created. Preserve the local key at $keystore, and create a protected offline backup before starting the release workflow."
} finally {
    Remove-Item Env:DRIVESECURITY_LOCAL_PASSWORD -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b1)
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b2)
    Remove-Variable password,b64 -ErrorAction SilentlyContinue
}
) { throw 'Unexpected secret name.' }
    $start=New-Object Diagnostics.ProcessStartInfo
    $start.FileName=(Get-Command gh -CommandType Application).Source
    $start.Arguments="secret set $Name --repo $Repo"
    $start.UseShellExecute=$false
    $start.RedirectStandardInput=$true
    $process=[Diagnostics.Process]::Start($start)
    try {
        # Exact bytes via stdin, no PowerShell pipeline newline or command-line secret.
        $process.StandardInput.Write($Value)
        $process.StandardInput.Close()
        $process.WaitForExit()
        if ($process.ExitCode -ne 0) { throw "GitHub secret $Name failed. Preserve the existing key." }
    } finally { $process.Dispose() }
}
& gh auth status
Check-Exit 'GitHub authorization'
$names = & gh secret list --repo $Repo --json name --jq '.[].name'
Check-Exit 'Secret metadata'
$vars = & gh variable list --repo $Repo --json name --jq '.[].name'
Check-Exit 'Variable metadata'
$expected = @('DRIVESECURITY_KEYSTORE_BASE64','DRIVESECURITY_STORE_PASSWORD','DRIVESECURITY_KEY_PASSWORD')
if (($names | Where-Object { $_ -in $expected }) -or ($vars -contains 'DRIVESECURITY_CERT_SHA256')) {
    throw 'Existing or partial signing configuration detected. Stop; recover and reuse its original key, never overwrite blindly.'
}
$KeyDirectory = [IO.Path]::GetFullPath($KeyDirectory)
$keystore = Join-Path $KeyDirectory 'drivesecurity.p12'
$cert = Join-Path $KeyDirectory 'drivesecurity.cer'
if ((Test-Path $keystore) -or (Test-Path $cert)) { throw 'Existing signing material found. Stop; preserve the original.' }
Write-Host "Target: $Repo. New permanent PKCS12 key (alias drivesecurity) will be saved in $KeyDirectory."
Write-Host 'Keep a protected offline backup and store the password in your password manager. Losing the key prevents future in-place APK updates.'
if ((Read-Host 'Type CREATE to confirm') -cne 'CREATE') { throw 'Cancelled; no change.' }
$secure = Read-Host 'Choose a strong permanent keystore password (minimum 16 characters)' -AsSecureString
if ($secure.Length -lt 16) { throw 'Password too short.' }
$confirm = Read-Host 'Repeat password' -AsSecureString
$b1=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
$b2=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($confirm)
try {
    $password=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($b1)
    if ($password -cne [Runtime.InteropServices.Marshal]::PtrToStringBSTR($b2)) { throw 'Passwords differ.' }
    New-Item -ItemType Directory -Force -Path $KeyDirectory | Out-Null
    $env:DRIVESECURITY_LOCAL_PASSWORD=$password
    & keytool -genkeypair -storetype PKCS12 -keystore $keystore -alias drivesecurity -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Archimede Security Release, O=Archimede Automotive' -storepass:env DRIVESECURITY_LOCAL_PASSWORD -keypass:env DRIVESECURITY_LOCAL_PASSWORD
    Check-Exit 'Key generation'
    & keytool -exportcert -storetype PKCS12 -keystore $keystore -alias drivesecurity -storepass:env DRIVESECURITY_LOCAL_PASSWORD -file $cert
    Check-Exit 'Certificate export'
    $fingerprint=(Get-FileHash $cert -Algorithm SHA256).Hash.ToLowerInvariant()
    $b64=[Convert]::ToBase64String([IO.File]::ReadAllBytes($keystore))
    # stdin only: values are not command-line arguments and are not printed.
    $b64 | & gh secret set DRIVESECURITY_KEYSTORE_BASE64 --repo $Repo
    Check-Exit 'Keystore secret'
    $password | & gh secret set DRIVESECURITY_STORE_PASSWORD --repo $Repo
    Check-Exit 'Store password secret'
    $password | & gh secret set DRIVESECURITY_KEY_PASSWORD --repo $Repo
    Check-Exit 'Key password secret'
    & gh variable set DRIVESECURITY_CERT_SHA256 --body $fingerprint --repo $Repo
    Check-Exit 'Certificate fingerprint variable'
    Write-Host "Signing configuration created. Preserve the local key at $keystore, and create a protected offline backup before starting the release workflow."
} finally {
    Remove-Item Env:DRIVESECURITY_LOCAL_PASSWORD -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b1)
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b2)
    Remove-Variable password,b64 -ErrorAction SilentlyContinue
}
