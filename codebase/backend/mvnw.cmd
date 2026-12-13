@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
set "PROPERTIES=%SCRIPT_DIR%.mvn\wrapper\maven-wrapper.properties"
for /f "usebackq tokens=1,* delims==" %%A in ("%PROPERTIES%") do if "%%A"=="distributionUrl" set "DISTRIBUTION_URL=%%B"
if not defined DISTRIBUTION_URL (
  echo distributionUrl ausente em %PROPERTIES% 1>&2
  exit /b 1
)
for %%F in ("%DISTRIBUTION_URL%") do set "ARCHIVE_NAME=%%~nxF"
set "MAVEN_VERSION=%ARCHIVE_NAME:apache-maven-=%"
set "MAVEN_VERSION=%MAVEN_VERSION:-bin.zip=%"
if not defined MAVEN_USER_HOME set "MAVEN_USER_HOME=%USERPROFILE%\.m2"
set "DIST_ROOT=%MAVEN_USER_HOME%\wrapper\dists\apache-maven-%MAVEN_VERSION%"
set "MAVEN_HOME=%DIST_ROOT%\apache-maven-%MAVEN_VERSION%"
if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
  if not exist "%DIST_ROOT%" mkdir "%DIST_ROOT%"
  set "ARCHIVE=%DIST_ROOT%\%ARCHIVE_NAME%"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri '%DISTRIBUTION_URL%' -OutFile '%DIST_ROOT%\%ARCHIVE_NAME%'; Expand-Archive -Path '%DIST_ROOT%\%ARCHIVE_NAME%' -DestinationPath '%DIST_ROOT%' -Force; Remove-Item '%DIST_ROOT%\%ARCHIVE_NAME%'"
  if errorlevel 1 exit /b 1
)
call "%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
