@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0" || exit /b 1
title Бронирование мест на самолёты

set "JDK="
if defined JAVA_HOME call :checkJdk "%JAVA_HOME%"
if not defined JDK for /d %%D in ("%USERPROFILE%\.jdks\*21*" "%ProgramFiles%\Java\*21*" "%ProgramFiles%\Eclipse Adoptium\*21*") do call :checkJdk "%%~fD"
if not defined JDK for /f "delims=" %%F in ('where javac.exe 2^>nul') do call :checkJdk "%%~dpF.."
if not defined JDK (
    echo Не найден JDK 21. Укажите его каталог в JAVA_HOME.
    goto failed
)
set "JAVA_HOME=%JDK%"
set "PATH=%JAVA_HOME%\bin;%PATH%"

if not exist ".env" (
    echo Создаю настройки учебной базы...
    powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; $pass=[guid]::NewGuid().ToString('N'); (Get-Content .env.example) -replace '^POSTGRES_PASSWORD=$',('POSTGRES_PASSWORD='+$pass) -replace '^DEMO_ENABLED=false$','DEMO_ENABLED=true' | Set-Content .env -Encoding ascii"
    if errorlevel 1 goto failed
)

echo Проверяю PostgreSQL в Docker...
docker compose up -d --wait --wait-timeout 90 postgres
if errorlevel 1 (
    echo Проверьте Docker Desktop, порт и настройки в .env.
    goto failed
)

echo Запускаю приложение. При первом запуске Maven загрузит зависимости.
if "%~1"=="2" (
    call mvnw.cmd -ntp -q compile
    if errorlevel 1 goto failed
    start "BookingsAirport 2" /min cmd.exe /d /c "mvnw.cmd -ntp -q javafx:run"
)
call mvnw.cmd -ntp -q javafx:run
if errorlevel 1 goto failed
exit /b 0

:checkJdk
if defined JDK exit /b
if not exist "%~1\bin\javac.exe" exit /b
"%~1\bin\javac.exe" -version 2>&1 | findstr /b /c:"javac 21." >nul
if not errorlevel 1 set "JDK=%~f1"
exit /b

:failed
echo Запуск не удался. Проверьте сообщения выше.
pause
exit /b 1
