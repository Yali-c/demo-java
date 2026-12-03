@echo off
setlocal EnableExtensions
chcp 65001 >nul
title 注册登录教学示例

cd /d "%~dp0"

echo ============================================================
echo   注册与登录功能教学示例
echo ============================================================
echo.
echo 启动前请确认：
echo   1. MySQL 已启动
echo   2. 已执行 sql\auth.sql 建库
echo   3. application.yml 里的数据库账号密码正确
echo.
echo 接口地址：http://localhost:8090
echo 测试请求：用 IDEA 打开 api.http
echo.
echo ============================================================
echo.

rem Maven 需要 JDK 17。优先使用 JAVA_HOME，其次使用 PATH，
rem 最后自动查找 IntelliJ IDEA / 常见 JDK 安装目录。
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" goto java_ready

where java.exe >nul 2>&1
if not errorlevel 1 goto java_on_path

for /d %%D in ("%USERPROFILE%\.jdks\*17*") do (
    if exist "%%~fD\bin\java.exe" (
        set "JAVA_HOME=%%~fD"
        goto java_ready
    )
)
for /d %%D in ("%ProgramFiles%\Java\jdk-17*") do (
    if exist "%%~fD\bin\java.exe" (
        set "JAVA_HOME=%%~fD"
        goto java_ready
    )
)
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-17*") do (
    if exist "%%~fD\bin\java.exe" (
        set "JAVA_HOME=%%~fD"
        goto java_ready
    )
)

echo [错误] 没有找到 Java 17。
echo 请安装 JDK 17，或设置 JAVA_HOME 指向 JDK 17 安装目录。
echo 下载地址：https://adoptium.net/temurin/releases/?version=17
if "%~1"=="" pause
exit /b 1

:java_on_path
for /f "delims=" %%J in ('where java.exe 2^>nul') do (
    for %%H in ("%%~dpJ..") do set "JAVA_HOME=%%~fH"
    goto java_ready
)

:java_ready
echo 使用 JDK：%JAVA_HOME%
echo.

rem 优先使用 PATH 或本机 Maven 缓存中的 mvn.cmd；
rem 找不到时再使用项目自带的 Maven Wrapper（必要时自动下载 Maven）。
set "MVN_CMD="
where mvn.cmd >nul 2>&1
if errorlevel 1 goto find_cached_maven
for /f "delims=" %%M in ('where mvn.cmd 2^>nul') do if not defined MVN_CMD set "MVN_CMD=%%M"

:find_cached_maven
if defined MVN_CMD goto maven_ready
set "M2_HOME=%USERPROFILE%\.m2"
if defined MAVEN_USER_HOME set "M2_HOME=%MAVEN_USER_HOME%"
if not exist "%M2_HOME%\wrapper\dists" goto maven_wrapper
for /f "delims=" %%M in ('where /r "%M2_HOME%\wrapper\dists" mvn.cmd 2^>nul') do if not defined MVN_CMD set "MVN_CMD=%%M"
if defined MVN_CMD goto maven_ready

:maven_wrapper
echo 使用项目自带的 Maven Wrapper
call mvnw.cmd spring-boot:run %*
goto maven_finished

:maven_ready
echo 使用 Maven：%MVN_CMD%
call "%MVN_CMD%" spring-boot:run %*

:maven_finished
set "EXIT_CODE=%ERRORLEVEL%"
if "%EXIT_CODE%"=="0" goto maven_ok
echo.
echo [错误] 项目启动失败，退出码：%EXIT_CODE%
echo 请查看上方日志，优先检查 MySQL 是否启动、数据库账号密码是否正确。
echo 如果你是按 Ctrl+C 主动停止的项目，这条提示可以忽略。

:maven_ok
if "%~1"=="" pause
exit /b %EXIT_CODE%