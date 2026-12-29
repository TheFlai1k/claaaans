@echo off
cd /d "%~dp0"
if not exist src (echo Unzip the whole archive first! & pause & exit /b 1)
if not exist tools mkdir tools
if not exist tools\jdk (
  echo Downloading Java 21...
  curl -fL -o tools\jdk.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse" || goto fail
  mkdir tools\jdk
  tar -xf tools\jdk.zip -C tools\jdk --strip-components=1 || (rmdir /s /q tools\jdk & goto fail)
)
if not exist tools\gradle-8.14 (
  echo Downloading Gradle...
  curl -fL -o tools\gradle.zip "https://services.gradle.org/distributions/gradle-8.14-bin.zip" || goto fail
  tar -xf tools\gradle.zip -C tools || goto fail
)
set "JAVA_HOME=%~dp0tools\jdk"
call tools\gradle-8.14\bin\gradle.bat build --no-daemon || goto fail
copy /y build\libs\*.jar . >nul
echo.
echo DONE! Your plugin is Clans-1.0.jar in this folder.
pause
exit /b 0
:fail
echo.
echo ERROR. Take a screenshot of this window.
pause
exit /b 1
