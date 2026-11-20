@echo off
setlocal
pushd "%~dp0" || exit /b 1
call build.bat
if errorlevel 1 (
    popd
    exit /b 1
)
java -cp out app.Main
set "result=%ERRORLEVEL%"
popd
exit /b %result%
