
@echo off
title Pawdoku - Starting Server

echo ============================
echo       PAWDOKU STARTING
echo ============================

cd /d "%~dp0"

echo.
echo Starting Pawdoku...
echo.

call mvn org.springframework.boot:spring-boot-maven-plugin:3.3.5:run

echo.
echo Pawdoku server has stopped.
pause
