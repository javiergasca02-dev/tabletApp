# Marcador de Claude -> panel de la tablet.
# Claude Code lo ejecuta en cada evento (hooks) con: panel_hook.ps1 <estado>
# Lee el JSON que Claude Code manda por la entrada y avisa a la tablet (max. 2 s, nunca bloquea).
param([string]$estado = "trabajando")
$ErrorActionPreference = "SilentlyContinue"
try {
    $conf = Join-Path $PSScriptRoot "panel_tablet.txt"
    if (-not (Test-Path $conf)) { exit 0 }
    $url = (Get-Content $conf -TotalCount 1).Trim()
    if (-not $url) { exit 0 }

    $ev = $null
    if ([Console]::IsInputRedirected) {
        $txt = [Console]::In.ReadToEnd()
        if ($txt) { $ev = $txt | ConvertFrom-Json }
    }

    $cuerpo = @{ estado = $estado }
    if ($ev) {
        if ($ev.cwd) { $cuerpo.proyecto = Split-Path $ev.cwd -Leaf }
        switch ($estado) {
            "trabajando" {
                if ($ev.prompt) {
                    $p = ($ev.prompt -replace "\s+", " ").Trim()
                    if ($p.Length -gt 70) { $p = $p.Substring(0, 70) + "..." }
                    $cuerpo.tarea = $p
                }
                if ($ev.tool_name) { $cuerpo.detalle = $ev.tool_name }
            }
            "esperando" { $cuerpo.tarea = if ($ev.message) { $ev.message } else { "Claude necesita tu respuesta" } }
            "terminado" { $cuerpo.tarea = "Ha terminado" }
        }
    }
    $json = $cuerpo | ConvertTo-Json -Compress
    $bytes = [Text.Encoding]::UTF8.GetBytes($json)
    Invoke-WebRequest -Uri "$url/claude" -Method Post -Body $bytes -ContentType "application/json; charset=utf-8" -TimeoutSec 2 -UseBasicParsing | Out-Null
} catch { }
exit 0
