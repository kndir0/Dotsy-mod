@echo off
setlocal
cd /d "C:\apktool\dotsy_build" || exit /b 1
if not exist "temp\desktop" mkdir "temp\desktop"
javac --release 17 -encoding UTF-8 -cp "lib\apksig.jar;lib\arsc.jar" -d "temp\desktop" desktop\Fork.java desktop\Identity.java desktop\Signing.java desktop\Assets.java desktop\Pixel.java || exit /b 1
jar --create --file "temp\Dotsy.jar" --manifest "desktop\MANIFEST.MF" -C "temp\desktop" Fork.class -C "temp\desktop" Signing.class -C "temp\desktop" Identity.class -C "temp\desktop" Assets.class -C "temp\desktop" Pixel.class || exit /b 1
copy /y "temp\Dotsy.jar" "temp\Dotsy-Margy.jar" >nul
