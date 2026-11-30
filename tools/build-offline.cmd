@echo off
rem Build this project without touching %USERPROFILE%\.gradle (needed inside the
rem agent sandbox, which can only write inside the workspace).
rem Uses the already-extracted Gradle distribution and a project-local Gradle home.
setlocal
rem Use JDK 21: prefer JAVA_HOME, fall back to %USERPROFILE%\.jdks\temurin-21.
set "JAVA_HOME_OK="
call :use_jdk21 "%JAVA_HOME%"
if not defined JAVA_HOME_OK call :use_jdk21 "%USERPROFILE%\.jdks\temurin-21"
if not defined JAVA_HOME_OK (
  echo [ERROR] JDK 21 required: point JAVA_HOME at a JDK 21, or install one to "%USERPROFILE%\.jdks\temurin-21".
  exit /b 1
)
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "GRADLE_DIST=%USERPROFILE%\.gradle\wrapper\dists\gradle-8.14.2-bin\2pb3mgt1p815evrl3weanttgr\gradle-8.14.2\bin\gradle.bat"
if not exist "%GRADLE_DIST%" (
    echo [build-offline] cached Gradle distribution not found:
    echo   %GRADLE_DIST%
    exit /b 1
)
call "%GRADLE_DIST%" %* --offline -g "%~dp0..\.gradle-home"
exit /b %ERRORLEVEL%

:use_jdk21
if not exist "%~1\bin\javac.exe" exit /b 0
for /f "tokens=2" %%v in ('"%~1\bin\javac.exe" -version 2^>^&1') do set "JDK_VER=%%v"
if not "%JDK_VER:~0,2%"=="21" exit /b 0
set "JAVA_HOME=%~1"
set "JAVA_HOME_OK=1"
exit /b 0
