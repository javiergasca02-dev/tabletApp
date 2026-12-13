# Instala el marcador de Claude (Claude Code -> tablet). Se puede repetir sin problema.
$ErrorActionPreference = "Stop"
$dir = Join-Path $env:USERPROFILE ".claude"
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$conf = Join-Path $dir "panel_tablet.txt"

Write-Host ""
Write-Host "=== Marcador de Claude en la tablet ===" -ForegroundColor Cyan
Write-Host "La IP sale en el panel: manten pulsado el reloj -> menu."
$previa = ""
if (Test-Path $conf) { $previa = ((Get-Content $conf -TotalCount 1) -replace "^http://", "" -replace ":\d+$", "") }
$ip = Read-Host ("IP de la tablet" + $(if ($previa) { " [Intro = $previa]" } else { " (p. ej. 192.168.1.50)" }))
if (-not $ip) { $ip = $previa }
if (-not $ip) { Write-Host "Sin IP no puedo seguir." -ForegroundColor Red; exit 1 }
$v2 = Read-Host "Usas el panel v2? (s/N)"
$puerto = if ($v2 -match "^[sS]") { 8766 } else { 8765 }
$url = "http://$($ip.Trim()):$puerto"

$utf8 = New-Object System.Text.UTF8Encoding($false)
[IO.File]::WriteAllText($conf, $url, $utf8)
Copy-Item -Force (Join-Path $PSScriptRoot "panel_hook.ps1") (Join-Path $dir "panel_hook.ps1")

# --- Mezclar los hooks en settings.json sin tocar lo demas ---
$settings = Join-Path $dir "settings.json"
$obj = New-Object PSObject
if (Test-Path $settings) {
    Copy-Item -Force $settings "$settings.antes_del_panel"
    $t = [IO.File]::ReadAllText($settings)
    if ($t.Trim()) { $obj = $t | ConvertFrom-Json }
}
if (-not $obj.PSObject.Properties["hooks"]) { $obj | Add-Member -NotePropertyName hooks -NotePropertyValue (New-Object PSObject) }
$script = (Join-Path $dir "panel_hook.ps1") -replace "\\", "/"
$eventos = [ordered]@{ UserPromptSubmit = "trabajando"; PreToolUse = "trabajando"; Notification = "esperando"; Stop = "terminado" }
foreach ($ev in $eventos.Keys) {
    $cmd = "powershell -NoProfile -ExecutionPolicy Bypass -File `"$script`" $($eventos[$ev])"
    $nuevo = [pscustomobject]@{ hooks = @([pscustomobject]@{ type = "command"; command = $cmd; timeout = 5 }) }
    $lista = @()
    if ($obj.hooks.PSObject.Properties[$ev]) {
        # quita entradas antiguas del panel (las de curl o de una instalacion anterior)
        $lista = @($obj.hooks.$ev | Where-Object { -not (($_.hooks | ForEach-Object { $_.command }) -match "panel_hook|/claude") })
        $obj.hooks.PSObject.Properties.Remove($ev)
    }
    $lista += $nuevo
    $obj.hooks | Add-Member -NotePropertyName $ev -NotePropertyValue $lista
}
[IO.File]::WriteAllText($settings, ($obj | ConvertTo-Json -Depth 30), $utf8)

# --- Prueba ---
Write-Host ""
Write-Host "Probando con la tablet ($url)..."
try {
    $b = [Text.Encoding]::UTF8.GetBytes('{"estado":"terminado","tarea":"Marcador instalado","proyecto":"prueba"}')
    Invoke-WebRequest -Uri "$url/claude" -Method Post -Body $b -ContentType "application/json; charset=utf-8" -TimeoutSec 4 -UseBasicParsing | Out-Null
    Write-Host "OK: mira la tablet, abajo debe salir 'Marcador instalado' en verde." -ForegroundColor Green
} catch {
    Write-Host "No contesta la tablet. Comprueba que esta encendida, con el panel abierto y en la misma wifi." -ForegroundColor Yellow
    Write-Host "La instalacion SI esta hecha; vuelve a ejecutar esto si cambia la IP."
}
Write-Host ""
Write-Host "Listo. Reinicia Claude Code (o abre una sesion nueva) para que lo use."
