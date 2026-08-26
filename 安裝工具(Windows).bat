@echo off
cd /d "%~dp0"
echo Server_Starting...
echo Please open: http://localhost:8899/RS232Terminal.html

powershell -NoProfile -ExecutionPolicy Bypass -Command "$l=New-Object System.Net.HttpListener;$l.Prefixes.Add('http://localhost:8899/');$l.Start();start http://localhost:8899/RS232Terminal.html;while($l.IsListening){$ctx=$l.GetContext();$req=$ctx.Request;$res=$ctx.Response;$p=$req.Url.LocalPath.TrimStart('/');if([string]::IsNullOrEmpty($p)){$p='RS232Terminal.html'};$f=Join-Path $pwd $p;if(Test-Path $f -PathType Leaf){$ext=[System.IO.Path]::GetExtension($f);$mime='text/html';if($ext -eq '.js'){$mime='text/javascript'}elseif($ext -eq '.css'){$mime='text/css'}elseif($ext -eq '.png'){$mime='image/png'}elseif($ext -eq '.json'){$mime='application/json'};$res.ContentType=$mime;$b=[System.IO.File]::ReadAllBytes($f);$res.ContentLength64=$b.Length;$res.OutputStream.Write($b,0,$b.Length)}else{$res.StatusCode=404};$res.Close()}"
pause