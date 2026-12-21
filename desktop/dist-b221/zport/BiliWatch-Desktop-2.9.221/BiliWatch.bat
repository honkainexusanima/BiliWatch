@echo off
setlocal
set "DIR=%~dp0"
set "JVM=-Xms16m -Xmx192m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=32m -XX:MaxMetaspaceSize=96m -XX:CompressedClassSpaceSize=32m"
if exist "%DIR%runtime\bin\javaw.exe" goto local
where javaw >nul 2>&1 || goto nojava
start "" javaw %JVM% -Dbw.home="%APPDATA%\BiliWatch" -Dfile.encoding=UTF-8 -jar "%DIR%BiliWatch.jar"
exit /b
:local
start "" "%DIR%runtime\bin\javaw.exe" %JVM% -Dbw.home="%APPDATA%\BiliWatch" -Dfile.encoding=UTF-8 -jar "%DIR%BiliWatch.jar"
exit /b
:nojava
echo missing Java 11+ (install JRE or use the bundled build)
pause
