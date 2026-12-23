# Runs create_signing_key.ps1 the way people do, and saves what they would paste into GitHub in a folder.
param([Parameter(Mandatory)][string]$Folder)
$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force $Folder | Out-Null

# These replace the commands that need a person.
$global:pasted = @()
$global:prompts = 0
function Read-Host {
    # At every step, first lose the clipboard and ask for another copy.
    $global:prompts++
    if ($global:prompts % 2) { Set-Clipboard 'something else'; return 'c' }
    $global:pasted += Get-Clipboard -Raw
}
function Start-Process { }

$script = Get-Content -Raw "$PSScriptRoot/create_signing_key.ps1"
Invoke-Expression $script
if ($pasted.Count -ne 3) { throw "Expected three steps, but there were $($pasted.Count)." }
if ($pasted[1] -ne $pasted[2]) { throw 'The password must be copied again for the safe copy.' }
if (Get-Clipboard -Raw) { throw 'The clipboard must be empty at the end.' }

$file = Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'Chinese Writing signing key/chinese-writing-signing-key.p12'
$saved = [Convert]::ToBase64String([IO.File]::ReadAllBytes($file))
if ($saved -ne $pasted[0]) { throw 'The saved key must be the one on the clipboard.' }

Invoke-Expression $script
if ($saved -ne [Convert]::ToBase64String([IO.File]::ReadAllBytes($file))) { throw 'A second run must keep the key.' }

[IO.File]::WriteAllText("$Folder/SIGNING_KEY", $pasted[0])
[IO.File]::WriteAllText("$Folder/SIGNING_PASSWORD", $pasted[1])
Write-Host 'Making a key works.'
