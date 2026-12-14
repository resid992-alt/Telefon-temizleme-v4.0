# Local Windows signing only. Password protection is bound to the current Windows user.
param([Parameter(Mandatory=$true)][string]$SourceApk,
      [Parameter(Mandatory=$true)][string]$DestinationApk,
      [string]$JavaBin='C:\Program Files\Android\Android Studio\jbr\bin')
$ErrorActionPreference = 'Stop'
$source = (Resolve-Path -LiteralPath $SourceApk).Path
$apksig = (Resolve-Path -LiteralPath "$PSScriptRoot\..\.local\apksig.jar").Path
if ((Get-FileHash -LiteralPath $apksig -Algorithm SHA256).Hash -ne 'C4F6FDF2148490296F422A7EB37647EA11D1C3B02F1F2349C33CE257F3C29B1F') {
    throw 'Expected the Google Maven apksig 8.5.2 library'
}
$homeDir = Join-Path $env:LOCALAPPDATA 'Temiz-Telefon-PRO\signing-v5'
$file = Join-Path $homeDir 'guardian.p12'
$pass = Join-Path $homeDir 'password.dpapi'
if (Test-Path -LiteralPath $DestinationApk) { throw 'APK already exists' }
try {
    if (!(Test-Path -LiteralPath $homeDir)) {
        [void][IO.Directory]::CreateDirectory($homeDir)
        $identity = [Security.Principal.WindowsIdentity]::GetCurrent().User
        $acl = Get-Acl -LiteralPath $homeDir
        $acl.SetAccessRuleProtection($true,$false)
        $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new($identity,'FullControl','ContainerInherit,ObjectInherit','None','Allow'))
        Set-Acl -LiteralPath $homeDir -AclObject $acl
        $env:GUARDIAN_SIGN = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(36))
        $protected = ConvertTo-SecureString -String $env:GUARDIAN_SIGN -AsPlainText -Force | ConvertFrom-SecureString
        [IO.File]::WriteAllText($pass,$protected)
        & "$JavaBin\keytool.exe" -genkeypair -noprompt -storetype PKCS12 -keystore $file -alias guardian -keyalg RSA -keysize 3072 -validity 15000 -storepass:env GUARDIAN_SIGN -dname "CN=Temiz Telefon V5 PRO"
        if ($LASTEXITCODE -ne 0) { throw 'Key generation failed' }
    } else {
        if (!(Test-Path -LiteralPath $file) -or !(Test-Path -LiteralPath $pass)) { throw 'Incomplete key directory' }
        $secret=ConvertTo-SecureString -String ([IO.File]::ReadAllText($pass))
        $env:GUARDIAN_SIGN=[Net.NetworkCredential]::new('',$secret).Password
    }
    & "$JavaBin\java.exe" -cp $apksig "$PSScriptRoot\LocalApk.java" $source $file $DestinationApk
    if ($LASTEXITCODE -ne 0) { throw 'Signature verification failed' }
    $h = (Get-FileHash -LiteralPath $DestinationApk -Algorithm SHA256).Hash.ToLowerInvariant()
    [IO.File]::WriteAllText($DestinationApk+'.sha256', $h+'  '+[IO.Path]::GetFileName($DestinationApk)+[Environment]::NewLine)
    Write-Output "APK SHA-256 $h"
} finally {
    $env:GUARDIAN_SIGN=$null
}
