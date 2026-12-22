@echo off
cd /d "%~dp0"
echo Admin http://127.0.0.1:5188/
echo Tenant http://127.0.0.1:5188/preview
node server.mjs --demo
pause
