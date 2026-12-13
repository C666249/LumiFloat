@echo off
setlocal
set "ROOT=%~dp0"
if exist "%ROOT%gradle\wrapper\gradle-wrapper.jar" (
  java -classpath "%ROOT%gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*
  exit /b %ERRORLEVEL%
)
where gradle >nul 2>&1
if not errorlevel 1 (
  gradle %*
  exit /b %ERRORLEVEL%
)
echo Gradle wrapper jar is not bundled in this offline source candidate.
echo Use GitHub Actions, or install Gradle 8.11.1 then run: gradle wrapper --gradle-version 8.11.1
exit /b 1
