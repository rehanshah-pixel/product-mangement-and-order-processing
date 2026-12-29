@echo off
title ShopFlow - Product Management & Order Processing System
set "JAVA_HOME=C:\Program Files\Java\jdk-17"
set "MAVEN_CMD=C:\apache-maven\bin\mvn.cmd"

if "%DB_USERNAME%"=="" set "DB_USERNAME=root"
if "%DB_PASSWORD%"=="" (
    set /p DB_PASSWORD="Enter your MySQL root password: "
)

echo.
echo Starting ShopFlow at http://localhost:8080 ...
echo Keep this window open while using the website.
echo Press Ctrl+C to stop the server.
echo.

call "%MAVEN_CMD%" spring-boot:run
pause
