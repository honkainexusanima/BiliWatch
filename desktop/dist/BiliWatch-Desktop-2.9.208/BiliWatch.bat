@echo off
setlocal
set "DIR=%~dp0"
if exist "%DIR%runtime\bin\javaw.exe" goto local
where javaw >nul 2>&1 || goto nojava
start "" javaw -Dbw.home="%APPDATA%\BiliWatch" -Dfile.encoding=UTF-8 -jar "%DIR%BiliWatch.jar"
exit /b
:local
start "" "%DIR%runtime\bin\javaw.exe" -Dbw.home="%APPDATA%\BiliWatch" -Dfile.encoding=UTF-8 -jar "%DIR%BiliWatch.jar"
exit /b
:nojava
echo missing Java 11+ (install JRE or use the bundled build)
pause
