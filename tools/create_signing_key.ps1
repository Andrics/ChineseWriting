# Makes the permanent signing key for the app and helps you store it in the GitHub secrets.
# Needs only Windows. The key and its password are never shown or sent anywhere by this script.

& {
    $ErrorActionPreference = 'Stop'

    # Keeps the key out of the clipboard history (Win+V) and its sync to other devices.
    function Copy-Secret([string]$text) {
        Add-Type -AssemblyName System.Windows.Forms
        $data = New-Object System.Windows.Forms.DataObject
        $data.SetText($text)
        $marker = New-Object System.IO.MemoryStream (, [byte[]](0, 0, 0, 0))
        $data.SetData('ExcludeClipboardContentFromMonitorProcessing', $marker)
        [System.Windows.Forms.Clipboard]::SetDataObject($data, $true)
    }

    # Copying anything else, such as the name of the secret, replaces what is on the clipboard.
    function Wait-Step([string]$text, [string]$question) {
        Copy-Secret $text
        while ((Read-Host "$question, or type C and press Enter to copy it again") -eq 'c') {
            Copy-Secret $text
            Write-Host '  Copied again.'
        }
    }

    $folder = Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'Chinese Writing signing key'
    $file = Join-Path $folder 'chinese-writing-signing-key.p12'
    if (Test-Path $file) {
        Write-Host "There is already a key: $file" -ForegroundColor Yellow
        Write-Host 'If the app is already signed with it, keep it: a new key would mean uninstalling the app again.'
        Write-Host 'If you did not finish the setup or lost the password, delete that file and run this again.'
        return
    }

    Write-Host 'Making the key...'
    $random = New-Object byte[] 24
    $generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $generator.GetBytes($random)
    $password = [BitConverter]::ToString($random).Replace('-', '').ToLower()

    $rsa = [System.Security.Cryptography.RSA]::Create(4096)
    $request = New-Object System.Security.Cryptography.X509Certificates.CertificateRequest(
        'CN=Chinese Writing', $rsa,
        [System.Security.Cryptography.HashAlgorithmName]::SHA256,
        [System.Security.Cryptography.RSASignaturePadding]::Pkcs1)
    $now = [DateTimeOffset]::UtcNow
    $certificate = $request.CreateSelfSigned($now.AddDays(-1), $now.AddYears(50))
    $bytes = $certificate.Export([System.Security.Cryptography.X509Certificates.X509ContentType]::Pfx, $password)
    New-Item -ItemType Directory -Force $folder | Out-Null
    [System.IO.File]::WriteAllBytes($file, $bytes)
    $key = [Convert]::ToBase64String($bytes)

    $page = 'https://github.com/Andrics/ChineseWriting/settings/secrets/actions/new'

    Start-Process $page
    Write-Host ''
    Write-Host 'Step 1 of 3: add the key on the GitHub page that is opening.' -ForegroundColor Cyan
    Write-Host '  Name:   type SIGNING_KEY'
    Write-Host '  Secret: paste with Ctrl+V. It is already copied.'
    Write-Host '  Then click "Add secret".'
    Wait-Step $key 'Press Enter here when that is done'

    Start-Process $page
    Write-Host ''
    Write-Host 'Step 2 of 3: add the password on the page that is opening again.' -ForegroundColor Cyan
    Write-Host '  Name:   type SIGNING_PASSWORD'
    Write-Host '  Secret: paste with Ctrl+V. It is already copied.'
    Write-Host '  Then click "Add secret".'
    Wait-Step $password 'Press Enter here when that is done'

    Write-Host ''
    Write-Host 'Step 3 of 3: keep a safe copy. GitHub never shows the secrets again.' -ForegroundColor Cyan
    Write-Host '  - The password is copied again. Paste it into your password manager now.'
    Write-Host '  - Copy the key file to a second place, such as a USB stick or a private cloud folder:'
    Write-Host "    $file"
    Start-Process explorer.exe "/select,`"$file`""
    Wait-Step $password 'Press Enter here when both are saved'
    [System.Windows.Forms.Clipboard]::Clear()

    Write-Host 'Done. Never put the key file or the password in the repository or in a chat.' -ForegroundColor Green
}
