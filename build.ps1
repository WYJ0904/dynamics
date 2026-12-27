param(
 [string]$Root="$env:APPDATA\.minecraft",
 [string]$Version="26.4.1-Fabric 0.20.1",
 [string]$Jdk="$Root\runtime\java-runtime-epsilon",
 [switch]$Lab
)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$v="$Root\versions\$Version"
$j=Get-Content "$v\$Version.json" -Raw|ConvertFrom-Json
$libs=foreach($l in $j.libraries){
 $g,$a,$ver,$platform=$l.name.Split(':')
 if($platform -and $platform -ne 'natives-windows'){continue}
 if($a -eq 'java-objc-bridge'){continue}
 $path="$Root\libraries\"+$g.Replace('.','\')+"\$a\$ver\$a-$ver"
 if($platform){$path+="-$platform"}
 if(!(Test-Path -LiteralPath "$path.jar")){throw "Missing $path.jar"}
 "$path.jar"
}
$cp=($libs+@("$v\$Version.jar")) -join ';'
New-Item -ItemType Directory -Force build,build\api|Out-Null
$api=(Get-Item "$v\mods\fabric-api-0.170.0+26.4.1.jar").FullName
$zip=[IO.Compression.ZipFile]::OpenRead($api)
try{
 foreach($e in $zip.Entries){
  if($e.Name -match '^fabric-(api-base|lifecycle-events|events-interaction|command-api).*\.jar$'){
   [IO.Compression.ZipFileExtensions]::ExtractToFile($e,"$PWD\build\api\"+$e.Name,$true)
  }
 }
}finally{$zip.Dispose()}
function Build-Module([string]$base,[string]$name) {
 $dir="build\obj-"+[guid]::NewGuid().ToString('N')
 New-Item -ItemType Directory $dir|Out-Null
 $files=(Get-ChildItem "$base\src" -Filter *.java -Recurse).FullName
 & "$Jdk\bin\javac.exe" "-J-Duser.language=en" -encoding UTF-8 --release 25 -proc:none -d $dir -cp "$cp;$PWD\build\api\*" $files
 if($LASTEXITCODE){throw 'Compilation failed'}
 & "$Jdk\bin\jar.exe" --create --file "build\$name.jar" -C $dir . -C "$base\resources" .
 if($LASTEXITCODE){throw 'Packaging failed'}
}
if($Lab){$cp | Set-Content -Encoding ascii build\runtime.txt}
Build-Module . Dynamics-1.0.0
if($Lab -and (Test-Path lab\resources\fabric.mod.json)){Build-Module lab lab}




